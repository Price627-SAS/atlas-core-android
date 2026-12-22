package com.atlascore.android.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.atlascore.android.BuildConfig
import com.atlascore.android.core.ai.AiInsight
import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.engine.AutomationEngine
import com.atlascore.android.core.engine.PsevjEngine
import com.atlascore.android.core.engine.PsevjRequest
import com.atlascore.android.core.engine.StepOutcome
import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AiChatMessage
import com.atlascore.android.core.model.AllowlistRule
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.AutomationRule
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.CustomThemeSpec
import com.atlascore.android.core.model.DeviceSnapshot
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.OnlineAiConfig
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.security.EncryptedJournalStore
import com.atlascore.android.core.security.Sha256ChainVerifier
import com.atlascore.android.core.system.AnimationController
import com.atlascore.android.core.system.BenchmarkReport
import com.atlascore.android.core.system.DeviceInspector
import com.atlascore.android.core.system.HardwareLab
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.ShizukuStatus
import java.io.File
import java.time.Instant
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AtlasViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = AtlasRepository(application)
    private val inspector = DeviceInspector(application)
    private val animationController = AnimationController(application)
    private val allowlistExecutor = AllowlistExecutor()
    private val psevjEngine = PsevjEngine(allowlistExecutor)
    private val journalStore = EncryptedJournalStore(application)
    private val shizukuBridge = ShizukuBridge()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    val persistedState: StateFlow<AtlasPersistedState> = repository.stateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AtlasPersistedState())

    private val _snapshot = MutableStateFlow(DeviceSnapshot())
    val snapshot: StateFlow<DeviceSnapshot> = _snapshot.asStateFlow()

    private val _shizukuStatus = MutableStateFlow(ShizukuStatus())
    val shizukuStatus: StateFlow<ShizukuStatus> = _shizukuStatus.asStateFlow()

    private val _journal = MutableStateFlow<List<JournalEntry>>(emptyList())
    val journal: StateFlow<List<JournalEntry>> = _journal.asStateFlow()

    private val _auditedApps = MutableStateFlow<List<AuditedAppInfo>>(emptyList())
    val auditedApps: StateFlow<List<AuditedAppInfo>> = _auditedApps.asStateFlow()

    private val _sensors = MutableStateFlow<List<String>>(emptyList())
    val sensors: StateFlow<List<String>> = _sensors.asStateFlow()

    private val _benchmarkReport = MutableStateFlow<BenchmarkReport?>(null)
    val benchmarkReport: StateFlow<BenchmarkReport?> = _benchmarkReport.asStateFlow()

    private val _aiInsight = MutableStateFlow<AiInsight?>(null)
    val aiInsight: StateFlow<AiInsight?> = _aiInsight.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _startupError = MutableStateFlow<String?>(null)
    val startupError: StateFlow<String?> = _startupError.asStateFlow()

    private val _startupWarnings = MutableStateFlow<List<String>>(emptyList())
    val startupWarnings: StateFlow<List<String>> = _startupWarnings.asStateFlow()

    init {
        runCatching {
            shizukuBridge.registerListeners {
                viewModelScope.launch(Dispatchers.IO) {
                    refreshDevice()
                }
            }
        }
        bootstrapAsync()
    }

    override fun onCleared() {
        shizukuBridge.unregisterListeners()
        super.onCleared()
    }

    fun retryStartup() {
        _startupError.value = null
        bootstrapAsync()
    }

    private fun bootstrapAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            val warnings = mutableListOf<String>()
            try {
                val szStatus = shizukuBridge.queryStatus()
                _shizukuStatus.value = szStatus
                szStatus.error?.let { warnings += "Shizuku: $it" }

                val inspection = inspector.captureSnapshotSafe(szStatus)
                _snapshot.value = inspection.snapshot
                warnings += inspection.warnings
                syncActiveProfileWithRealScale(inspection.snapshot.windowAnimationScale)
                _aiInsight.value = LocalAiEngine.evaluate(inspection.snapshot, persistedState.value.aiWeights)
            } catch (t: Throwable) {
                _startupError.value = DiagnosticSanitizer.redact(
                    "${t.javaClass.simpleName}: ${t.message ?: "Error al inspeccionar el dispositivo."}"
                )
            }

            runCatching {
                val loaded = journalStore.load()
                _journal.value = loaded.entries
                if (loaded.keyInvalidated) {
                    repository.update { it.copy(keyInvalidationDetected = true) }
                    warnings += loaded.errorMessage ?: "Diario en cuarentena por clave invalidada."
                }
            }.onFailure {
                warnings += "Diario: ${it.javaClass.simpleName}"
            }

            runCatching {
                _auditedApps.value = inspector.auditInstalledApps()
            }.onFailure {
                warnings += "Auditoría: ${it.javaClass.simpleName}"
            }

            runCatching {
                _sensors.value = inspector.listHardwareSensors()
            }

            runCatching {
                val crashFile = File(getApplication<Application>().filesDir, "last_crash.log")
                if (crashFile.exists()) {
                    warnings += "Registro previo de cierre detectado (disponible en diagnóstico redactado)."
                }
            }

            _startupWarnings.value = warnings
        }
    }

    /**
     * Ensures the displayed active profile stays coherent with the real animation scale
     * when the active profile is one of the 4 base scale profiles (unless user chose a custom/named mode).
     */
    private suspend fun syncActiveProfileWithRealScale(realScale: Float) {
        val currentId = persistedState.value.activeProfileId
        val specialProfiles = setOf("trabajo", "estudio", "viaje", "noche", "personalizado")
        if (currentId in specialProfiles) return
        val matchedId = AtlasDefaults.profileIdForAnimationScale(realScale)
        if (matchedId != currentId) {
            repository.update { it.copy(activeProfileId = matchedId) }
        }
    }

    fun clearMessage() {
        _statusMessage.value = null
    }

    fun refreshDevice() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val inspection = inspector.captureSnapshotSafe(sz)
            _snapshot.value = inspection.snapshot
            syncActiveProfileWithRealScale(inspection.snapshot.windowAnimationScale)
            _aiInsight.value = LocalAiEngine.evaluate(inspection.snapshot, persistedState.value.aiWeights)
            if (inspection.warnings.isNotEmpty()) {
                _startupWarnings.value = inspection.warnings
            }
        }
    }

    fun requestShizukuAuthorization() {
        val sz = shizukuBridge.queryStatus()
        _shizukuStatus.value = sz
        if (!sz.binderAlive) {
            _statusMessage.value = "Inicia el servicio Shizuku primero (ADB inalámbrico o root)."
            return
        }
        if (sz.permissionGranted) {
            refreshDevice()
            _statusMessage.value = "Shizuku ya está autorizado (UID ${sz.uid})."
            return
        }
        val requested = shizukuBridge.requestAuthorization()
        if (!requested) {
            _statusMessage.value = "No se pudo abrir el diálogo de Shizuku."
        }
    }

    fun buildRedactedDiagnostics(): String {
        val snap = _snapshot.value
        val sz = _shizukuStatus.value
        val crashLog = runCatching {
            val f = File(getApplication<Application>().filesDir, "last_crash.log")
            if (f.exists()) f.readText(Charsets.UTF_8).take(1500) else "Ninguno"
        }.getOrDefault("No legible")

        val lastTx = _journal.value.firstOrNull()?.let {
            "#${it.seq} ${it.status.name} | ${it.command} | ${it.diagnosticDetail}"
        } ?: "Ninguna"

        val raw = buildString {
            appendLine("Atlas Core ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Android API: ${Build.VERSION.SDK_INT} · ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("PrivilegeMode: ${snap.privilegeMode}")
            appendLine("Shizuku: binder=${sz.binderAlive} granted=${sz.permissionGranted} ver=${sz.shizukuVersion} uid=${sz.uid}")
            appendLine("Battery: ${snap.batteryPct}% charging=${snap.charging} temp=${String.format(Locale.US, "%.1f", snap.tempCelsius)}C (${snap.thermalStatusLabel})")
            appendLine("RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB · Storage: ${snap.storageUsedGb}/${snap.storageTotalGb} GB")
            appendLine("Display: ${snap.densityDpi} dpi · ${snap.refreshRateHz} Hz")
            appendLine("Network: ${snap.networkTransport} vpn=${snap.vpnActive}")
            appendLine("AnimationScales: w=${snap.windowAnimationScale} t=${snap.transitionAnimationScale} a=${snap.animatorDurationScale}")
            appendLine("PrivateDNS: ${DiagnosticSanitizer.maskPrivateDnsHost(snap.privateDnsHost)}")
            appendLine("LastJournal: $lastTx")
            appendLine("Warnings: ${_startupWarnings.value.joinToString("; ").ifEmpty { "Ninguna" }}")
            appendLine("LastCrash: $crashLog")
        }
        return DiagnosticSanitizer.redact(raw, snap.privateDnsHost)
    }

    // --- Theme & customization ---

    fun setTheme(preset: ThemePreset) {
        viewModelScope.launch {
            repository.update { it.copy(themePreset = preset) }
        }
    }

    fun setDarkModeOverride(dark: Boolean?) {
        viewModelScope.launch {
            repository.update { it.copy(darkModeOverride = dark) }
        }
    }

    fun setCornerRadius(radiusDp: Int) {
        viewModelScope.launch {
            repository.update { it.copy(cornerRadiusDp = radiusDp.coerceIn(6, 28)) }
        }
    }

    fun setFontScale(scale: Float) {
        viewModelScope.launch {
            repository.update { it.copy(fontScale = scale.coerceIn(0.85f, 1.3f)) }
        }
    }

    fun saveCustomTheme(name: String) {
        viewModelScope.launch {
            val s = persistedState.value
            val custom = CustomThemeSpec(
                id = "theme_${System.currentTimeMillis()}",
                name = name.trim().ifBlank { "Tema propio ${s.customThemes.size + 1}" },
                basePreset = s.themePreset,
                darkModeOverride = s.darkModeOverride,
                accentHex = s.accentHex ?: "#0E6B59",
                cornerRadiusDp = s.cornerRadiusDp,
                fontScale = s.fontScale
            )
            repository.update { it.copy(customThemes = listOf(custom) + it.customThemes) }
            _statusMessage.value = "Tema «${custom.name}» guardado en un toque."
        }
    }

    fun applyCustomTheme(spec: CustomThemeSpec) {
        viewModelScope.launch {
            repository.update {
                it.copy(
                    themePreset = spec.basePreset,
                    darkModeOverride = spec.darkModeOverride,
                    cornerRadiusDp = spec.cornerRadiusDp,
                    fontScale = spec.fontScale,
                    accentHex = spec.accentHex
                )
            }
            _statusMessage.value = "Tema «${spec.name}» aplicado."
        }
    }

    fun exportCustomThemesJson(): String = runCatching {
        json.encodeToString(persistedState.value.customThemes)
    }.getOrDefault("[]")

    // --- Favorites / recents ---

    fun toggleFavorite(featureId: String) {
        viewModelScope.launch {
            repository.update { st ->
                val updated = if (featureId in st.favoriteFeatureIds) st.favoriteFeatureIds - featureId
                else st.favoriteFeatureIds + featureId
                st.copy(favoriteFeatureIds = updated)
            }
        }
    }

    private suspend fun recordRecent(featureId: String) {
        repository.update { st ->
            val updated = (listOf(featureId) + st.recentFeatureIds.filterNot { it == featureId }).take(10)
            st.copy(recentFeatureIds = updated)
        }
    }

    // --- Core Shizuku/P-S-E-V-J Execution (FIXED v2.3.0) ---

    private fun applyAllAnimationScalesDetailed(
        scale: AnimationScale,
        mode: PrivilegeMode
    ): StepOutcome {
        if (mode == PrivilegeMode.SHIZUKU_UID2000) {
            val s = scale.value
            val keys = listOf(
                "window_animation_scale",
                "transition_animation_scale",
                "animator_duration_scale"
            )
            val summaries = mutableListOf<String>()
            var allOk = true
            for (k in keys) {
                val res = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("settings", "put", "global", k, s))
                }
                summaries += "$k: ${res.summary}"
                if (res.exitCode != 0) allOk = false
            }
            return StepOutcome(allOk, summaries.joinToString(" | "))
        }
        val ok = animationController.applyAllScales(scale)
        return StepOutcome(ok, if (ok) "WRITE_SECURE_SETTINGS OK -> ${scale.value}" else "WRITE_SECURE_SETTINGS rechazado (SecurityException).")
    }

    private fun verifyAllAnimationScalesDetailed(
        expected: AnimationScale,
        mode: PrivilegeMode
    ): StepOutcome {
        if (mode == PrivilegeMode.SHIZUKU_UID2000) {
            val keys = listOf(
                "window_animation_scale",
                "transition_animation_scale",
                "animator_duration_scale"
            )
            val exp = expected.floatValue
            val details = mutableListOf<String>()
            var allMatch = true
            for (k in keys) {
                val res = runBlocking(Dispatchers.IO) {
                    shizukuBridge.executeValidatedCommand(listOf("settings", "get", "global", k))
                }
                val parsed = allowlistExecutor.parseAnimationScaleOutput(res.stdout)
                val matched = res.exitCode == 0 && parsed != null && kotlin.math.abs(parsed - exp) < 0.02f
                details += "$k=${parsed ?: res.stdout.ifBlank { "err" }}(exit=${res.exitCode})"
                if (!matched) allMatch = false
            }
            return StepOutcome(allMatch, "${details.joinToString(", ")} [esperado=$exp]")
        }
        val (ok, detail) = animationController.verifyAllScales(expected)
        return StepOutcome(ok, detail)
    }

    private fun learnFromPsevj(ok: Boolean, tempCelsius: Float) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(aiWeights = LocalAiEngine.updateWeightsFromFeedback(st.aiWeights, ok, tempCelsius))
            }
        }
    }

    fun applyAnimationScale(scale: AnimationScale, targetProfileId: String? = null) {
        viewModelScope.launch(Dispatchers.IO) {
            recordRecent("feat.anim_scales")
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val allowlist = allowlistExecutor.mergeFactoryRules(
                persistedState.value.allowlist,
                AtlasDefaults.factoryAllowlist
            )
            val blacklist = persistedState.value.blacklist
            val before = String.format(Locale.US, "%.1f", snap.windowAnimationScale)

            val result = psevjEngine.runDetailed(
                request = PsevjRequest(
                    action = "Escalas de animación (3 claves) → ${scale.value}x",
                    moduleId = "atlas.animation_scale_override",
                    command = "settings put global window_animation_scale ${scale.value}",
                    risk = RiskLevel.SEGURO,
                    keyPath = "settings.animation_scale",
                    beforeValue = before,
                    afterValue = scale.value,
                    requiresUid2000 = true
                ),
                privilegeMode = snap.privilegeMode,
                tempCelsius = snap.tempCelsius,
                batteryPct = snap.batteryPct,
                charging = snap.charging,
                allowlist = allowlist,
                blacklist = blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = { applyAllAnimationScalesDetailed(scale, snap.privilegeMode) },
                verify = { verifyAllAnimationScalesDetailed(scale, snap.privilegeMode) },
                rollback = {
                    val prevFloat = before.toFloatOrNull() ?: 1.0f
                    val prevEnum = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) }
                        ?: AnimationScale.X10
                    applyAllAnimationScalesDetailed(prevEnum, snap.privilegeMode)
                }
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)

            if (result.ok) {
                val resolvedProfile = targetProfileId ?: AtlasDefaults.profileIdForAnimationScale(scale.floatValue)
                repository.update { it.copy(activeProfileId = resolvedProfile) }
            }
            _aiInsight.value = LocalAiEngine.evaluate(afterSnap, persistedState.value.aiWeights)
            _statusMessage.value = result.message
        }
    }

    /**
     * Generic validated command executor for Phase B cards (Wi-Fi scan, touches, AOD, warm light,
     * brightness mode, GameManager, ART compile, DPI, fstrim, freeze/unfreeze).
     */
    fun executeValidatedFeatureCommand(
        featureId: String,
        title: String,
        moduleId: String,
        argv: List<String>,
        risk: RiskLevel,
        verifyArgv: List<String>? = null,
        expectedOutput: String? = null,
        rollbackArgv: List<String>? = null,
        requiresFstrimGuards: Boolean = false,
        riskOverrideConfirmed: Boolean = false
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            recordRecent(featureId)
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap
            val commandStr = argv.joinToString(" ")
            val allowlist = allowlistExecutor.mergeFactoryRules(
                persistedState.value.allowlist,
                AtlasDefaults.factoryAllowlist
            )

            val result = psevjEngine.runDetailed(
                request = PsevjRequest(
                    action = title,
                    moduleId = moduleId,
                    command = commandStr,
                    risk = risk,
                    keyPath = featureId,
                    beforeValue = "previo",
                    afterValue = expectedOutput ?: "aplicado",
                    requiresUid2000 = true,
                    requiresFstrimGuards = requiresFstrimGuards,
                    reversible = rollbackArgv != null,
                    riskOverrideConfirmed = riskOverrideConfirmed
                ),
                privilegeMode = snap.privilegeMode,
                tempCelsius = snap.tempCelsius,
                batteryPct = snap.batteryPct,
                charging = snap.charging,
                allowlist = allowlist,
                blacklist = persistedState.value.blacklist,
                previousEntry = _journal.value.firstOrNull(),
                execute = {
                    if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                        val res = runBlocking(Dispatchers.IO) {
                            shizukuBridge.executeValidatedCommand(argv)
                        }
                        StepOutcome(res.exitCode == 0, res.summary)
                    } else {
                        StepOutcome(false, "Requiere Shizuku UID 2000 autorizado.")
                    }
                },
                verify = {
                    if (verifyArgv != null && snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                        val res = runBlocking(Dispatchers.IO) {
                            shizukuBridge.executeValidatedCommand(verifyArgv)
                        }
                        val ok = if (expectedOutput != null) {
                            res.exitCode == 0 && res.stdout.trim() == expectedOutput.trim()
                        } else res.exitCode == 0
                        StepOutcome(ok, "verify ${res.summary}${if (expectedOutput != null) " exp=$expectedOutput" else ""}")
                    } else {
                        StepOutcome(true, "Exit code 0 (sin verificación adicional requerida)")
                    }
                },
                rollback = {
                    if (rollbackArgv != null && snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) {
                        runBlocking(Dispatchers.IO) { shizukuBridge.executeValidatedCommand(rollbackArgv) }
                    }
                }
            )

            _journal.value = journalStore.sealAndPersist(_journal.value, result.entry)
            val afterSnap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = afterSnap
            learnFromPsevj(result.ok, afterSnap.tempCelsius)
            _statusMessage.value = result.message
        }
    }

    fun runTodoListo() {
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            _shizukuStatus.value = sz
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = snap

            if (snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                val msg = "Modo sin Shizuku: diagnóstico activo y solo lectura UID 2000."
                repository.update { it.copy(lastTodoListoMessage = msg) }
                _statusMessage.value = msg
                return@launch
            }

            if (kotlin.math.abs(snap.windowAnimationScale - 0.5f) < 0.02f &&
                kotlin.math.abs(snap.transitionAnimationScale - 0.5f) < 0.02f &&
                kotlin.math.abs(snap.animatorDurationScale - 0.5f) < 0.02f
            ) {
                val msg = "Ya está óptimo. No se tocó nada."
                repository.update { it.copy(activeProfileId = "diario", lastTodoListoMessage = msg) }
                _statusMessage.value = msg
                return@launch
            }

            applyAnimationScale(AnimationScale.X05, targetProfileId = "diario")
            repository.update { it.copy(lastTodoListoMessage = "Todo listo ejecutó P-S-E-V-J hacia 0.5x.") }
        }
    }

    // --- Profiles ---

    fun applyProfile(profileId: String) {
        viewModelScope.launch {
            val current = persistedState.value
            val profile = (AtlasDefaults.builtInProfiles + current.customProfiles)
                .firstOrNull { it.id == profileId } ?: return@launch
            val sz = shizukuBridge.queryStatus()
            val snap = inspector.captureSnapshotSafe(sz).snapshot
            repository.update {
                it.copy(
                    activeProfileId = profile.id,
                    savedExitAnimationScale = it.savedExitAnimationScale
                        ?: String.format(Locale.US, "%.1f", snap.windowAnimationScale)
                )
            }
            if (snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(profile.animationScale, targetProfileId = profile.id)
            } else {
                _statusMessage.value = "Perfil «${profile.name}» seleccionado (solo lectura de animaciones sin Shizuku)."
            }
        }
    }

    fun exitProfileAndRestore() {
        viewModelScope.launch {
            val saved = persistedState.value.savedExitAnimationScale?.toFloatOrNull() ?: 1.0f
            val target = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - saved) }
                ?: AnimationScale.X10
            val restoredProfile = AtlasDefaults.profileIdForAnimationScale(target.floatValue)
            repository.update { it.copy(activeProfileId = restoredProfile, savedExitAnimationScale = null) }
            val sz = shizukuBridge.queryStatus()
            if (inspector.captureSnapshotSafe(sz).snapshot.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                applyAnimationScale(target, targetProfileId = restoredProfile)
            } else {
                _statusMessage.value = "Perfil restaurado a $restoredProfile."
            }
        }
    }

    // --- Games ---

    fun addCustomGame(name: String, packageName: String) {
        val cleanPkg = packageName.trim()
        if (!Regex("""^[a-zA-Z0-9._]+$""").matches(cleanPkg)) {
            _statusMessage.value = "Nombre de paquete inválido."
            return
        }
        viewModelScope.launch {
            val entry = GameEntry(packageName = cleanPkg, name = name.trim().ifBlank { cleanPkg }, isCustom = true)
            repository.update { st ->
                if (st.games.any { it.packageName == cleanPkg }) st
                else st.copy(games = listOf(entry) + st.games)
            }
            _statusMessage.value = "Juego «${entry.name}» añadido."
        }
    }

    fun applyGameMode(game: GameEntry, mode: String) {
        executeValidatedFeatureCommand(
            featureId = "feat.game_${game.packageName}",
            title = "GameManager ${game.name} → $mode",
            moduleId = "atlas.game_manager",
            argv = listOf("cmd", "game", "mode", mode, game.packageName),
            risk = RiskLevel.NORMAL,
            rollbackArgv = listOf("cmd", "game", "mode", "standard", game.packageName)
        )
    }

    fun compileGameArt(game: GameEntry) {
        executeValidatedFeatureCommand(
            featureId = "feat.art_${game.packageName}",
            title = "ART speed-profile ${game.name}",
            moduleId = "atlas.art_profile_compile",
            argv = listOf("cmd", "package", "compile", "-m", "speed-profile", game.packageName),
            risk = RiskLevel.AVANZADO
        )
    }

    // --- Hardware Lab ---

    fun runMicroBenchmark() {
        viewModelScope.launch(Dispatchers.IO) {
            val report = HardwareLab.runMicroBenchmark(getApplication())
            _benchmarkReport.value = report
            _statusMessage.value = report.summary
        }
    }

    // --- Automations ---

    fun toggleAutomationsPaused(paused: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(automationsPaused = paused) }
            _statusMessage.value = if (paused) "Automatizaciones en pausa global." else "Automatizaciones activas."
        }
    }

    fun toggleAutomationRule(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { st ->
                st.copy(automationRules = st.automationRules.map { if (it.id == id) it.copy(enabled = enabled) else it })
            }
        }
    }

    fun testAutomationRule(rule: AutomationRule) {
        val triggered = AutomationEngine.evaluateRules(
            rules = listOf(rule.copy(enabled = true, lastTriggeredEpochMs = 0L)),
            snap = _snapshot.value,
            paused = persistedState.value.automationsPaused,
            nowEpochMs = System.currentTimeMillis()
        )
        _statusMessage.value = if (triggered.isNotEmpty()) {
            "Regla «${rule.name}» se dispararía ahora → ${rule.actionSummary}"
        } else {
            "Regla «${rule.name}» no cumple umbral actual (o en pausa global)."
        }
    }

    // --- Local Neural AI ---

    fun setAiAutonomy(level: AiAutonomyLevel) {
        viewModelScope.launch {
            repository.update { it.copy(aiAutonomy = level) }
            _statusMessage.value = "Autonomía IA: ${level.label}."
        }
    }

    fun sendAiChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val userMsg = AiChatMessage(
                id = "u_${UUID.randomUUID().toString().take(8)}",
                role = "user",
                text = clean,
                timestampIso = Instant.now().toString()
            )
            val reply = LocalAiEngine.respondToChat(
                userText = clean,
                snap = _snapshot.value,
                weights = persistedState.value.aiWeights,
                autonomy = persistedState.value.aiAutonomy
            )
            repository.update { st ->
                val history = (st.aiChatHistory + userMsg + reply.assistantMessage).takeLast(40)
                st.copy(aiChatHistory = history)
            }
            if (reply.delegatedCommand == "RUN_TODO_LISTO") {
                runTodoListo()
            } else if (reply.delegatedProfileId != null) {
                applyProfile(reply.delegatedProfileId)
            }
        }
    }

    fun updateOnlineAiConfig(config: OnlineAiConfig) {
        viewModelScope.launch {
            repository.update { it.copy(onlineAiConfig = config) }
            _statusMessage.value = "Configuración IA online (${config.provider}) guardada."
        }
    }

    // --- System / Backup / Updates ---

    fun setUpdateChannel(channel: UpdateChannel) {
        viewModelScope.launch {
            repository.update { it.copy(updateChannel = channel) }
            _statusMessage.value = "Canal de actualización: ${channel.label}."
        }
    }

    fun setSafeMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.update { it.copy(safeModeEnabled = enabled) }
            _statusMessage.value = if (enabled) "Modo seguro activado." else "Modo normal activado."
        }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch {
            repository.update { it.copy(languageCode = code) }
        }
    }

    fun exportFullBackupJson(): String = runCatching {
        json.encodeToString(persistedState.value)
    }.getOrDefault("{}")

    // --- Allowlist / Blacklist ---

    fun toggleAllowlistRule(id: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(allowlist = state.allowlist.map { if (it.id == id) it.copy(enabled = enabled) else it })
            }
        }
    }

    fun addAllowlistRule(prefix: String, subcommand: String, allowedValues: String) {
        if (allowlistExecutor.hasInjectionCharacters(prefix) || allowlistExecutor.hasInjectionCharacters(subcommand)) {
            _statusMessage.value = "Rechazado: se detectaron metacaracteres de inyección."
            return
        }
        viewModelScope.launch {
            val rule = AllowlistRule(
                id = "wl.custom_${System.currentTimeMillis()}",
                prefix = prefix.trim(),
                subcommand = subcommand.trim(),
                allowedValues = allowedValues.trim(),
                risk = RiskLevel.AVANZADO,
                enabled = true,
                description = "Regla personalizada añadida por el usuario.",
                isFactory = false
            )
            repository.update { it.copy(allowlist = listOf(rule) + it.allowlist) }
            _statusMessage.value = "Regla añadida a la Lista Blanca."
        }
    }

    fun restoreFactoryAllowlist() {
        viewModelScope.launch {
            repository.update { it.copy(allowlist = AtlasDefaults.factoryAllowlist) }
            _statusMessage.value = "Lista Blanca restaurada a valores de fábrica."
        }
    }

    fun unlockBlacklistEntry(entry: BlacklistEntry) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(
                    blacklist = state.blacklist.map {
                        if (it.id == entry.id) it.copy(protected = false, unlockedAtIso = Instant.now().toString())
                        else it
                    }
                )
            }
            _statusMessage.value = "Desbloqueo de Riesgo registrado: ${entry.target}."
        }
    }

    fun protectBlacklistEntry(id: String) {
        viewModelScope.launch {
            repository.update { state ->
                state.copy(blacklist = state.blacklist.map { if (it.id == id) it.copy(protected = true, unlockedAtIso = null) else it })
            }
        }
    }

    // --- Journal ---

    fun verifyJournalIntegrity(): String {
        val result = Sha256ChainVerifier.verify(_journal.value)
        val msg = if (result.valid) {
            "Cadena SHA-256 íntegra (${result.checked} entradas)."
        } else {
            "Discrepancia detectada en ${result.brokenAtId}."
        }
        _statusMessage.value = msg
        return msg
    }

    fun decryptJournalPayload(entry: JournalEntry): String = journalStore.decryptEntry(entry)

    fun rollbackEntry(entry: JournalEntry) {
        if (!entry.reversible || entry.rolledBack) return
        viewModelScope.launch(Dispatchers.IO) {
            val sz = shizukuBridge.queryStatus()
            val mode = inspector.captureSnapshotSafe(sz).snapshot.privilegeMode
            val prevFloat = entry.beforeValue?.toFloatOrNull()
            if (prevFloat != null && entry.keyPath == "settings.animation_scale") {
                val enumScale = AnimationScale.entries.minByOrNull { kotlin.math.abs(it.floatValue - prevFloat) }
                    ?: AnimationScale.X10
                applyAllAnimationScalesDetailed(enumScale, mode)
            }
            val updated = _journal.value.map {
                if (it.id == entry.id) it.copy(rolledBack = true, status = JournalStatus.ROLLED_BACK) else it
            }
            _journal.value = updated
            journalStore.saveListAtomic(updated)
            val after = inspector.captureSnapshotSafe(sz).snapshot
            _snapshot.value = after
            syncActiveProfileWithRealScale(after.windowAnimationScale)
            _statusMessage.value = "Rollback aplicado: ${entry.action}"
        }
    }
}
