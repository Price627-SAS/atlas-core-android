package com.atlascore.android.core.automation

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.core.content.ContextCompat
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.JournalStepTrace
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.core.network.NetworkLatencyController
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.ApexThermalAction
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.security.ThermalGuard
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.SurfaceFlingerFpsProbe
import com.atlascore.android.ui.overlay.AtlasOverlayService
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Thread-safe orchestrator for Zero-Touch game sessions, reactive thermal protection,
 * proportional resolution/DPI scaling, background hibernation, and post-boot rollback.
 */
class ApexSessionCoordinator(
    private val context: Context
) {
    private val appContext = context.applicationContext
    private val repository = AtlasRepository(appContext)
    private val journalStore = EncryptedJournalStore(appContext)
    private val allowlistExecutor = AllowlistExecutor()
    private val shizukuBridge = ShizukuBridge()
    private val inspector = DeviceInspector(appContext)
    private val networkLatencyController = NetworkLatencyController(appContext)
    private val notificationPolicyController = NotificationPolicyController(appContext)

    companion object {
        private val ioMutex = Mutex()
        private val whitespaceRegex = Regex("""\s+""")
        private val restorableBuckets = setOf("active", "working_set", "frequent", "rare", "restricted")

        private val ignoredTransientPackages = setOf(
            "com.atlascore.android",
            "com.atlascore.android.debug",
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.google.android.inputmethod.latin",
            "com.android.inputmethod.latin",
            "com.touchtype.swiftkey",
            "com.samsung.android.honeyboard",
            "com.baidu.input",
            "moe.shizuku.privileged.api"
        )

        fun shouldIgnoreForegroundPackage(packageName: String?): Boolean {
            if (packageName.isNullOrBlank()) return true
            if (packageName in ignoredTransientPackages) return true
            val lower = packageName.lowercase(Locale.US)
            return lower.contains("inputmethod") ||
                lower.contains("keyboard") ||
                lower.contains("volumedialog") ||
                lower.endsWith(".launcher3")
        }
    }

    suspend fun onForegroundPackageChanged(packageName: String): String = withContext(Dispatchers.IO) {
        if (shouldIgnoreForegroundPackage(packageName)) {
            return@withContext "Paquete transitorio ignorado ($packageName)."
        }
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            if (!state.apexConfig.zeroTouchEnabled) {
                return@withLock "Zero-Touch desactivado."
            }
            val matchedGame = state.games.firstOrNull { it.packageName == packageName }
            val currentSession = state.activeGameSession

            when {
                matchedGame != null && currentSession?.active == true && currentSession.packageName == matchedGame.packageName -> {
                    "Sesión Apex ya activa para ${matchedGame.name}."
                }
                matchedGame != null -> {
                    if (currentSession?.active == true) {
                        rollbackSessionLocked(state, "Cambio a juego ${matchedGame.name}")
                    }
                    startSessionLocked(matchedGame, repository.stateFlow.first())
                }
                currentSession?.active == true -> {
                    rollbackSessionLocked(state, "Salida a primer plano ($packageName)")
                }
                else -> "Sin juego activo."
            }
        }
    }

    suspend fun startManualSession(game: GameEntry): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            if (state.activeGameSession?.active == true && state.activeGameSession.packageName != game.packageName) {
                rollbackSessionLocked(state, "Cambio manual a ${game.name}")
            }
            startSessionLocked(game, repository.stateFlow.first())
        }
    }

    suspend fun rollbackActiveSession(reason: String = "Rollback manual"): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            rollbackSessionLocked(state, reason)
        }
    }

    suspend fun recoverAfterBootOrCrash(): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            val loadedJournal = journalStore.load()
            val hasUnrolledSession = loadedJournal.entries.any { entry ->
                entry.action.startsWith("Apex Session:") && !entry.rolledBack && entry.status == JournalStatus.OK
            }
            if (state.activeGameSession?.active == true || hasUnrolledSession) {
                rollbackSessionLocked(state, "BootRecoveryReceiver tras reinicio del dispositivo")
            } else {
                "Sin sesiones pendientes de recuperación tras reinicio."
            }
        }
    }

    suspend fun evaluateAndHandleThermal(): Pair<ApexThermalAction, String> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            val snap = inspector.captureSnapshotSafe(shizukuBridge.queryStatus()).snapshot
            val decision = ThermalGuard.evaluateApexSessionThermal(
                snap.tempCelsius,
                snap.systemThermalStatus,
                state.thermalGuardConfig
            )
            val session = state.activeGameSession
            when (decision.action) {
                ApexThermalAction.FORCE_ROLLBACK -> {
                    if (session?.active == true) {
                        rollbackSessionLocked(state, decision.reason)
                    }
                    decision.action to decision.reason
                }
                ApexThermalAction.DEGRADE_TO_BALANCED -> {
                    if (session?.active == true && !session.thermalDegraded) {
                        degradeSessionLocked(state, session, decision.reason)
                    }
                    decision.action to decision.reason
                }
                ApexThermalAction.OPTIMAL -> decision.action to decision.reason
            }
        }
    }

    suspend fun freeHibernationAppsNow(): String = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                return@withLock "Shizuku UID 2000 requerido para hibernar apps seleccionadas."
            }
            val activePkg = state.activeGameSession?.packageName
            val targets = state.apexConfig.hibernationPackages.filter { it != activePkg }
            if (targets.isEmpty()) {
                return@withLock "No hay apps configuradas en la lista de hibernación segura."
            }
            shizukuBridge.bindShellUserService(appContext)
            var stoppedCount = 0
            val rejected = mutableListOf<String>()
            for (pkg in targets) {
                val cmd = "am force-stop $pkg"
                val outcome = executeValidatedRawCommand(cmd, state)
                if (outcome.first) stoppedCount++ else rejected += "$pkg (${outcome.second})"
            }
            val detail = "Hibernadas $stoppedCount/${targets.size} apps" +
                if (rejected.isNotEmpty()) " · Omitidas: ${rejected.take(3).joinToString(", ")}" else ""
            appendJournalRecord(
                action = "Hibernación segura Apex",
                moduleId = "atlas.apex_hibernation",
                command = "am force-stop [${targets.size} pkgs]",
                risk = RiskLevel.NORMAL,
                status = if (stoppedCount > 0) JournalStatus.OK else JournalStatus.ROLLED_BACK,
                reversible = false,
                rolledBack = false,
                beforeValue = "En ejecución",
                afterValue = "$stoppedCount detenidas",
                detail = detail
            )
            detail
        }
    }

    suspend fun compileAotForPackage(
        packageName: String,
        mode: String = "speed-profile",
        force: Boolean = true
    ): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            val state = repository.stateFlow.first()
            val sz = shizukuBridge.queryStatus()
            if (!sz.binderAlive || !sz.permissionGranted) {
                return@withLock false to "Shizuku UID 2000 requerido para compilar código AOT."
            }
            val safeMode = if (mode == "everything") "everything" else "speed-profile"
            val rawCmd = if (force) {
                "cmd package compile -m $safeMode -f $packageName"
            } else {
                "cmd package compile -m $safeMode $packageName"
            }
            val allowlist = allowlistExecutor.mergeFactoryRules(state.allowlist, AtlasDefaults.factoryAllowlist)
            val validation = allowlistExecutor.validate(rawCmd, allowlist, state.blacklist)
            if (!validation.allowed) {
                return@withLock false to validation.reason
            }
            val argv = validation.normalizedCommand.split(whitespaceRegex)
            val res = shizukuBridge.executeViaUserServiceOrShell(argv, timeoutSeconds = 60L)
            val ok = res.exitCode == 0
            val detail = when {
                ok -> "Compilación AOT ($safeMode) completada para $packageName. ${res.stdout.trim().take(100)}".trim()
                res.timedOut -> "Compilación AOT ($safeMode) sigue ejecutándose en segundo plano (timeout 60 s)."
                else -> "Compilación AOT falló (${res.summary})."
            }
            if (ok) {
                repository.update { current ->
                    current.copy(
                        games = current.games.map { g ->
                            if (g.packageName == packageName) g.copy(artCompiled = true, aotCompiledMode = safeMode)
                            else g
                        }
                    )
                }
            }
            appendJournalRecord(
                action = "Optimización AOT ($safeMode)",
                moduleId = "atlas.aot_compile",
                command = validation.normalizedCommand,
                risk = RiskLevel.AVANZADO,
                status = if (ok) JournalStatus.OK else JournalStatus.FAILED_VERIFICATION,
                reversible = false,
                rolledBack = false,
                beforeValue = "JIT / Mixto",
                afterValue = if (ok) "AOT $safeMode" else "Sin cambio",
                detail = detail
            )
            ok to detail
        }
    }

    private suspend fun startSessionLocked(game: GameEntry, state: AtlasPersistedState): String {
        val sz = shizukuBridge.queryStatus()
        val snap = inspector.captureSnapshotSafe(sz).snapshot
        val thermalDecision = ThermalGuard.evaluateApexSessionThermal(
            snap.tempCelsius,
            snap.systemThermalStatus,
            state.thermalGuardConfig
        )
        if (thermalDecision.action == ApexThermalAction.FORCE_ROLLBACK) {
            appendJournalRecord(
                action = "Apex Session: ${game.name}",
                moduleId = "atlas.apex_engine",
                command = "cmd game set --mode 1 ${game.packageName}",
                risk = RiskLevel.NORMAL,
                status = JournalStatus.BLOCKED_THERMAL,
                reversible = false,
                rolledBack = false,
                beforeValue = "${snap.tempCelsius} °C",
                afterValue = "Bloqueado",
                detail = thermalDecision.reason
            )
            return thermalDecision.reason
        }

        if (sz.binderAlive && sz.permissionGranted) {
            shizukuBridge.bindShellUserService(appContext)
        }

        val (physW, physH, physDpi) = readRealDisplayMetrics()
        val scalePlan = AtlasDefaults.calculateProportionalScale(
            physicalWidth = physW,
            physicalHeight = physH,
            physicalDpi = physDpi,
            percent = game.resolutionPercent
        )

        val prevMasterSync = runCatching { ContentResolver.getMasterSyncAutomatically() }.getOrNull()
        runCatching { ContentResolver.setMasterSyncAutomatically(false) }

        val targetMode = if (thermalDecision.action == ApexThermalAction.DEGRADE_TO_BALANCED) {
            GameMode.STANDARD
        } else {
            game.gameMode
        }

        var prevPeakHz: String? = null
        var prevMinHz: String? = null
        var prevWmSize: String? = null
        var prevWmDensity: Int? = null
        var usedGameOverlay = false
        val softHibernatedBuckets = mutableMapOf<String, String>()

        val hasUid2000 = snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000
        if (hasUid2000) {
            prevWmSize = shizukuBridge.executeViaUserServiceOrShell(listOf("wm", "size")).stdout.trim().ifBlank { null }
            prevWmDensity = EffectVerifier.parseWmDensityOverride(
                shizukuBridge.executeViaUserServiceOrShell(listOf("wm", "density")).stdout
            )
            prevPeakHz = shizukuBridge.executeViaUserServiceOrShell(
                listOf("settings", "get", "system", "peak_refresh_rate")
            ).stdout.trim().ifBlank { null }
            prevMinHz = shizukuBridge.executeViaUserServiceOrShell(
                listOf("settings", "get", "system", "min_refresh_rate")
            ).stdout.trim().ifBlank { null }

            val downscaleStr = EffectVerifier.downscaleStringForPercent(game.resolutionPercent)
            val safeFps = when (game.targetFps) {
                30, 45, 60, 90, 120 -> game.targetFps
                else -> 60
            }

            if (game.resolutionPercent < 100 && thermalDecision.action == ApexThermalAction.OPTIMAL) {
                val wantOverlayApi = state.apexConfig.preferNativeGameOverlay && game.useGameOverlay
                if (wantOverlayApi) {
                    val overlayPutCmd = EffectVerifier.buildGameOverlayPutCommand(
                        packageName = game.packageName,
                        percent = game.resolutionPercent,
                        targetFps = safeFps
                    )
                    executeValidatedRawCommand(overlayPutCmd, state)
                    executeValidatedRawCommand(
                        "cmd game set --mode ${targetMode.numericString} --fps $safeFps --downscale $downscaleStr ${game.packageName}",
                        state
                    )
                    val verifyOut = shizukuBridge.executeViaUserServiceOrShell(listOf("dumpsys", "game")).stdout
                    val verification = EffectVerifier.verifyGameOverlayConfig(
                        packageName = game.packageName,
                        expectedDownscale = downscaleStr,
                        expectedFps = safeFps,
                        dumpsysGameOut = verifyOut
                    )
                    usedGameOverlay = verification.ok
                    if (!usedGameOverlay) {
                        executeValidatedRawCommand(scalePlan.wmSizeCommand, state)
                        executeValidatedRawCommand(scalePlan.wmDensityCommand, state)
                    }
                } else {
                    executeValidatedRawCommand(
                        "cmd game set --mode ${targetMode.numericString} --fps $safeFps --downscale $downscaleStr ${game.packageName}",
                        state
                    )
                    executeValidatedRawCommand(scalePlan.wmSizeCommand, state)
                    executeValidatedRawCommand(scalePlan.wmDensityCommand, state)
                }
            } else {
                executeValidatedRawCommand(
                    "cmd game set --mode ${targetMode.numericString} --fps $safeFps --downscale $downscaleStr ${game.packageName}",
                    state
                )
            }

            val parsedHz = Regex("""(60|90|120)""").find(game.targetHzLabel)?.groupValues?.get(1)
            if (parsedHz != null) {
                executeValidatedRawCommand("settings put system peak_refresh_rate $parsedHz", state)
                executeValidatedRawCommand("settings put system min_refresh_rate $parsedHz", state)
            }

            val animVal = game.animationScale.value
            executeValidatedRawCommand("settings put global window_animation_scale $animVal", state)
            executeValidatedRawCommand("settings put global transition_animation_scale $animVal", state)
            executeValidatedRawCommand("settings put global animator_duration_scale $animVal", state)

            if (targetMode == GameMode.PERFORMANCE) {
                executeValidatedRawCommand("cmd power set-fixed-performance-mode-enabled true", state)
            }

            // Hibernación suave reversible (Standby Buckets + AppOps RUN_ANY_IN_BACKGROUND) + force-stop opcional
            state.apexConfig.hibernationPackages
                .filter { it != game.packageName }
                .forEach { bgPkg ->
                    val origBucket = parseBucketLabel(
                        shizukuBridge.executeViaUserServiceOrShell(
                            listOf("am", "get-standby-bucket", bgPkg)
                        ).stdout
                    )
                    if (origBucket != null) {
                        softHibernatedBuckets[bgPkg] = origBucket
                    }
                    executeValidatedRawCommand("am set-standby-bucket $bgPkg restricted", state)
                    executeValidatedRawCommand("cmd appops set $bgPkg RUN_ANY_IN_BACKGROUND ignore", state)
                    executeValidatedRawCommand("am force-stop $bgPkg", state)
                }
        }

        // Red de baja latencia Wi-Fi (API 29+)
        val wifiLockHeld = if (state.apexConfig.wifiLowLatencyEnabled) {
            networkLatencyController.acquireIfWifi().held
        } else {
            false
        }

        // Política DND nativa (con fallback a `cmd notification set_dnd priority` si no hay policy access)
        var prevInterruptionFilter: Int? = null
        if (game.dndEnabled && state.apexConfig.dndPolicyInGameEnabled) {
            val dndRes = notificationPolicyController.applyInGameDnd()
            if (dndRes.applied) {
                prevInterruptionFilter = dndRes.prevFilter
            } else if (hasUid2000) {
                executeValidatedRawCommand("cmd notification set_dnd priority", state)
            }
        } else if (game.dndEnabled && hasUid2000) {
            executeValidatedRawCommand("cmd notification set_dnd priority", state)
        }

        val wantOverlay = game.autoOverlay || state.apexConfig.overlayEnabled
        val wantFirewall = game.autoFirewall && state.apexConfig.firewallPackages.isNotEmpty()
        var firewallStarted = false

        if (wantOverlay && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M &&
            android.provider.Settings.canDrawOverlays(appContext)
        ) {
            runCatching {
                val intent = Intent(appContext, AtlasOverlayService::class.java).apply {
                    action = AtlasOverlayService.ACTION_START_SESSION
                    putExtra(AtlasOverlayService.EXTRA_GAME_PACKAGE, game.packageName)
                    putExtra(AtlasOverlayService.EXTRA_GAME_NAME, game.name)
                }
                ContextCompat.startForegroundService(appContext, intent)
            }
        }

        if (wantFirewall && VpnService.prepare(appContext) == null) {
            val safeTargets = GameFirewallVpnService.sanitizeBlockedPackages(
                rawPackages = state.apexConfig.firewallPackages,
                activeGamePackage = game.packageName
            )
            if (safeTargets.isNotEmpty()) {
                runCatching {
                    val vpnIntent = Intent(appContext, GameFirewallVpnService::class.java).apply {
                        action = GameFirewallVpnService.ACTION_START
                        putStringArrayListExtra(
                            GameFirewallVpnService.EXTRA_BLOCKED_PACKAGES,
                            ArrayList(safeTargets)
                        )
                        putExtra(GameFirewallVpnService.EXTRA_ACTIVE_GAME_PKG, game.packageName)
                    }
                    ContextCompat.startForegroundService(appContext, vpnIntent)
                    firewallStarted = true
                }
            }
        }

        val sessionSnap = GameSessionSnapshot(
            active = true,
            packageName = game.packageName,
            gameName = game.name,
            prevAnimationScale = String.format(Locale.US, "%.1f", snap.windowAnimationScale),
            prevDndZenMode = snap.dndZenMode,
            prevWmSizeOverride = prevWmSize,
            prevFixedPerformance = snap.fixedPerformanceMode == true,
            startedAtEpochMs = System.currentTimeMillis(),
            prevWmDensity = prevWmDensity,
            prevMasterSync = prevMasterSync,
            prevPeakRefreshRate = prevPeakHz,
            prevMinRefreshRate = prevMinHz,
            overlayActive = wantOverlay,
            firewallActive = firewallStarted,
            thermalDegraded = thermalDecision.action == ApexThermalAction.DEGRADE_TO_BALANCED,
            prevInterruptionFilter = prevInterruptionFilter,
            usedGameOverlay = usedGameOverlay,
            softHibernatedBuckets = softHibernatedBuckets,
            wifiLockHeld = wifiLockHeld
        )

        repository.update {
            it.copy(
                activeGameSession = sessionSnap,
                apexConfig = it.apexConfig.copy(masterSyncPausedBySession = true)
            )
        }

        val scaleModeDesc = when {
            game.resolutionPercent >= 100 -> "100% Nativo"
            usedGameOverlay -> "game_overlay ${game.resolutionPercent}%"
            else -> "${scalePlan.targetWidth}x${scalePlan.targetHeight} (wm fallback)"
        }
        appendJournalRecord(
            action = "Apex Session: ${game.name}",
            moduleId = "atlas.apex_engine",
            command = if (usedGameOverlay) {
                EffectVerifier.buildGameOverlayPutCommand(game.packageName, game.resolutionPercent, game.targetFps)
            } else {
                "cmd game set --mode ${targetMode.numericString} ${game.packageName} | ${scalePlan.wmSizeCommand}"
            },
            risk = RiskLevel.NORMAL,
            status = JournalStatus.OK,
            reversible = true,
            rolledBack = false,
            beforeValue = "anim=${sessionSnap.prevAnimationScale} · ${physW}x${physH}@${physDpi}dpi",
            afterValue = "modo=${targetMode.numericCode} · $scaleModeDesc" +
                if (wifiLockHeld) " · WifiLock" else "",
            detail = if (hasUid2000) "Perfil Apex Ultra aplicado con Shizuku UID 2000." else "Sesión iniciada sin Shizuku (solo ajustes locales)."
        )

        return "Apex Ultra activo para ${game.name} ($scaleModeDesc · modo ${targetMode.label})."
    }

    private suspend fun degradeSessionLocked(
        state: AtlasPersistedState,
        session: GameSessionSnapshot,
        reason: String
    ) {
        val sz = shizukuBridge.queryStatus()
        if (sz.binderAlive && sz.permissionGranted) {
            session.packageName?.let { pkg ->
                executeValidatedRawCommand(EffectVerifier.buildGameOverlayDeleteCommand(pkg), state)
                executeValidatedRawCommand("cmd game set --mode 1 --fps 60 --downscale 1.0 $pkg", state)
            }
            restoreDisplayOverrides(state, session)
            executeValidatedRawCommand("cmd power set-fixed-performance-mode-enabled false", state)
        }
        repository.update { current ->
            current.copy(activeGameSession = current.activeGameSession?.copy(thermalDegraded = true))
        }
        appendJournalRecord(
            action = "Degradación térmica Apex (>41 °C)",
            moduleId = "atlas.thermal_guard",
            command = "cmd game set --mode 1 ${session.packageName.orEmpty()}",
            risk = RiskLevel.SEGURO,
            status = JournalStatus.OK,
            reversible = true,
            rolledBack = false,
            beforeValue = "Apex Rendimiento",
            afterValue = "Equilibrado (1.0x)",
            detail = reason
        )
    }

    private suspend fun rollbackSessionLocked(state: AtlasPersistedState, reason: String): String {
        val session = state.activeGameSession
        val sz = shizukuBridge.queryStatus()
        val hasUid2000 = sz.binderAlive && sz.permissionGranted

        val restoreSync = session?.prevMasterSync ?: true
        runCatching { ContentResolver.setMasterSyncAutomatically(restoreSync) }
        networkLatencyController.release()
        notificationPolicyController.restoreInterruptionFilter(session?.prevInterruptionFilter)

        if (hasUid2000) {
            shizukuBridge.bindShellUserService(appContext)
            SurfaceFlingerFpsProbe.disableCapture(bridge = shizukuBridge)
            session?.packageName?.let { pkg ->
                executeValidatedRawCommand(EffectVerifier.buildGameOverlayDeleteCommand(pkg), state)
                executeValidatedRawCommand("cmd game set --mode 1 --fps 0 --downscale 1.0 $pkg", state)
            }
            session?.softHibernatedBuckets?.forEach { (bgPkg, prevBucket) ->
                val targetBucket = prevBucket.takeIf { it in restorableBuckets } ?: "working_set"
                executeValidatedRawCommand("am set-standby-bucket $bgPkg $targetBucket", state)
                executeValidatedRawCommand("cmd appops set $bgPkg RUN_ANY_IN_BACKGROUND allow", state)
            }
            restoreDisplayOverrides(state, session)
            executeValidatedRawCommand("cmd notification set_dnd off", state)
            executeValidatedRawCommand("cmd power set-fixed-performance-mode-enabled false", state)

            val prevAnim = session?.prevAnimationScale?.takeIf {
                it in setOf("0.0", "0.1", "0.2", "0.5", "1.0")
            } ?: "1.0"
            executeValidatedRawCommand("settings put global window_animation_scale $prevAnim", state)
            executeValidatedRawCommand("settings put global transition_animation_scale $prevAnim", state)
            executeValidatedRawCommand("settings put global animator_duration_scale $prevAnim", state)

            val prevPeak = session?.prevPeakRefreshRate?.takeIf { it in setOf("60", "90", "120", "60.0", "90.0", "120.0") }
            if (prevPeak != null) {
                executeValidatedRawCommand("settings put system peak_refresh_rate $prevPeak", state)
            }
            val prevMin = session?.prevMinRefreshRate?.takeIf { it in setOf("60", "90", "120", "60.0", "90.0", "120.0") }
            if (prevMin != null) {
                executeValidatedRawCommand("settings put system min_refresh_rate $prevMin", state)
            }
        }

        runCatching {
            val stopOverlay = Intent(appContext, AtlasOverlayService::class.java).apply {
                action = AtlasOverlayService.ACTION_STOP_SESSION
            }
            appContext.startService(stopOverlay)
        }
        runCatching {
            val stopVpn = Intent(appContext, GameFirewallVpnService::class.java).apply {
                action = GameFirewallVpnService.ACTION_STOP
            }
            appContext.startService(stopVpn)
        }

        repository.update {
            it.copy(
                activeGameSession = null,
                apexConfig = it.apexConfig.copy(masterSyncPausedBySession = false)
            )
        }

        val loaded = journalStore.load().entries.map { entry ->
            if (entry.action.startsWith("Apex Session:") && !entry.rolledBack) {
                entry.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK)
            } else entry
        }
        journalStore.saveListAtomic(loaded)

        appendJournalRecord(
            action = "Rollback automático Apex Ultra",
            moduleId = "atlas.apex_rollback",
            command = "device_config delete game_overlay | restaurar wm size/density previos | cmd game set --mode 1 | SurfaceFlinger -disable",
            risk = RiskLevel.SEGURO,
            status = JournalStatus.ROLLED_BACK,
            reversible = false,
            rolledBack = true,
            beforeValue = session?.gameName ?: "Sesión previa",
            afterValue = "Valores previos de pantalla restaurados",
            detail = reason
        )

        return "Rollback completado ($reason)."
    }

    private suspend fun restoreDisplayOverrides(state: AtlasPersistedState, session: GameSessionSnapshot?) {
        // Never fight user's persistent display overrides on game-session rollback.
        val sizeOverride = session?.prevWmSizeOverride?.let(EffectVerifier::parseWmSizeOverride)
            ?: state.resolutionOverride?.trim()?.takeIf { it.isNotEmpty() }
        val sizeCommand = sizeOverride?.let { "wm size $it" } ?: "wm size reset"
        executeValidatedRawCommand(sizeCommand, state)

        val persistedSwDpi = state.smallestWidthOverrideDp?.let { sw ->
            val metrics = appContext.resources.displayMetrics
            com.atlascore.android.core.system.BankModeAndDisplayManager.calculateDpiForSmallestWidth(
                metrics.widthPixels.coerceAtLeast(720),
                metrics.heightPixels.coerceAtLeast(1280),
                sw
            )
        }
        val densityOverride = session?.prevWmDensity?.takeIf { it in 160..640 }
            ?: persistedSwDpi?.takeIf { it in 160..640 }
            ?: state.dpiOverride?.takeIf { it in 160..640 }
        val densityCommand = densityOverride?.let { "wm density $it" } ?: "wm density reset"
        executeValidatedRawCommand(densityCommand, state)
    }

    private fun parseBucketLabel(rawOut: String): String? {
        val clean = rawOut.trim().lowercase(Locale.US)
        return when (clean) {
            "5", "exempted" -> "active"
            "10", "active" -> "active"
            "20", "working_set" -> "working_set"
            "30", "frequent" -> "frequent"
            "40", "rare" -> "rare"
            "45", "restricted" -> "restricted"
            else -> null
        }
    }

    private suspend fun executeValidatedRawCommand(
        rawCommand: String,
        state: AtlasPersistedState
    ): Pair<Boolean, String> {
        val allowlist = allowlistExecutor.mergeFactoryRules(state.allowlist, AtlasDefaults.factoryAllowlist)
        val validation = allowlistExecutor.validate(rawCommand, allowlist, state.blacklist)
        if (!validation.allowed) {
            return false to validation.reason
        }
        val argv = validation.normalizedCommand.split(whitespaceRegex)
        val res = shizukuBridge.executeViaUserServiceOrShell(argv)
        return (res.exitCode == 0) to res.summary
    }

    private suspend fun appendJournalRecord(
        action: String,
        moduleId: String,
        command: String,
        risk: RiskLevel,
        status: JournalStatus,
        reversible: Boolean,
        rolledBack: Boolean,
        beforeValue: String?,
        afterValue: String?,
        detail: String
    ) {
        val loaded = journalStore.load()
        val prev = loaded.entries.firstOrNull()
        val ts = Instant.now().toString()
        val id = "tx_${UUID.randomUUID().toString().take(8)}"
        val seq = (prev?.seq ?: 0L) + 1L
        val prevHash = prev?.hash ?: AtlasDefaults.GENESIS_HASH
        val hash = Sha256ChainVerifier.computeEntryHash(
            prevHash = prevHash,
            id = id,
            timestampIso = ts,
            command = command,
            status = status.name,
            ciphertextBase64 = ""
        )
        val entry = JournalEntry(
            id = id,
            seq = seq,
            timestampIso = ts,
            action = action,
            moduleId = moduleId,
            command = command,
            risk = risk,
            status = status,
            reversible = reversible,
            rolledBack = rolledBack,
            keyPath = moduleId,
            beforeValue = beforeValue,
            afterValue = afterValue,
            diagnosticDetail = detail,
            steps = listOf(
                JournalStepTrace("Pre-check", "ok", "AllowlistExecutor + ThermalGuard validados.", ts),
                JournalStepTrace("Execute", if (status == JournalStatus.BLOCKED_THERMAL) "blocked" else "ok", detail, ts),
                JournalStepTrace("Journal", "ok", "Sellado AES-256-GCM + SHA-256.", ts)
            ),
            prevHash = prevHash,
            hash = hash
        )
        journalStore.sealAndPersist(loaded.entries, entry)
    }

    private fun readRealDisplayMetrics(): Triple<Int, Int, Int> {
        val dm = DisplayMetrics()
        val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            val bounds = wm.maximumWindowMetrics.bounds
            val dpi = appContext.resources.configuration.densityDpi.takeIf { it > 0 }
                ?: appContext.resources.displayMetrics.densityDpi
            return Triple(
                minOf(bounds.width(), bounds.height()),
                maxOf(bounds.width(), bounds.height()),
                dpi
            )
        }
        @Suppress("DEPRECATION")
        wm?.defaultDisplay?.getRealMetrics(dm)
        val w = if (dm.widthPixels > 0) dm.widthPixels else appContext.resources.displayMetrics.widthPixels
        val h = if (dm.heightPixels > 0) dm.heightPixels else appContext.resources.displayMetrics.heightPixels
        val dpi = (if (dm.densityDpi > 0) dm.densityDpi else appContext.resources.displayMetrics.densityDpi)
            .coerceIn(160, 640)
        return Triple(minOf(w, h), maxOf(w, h), dpi)
    }
}
