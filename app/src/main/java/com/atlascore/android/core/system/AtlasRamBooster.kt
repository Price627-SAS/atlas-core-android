package com.atlascore.android.core.system

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.time.Instant
import kotlin.math.abs

enum class BoostBridgeUsed(val label: String) {
    SHIZUKU_UID2000("Shizuku (UID 2000)"),
    ACTIVITY_MANAGER_ONLY("API estándar Android (sin Shizuku)"),
    NONE("Sin permiso de ejecución")
}

data class BoostAppEntry(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val closed: Boolean,
    val reason: String
)

data class BoostTargetDecision(
    val shouldAttemptStop: Boolean,
    val skipReason: String?
)

data class RamBoostReport(
    val level: RamCleanLevel,
    val beforeAvailBytes: Long,
    val afterAvailBytes: Long,
    val totalBytes: Long,
    val reclaimedBytes: Long,
    val closedApps: List<BoostAppEntry>,
    val nonClosableApps: List<BoostAppEntry>,
    val cacheTrimResult: String,
    val bridgeUsed: BoostBridgeUsed,
    val timestampIso: String,
    val blockedByGuardReason: String? = null,
    val doubleConfirmed: Boolean = false
) {
    val summaryLine: String
        get() = when {
            blockedByGuardReason != null -> blockedByGuardReason
            else -> {
                val deltaText = AtlasRamBooster.formatRamDelta(reclaimedBytes)
                val beforeMb = beforeAvailBytes / (1024L * 1024L)
                val afterMb = afterAvailBytes / (1024L * 1024L)
                "Nivel ${level.label} (${bridgeUsed.label}) · RAM libre: $beforeMb MB → $afterMb MB ($deltaText) · " +
                    "${closedApps.size} cerrada(s), ${nonClosableApps.size} no cerrable(s)."
            }
        }
}

/**
 * Aggressive RAM & cache refresh engine (Suave / Fuerte / Máxima).
 * - Measures real RAM via ActivityManager.MemoryInfo before and after (never fabricates freed MB).
 * - Never injects code or overlays into games.
 * - Enforces explicit double confirmation for MAXIMA.
 * - Reports every closed and non-closable app honestly with its exact reason.
 */
object AtlasRamBooster {

    private val packageNameRegex = Regex("""^[a-zA-Z0-9._]+$""")
    private val coreKernelPackages = setOf("android")

    fun computeRamDeltaBytes(beforeAvailBytes: Long, afterAvailBytes: Long): Long =
        afterAvailBytes - beforeAvailBytes

    fun formatRamDelta(deltaBytes: Long): String = when {
        deltaBytes > 0L -> "+${AtlasStorageCleaner.formatBytes(deltaBytes)} libres"
        deltaBytes == 0L -> "0 B (sin cambio medible)"
        else -> "-${AtlasStorageCleaner.formatBytes(abs(deltaBytes))} (el sistema recargó servicios)"
    }

    fun isSafePackageName(pkg: String): Boolean =
        pkg.length in 3..150 && "." in pkg && packageNameRegex.matches(pkg)

    fun hasKillBackgroundPermission(context: Context): Boolean =
        context.checkSelfPermission(android.Manifest.permission.KILL_BACKGROUND_PROCESSES) == PackageManager.PERMISSION_GRANTED

    fun tryKillBackgroundProcess(context: Context, am: ActivityManager?, pkg: String): Boolean {
        if (am == null) return false
        if (!hasKillBackgroundPermission(context)) return false
        return try {
            am.killBackgroundProcesses(pkg)
            true
        } catch (e: SecurityException) {
            false
        } catch (e: Throwable) {
            false
        }
    }

    /**
     * Pure JVM-testable confirmation gate: NO Boost level closes any process without
     * explicit user confirmation (and MAXIMA additionally requires double confirmation).
     */
    fun evaluateBoostConfirmationGate(
        level: RamCleanLevel,
        userConfirmed: Boolean,
        doubleConfirmed: Boolean
    ): String? = when {
        level == RamCleanLevel.MAXIMA && (!userConfirmed || !doubleConfirmed) ->
            "El nivel Máxima intenta cerrar todas las apps de usuario y sistema cerrables: requiere doble confirmación explícita."
        !userConfirmed ->
            "Confirmación explícita requerida: no se cerró ningún proceso."
        else -> null
    }

    /**
     * Pure target classification testable on JVM without Android framework.
     */
    fun classifyBoostTarget(
        packageName: String,
        isSystem: Boolean,
        isPersistent: Boolean,
        isGame: Boolean,
        selfPackageName: String,
        level: RamCleanLevel,
        includeGamesInMaxima: Boolean = false
    ): BoostTargetDecision {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || pkg == selfPackageName || pkg == "com.atlascore.android" || pkg == "com.atlascore.android.debug") {
            return BoostTargetDecision(false, "Es la propia aplicación Atlas Core")
        }
        if (pkg in coreKernelPackages) {
            return BoostTargetDecision(false, "Núcleo del sistema operativo (no cerrable)")
        }
        if (!isSafePackageName(pkg)) {
            return BoostTargetDecision(false, "Nombre de paquete inválido")
        }
        if (isGame && !(level == RamCleanLevel.MAXIMA && includeGamesInMaxima)) {
            return BoostTargetDecision(false, "Juego excluido (nunca se inyecta ni se cierra por defecto)")
        }
        if (isPersistent && level != RamCleanLevel.MAXIMA) {
            return BoostTargetDecision(false, "Proceso persistente del sistema")
        }
        if (isSystem && level != RamCleanLevel.MAXIMA) {
            return BoostTargetDecision(
                false,
                "App del sistema (solo se intenta en nivel Máxima)"
            )
        }
        if (level == RamCleanLevel.SUAVE && pkg in AtlasRamCleanerGuard.PROTECTED_PACKAGES) {
            return BoostTargetDecision(false, "App esencial omitida en nivel Suave")
        }
        return BoostTargetDecision(true, null)
    }

    fun readMemoryInfo(context: Context): Triple<Long, Long, Long> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return Triple(0L, 0L, 0L)
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        return Triple(info.availMem.coerceAtLeast(0L), info.totalMem.coerceAtLeast(0L), info.threshold)
    }

    private fun isAppGame(appInfo: ApplicationInfo): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && appInfo.category == ApplicationInfo.CATEGORY_GAME) {
            return true
        }
        @Suppress("DEPRECATION")
        return (appInfo.flags and ApplicationInfo.FLAG_IS_GAME) != 0
    }

    suspend fun executeRealBoost(
        context: Context,
        level: RamCleanLevel,
        doubleConfirmed: Boolean,
        tempCelsius: Float,
        batteryPct: Int,
        charging: Boolean,
        shizukuAvailable: Boolean,
        includeGamesInMaxima: Boolean = false,
        userConfirmed: Boolean = doubleConfirmed,
        execShizuku: suspend (List<String>) -> Boolean
    ): RamBoostReport {
        val (beforeAvail, totalMem, _) = readMemoryInfo(context)
        val nowIso = Instant.now().toString()

        val confirmationBlock = evaluateBoostConfirmationGate(level, userConfirmed, doubleConfirmed)
        if (confirmationBlock != null) {
            return RamBoostReport(
                level = level,
                beforeAvailBytes = beforeAvail,
                afterAvailBytes = beforeAvail,
                totalBytes = totalMem,
                reclaimedBytes = 0L,
                closedApps = emptyList(),
                nonClosableApps = emptyList(),
                cacheTrimResult = "No ejecutado",
                bridgeUsed = if (shizukuAvailable) BoostBridgeUsed.SHIZUKU_UID2000 else BoostBridgeUsed.ACTIVITY_MANAGER_ONLY,
                timestampIso = nowIso,
                blockedByGuardReason = confirmationBlock,
                doubleConfirmed = doubleConfirmed
            )
        }

        // In SUAVE/FUERTE respect thermal/battery guards. In MAXIMA the user explicitly decides after double confirmation.
        if (level != RamCleanLevel.MAXIMA) {
            val guard = AtlasRamCleanerGuard.evaluatePlan(
                level = level,
                tempCelsius = tempCelsius,
                batteryPct = batteryPct,
                charging = charging,
                doubleConfirmed = true
            )
            if (!guard.allowed) {
                return RamBoostReport(
                    level = level,
                    beforeAvailBytes = beforeAvail,
                    afterAvailBytes = beforeAvail,
                    totalBytes = totalMem,
                    reclaimedBytes = 0L,
                    closedApps = emptyList(),
                    nonClosableApps = emptyList(),
                    cacheTrimResult = "Omitido por guarda de seguridad",
                    bridgeUsed = if (shizukuAvailable) BoostBridgeUsed.SHIZUKU_UID2000 else BoostBridgeUsed.ACTIVITY_MANAGER_ONLY,
                    timestampIso = nowIso,
                    blockedByGuardReason = guard.blockedReason,
                    doubleConfirmed = doubleConfirmed
                )
            }
        }

        val pm = context.packageManager
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val selfPkg = context.packageName
        val bridge = if (shizukuAvailable) BoostBridgeUsed.SHIZUKU_UID2000 else BoostBridgeUsed.ACTIVITY_MANAGER_ONLY

        val installed = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        val closed = mutableListOf<BoostAppEntry>()
        val nonClosable = mutableListOf<BoostAppEntry>()

        // Limit iteration cleanly so UI never hangs even with 400+ system packages.
        val orderedApps = installed
            .sortedWith(compareBy<ApplicationInfo> { (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0 }.thenBy { it.packageName })
            .take(350)

        for (app in orderedApps) {
            currentCoroutineContext().ensureActive()
            val pkg = app.packageName
            val label = runCatching { pm.getApplicationLabel(app).toString() }.getOrDefault(pkg)
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isPersistent = (app.flags and ApplicationInfo.FLAG_PERSISTENT) != 0
            val isGame = isAppGame(app)

            val decision = classifyBoostTarget(
                packageName = pkg,
                isSystem = isSystem,
                isPersistent = isPersistent,
                isGame = isGame,
                selfPackageName = selfPkg,
                level = level,
                includeGamesInMaxima = includeGamesInMaxima
            )

            if (!decision.shouldAttemptStop) {
                nonClosable += BoostAppEntry(pkg, label, isSystem, closed = false, reason = decision.skipReason ?: "Omitida")
                continue
            }

            if (shizukuAvailable && (level == RamCleanLevel.FUERTE || level == RamCleanLevel.MAXIMA)) {
                val forceStopped = runCatching { execShizuku(listOf("am", "force-stop", pkg)) }.getOrDefault(false)
                if (forceStopped) {
                    val note = if (isPersistent) {
                        "Señal de cierre enviada (proceso persistente: Android puede reiniciarlo solo)"
                    } else if (isSystem) {
                        "Cerrada vía Shizuku (app de sistema)"
                    } else {
                        "Cerrada vía Shizuku (force-stop)"
                    }
                    closed += BoostAppEntry(pkg, label, isSystem, closed = true, reason = note)
                } else {
                    nonClosable += BoostAppEntry(
                        pkg,
                        label,
                        isSystem,
                        closed = false,
                        reason = "force-stop rechazado o sin permiso en Shizuku (no se aplicó otro método silencioso)"
                    )
                }
            } else {
                val hasPerm = hasKillBackgroundPermission(context)
                val bgOk = tryKillBackgroundProcess(context, am, pkg)
                if (bgOk && !isSystem) {
                    closed += BoostAppEntry(
                        pkg,
                        label,
                        isSystem,
                        closed = true,
                        reason = "Cierre en segundo plano solicitado (API estándar Android; el kernel decide)"
                    )
                } else {
                    nonClosable += BoostAppEntry(
                        pkg,
                        label,
                        isSystem,
                        closed = false,
                        reason = if (isSystem) {
                            "Sin Shizuku: Android impide cerrar apps de sistema"
                        } else if (!hasPerm) {
                            "Sin permiso KILL_BACKGROUND_PROCESSES en el sistema"
                        } else {
                            "Android/OEM no permitió cerrar esta app (SecurityException o restricción del sistema)"
                        }
                    )
                }
            }
        }

        // System-wide refresh (caches + kill-all + own temp cache trim + GC hint)
        val cacheTrimResult = when {
            shizukuAvailable && level == RamCleanLevel.MAXIMA -> {
                val killAllOk = runCatching { execShizuku(listOf("am", "kill-all")) }.getOrDefault(false)
                val trimOk = runCatching { execShizuku(listOf("pm", "trim-caches", "512M", "internal")) }.getOrDefault(false)
                "am kill-all: ${if (killAllOk) "OK" else "rechazado"} · trim-caches 512M: ${if (trimOk) "OK" else "rechazado"}"
            }
            shizukuAvailable && level == RamCleanLevel.FUERTE -> {
                val killAllOk = runCatching { execShizuku(listOf("am", "kill-all")) }.getOrDefault(false)
                val trimOk = runCatching { execShizuku(listOf("pm", "trim-caches", "256M", "internal")) }.getOrDefault(false)
                "am kill-all: ${if (killAllOk) "OK" else "rechazado"} · trim-caches 256M: ${if (trimOk) "OK" else "rechazado"}"
            }
            shizukuAvailable -> {
                val trimOk = runCatching { execShizuku(listOf("pm", "trim-caches", "128M", "internal")) }.getOrDefault(false)
                "trim-caches 128M: ${if (trimOk) "OK" else "rechazado"}"
            }
            else -> "Sin Shizuku: solo cierre de segundo plano y recolección de memoria propia (cachés ajenas intactas)."
        }

        runCatching { System.gc() }
        delay(600L)
        val (afterAvail, _, _) = readMemoryInfo(context)
        val reclaimed = computeRamDeltaBytes(beforeAvail, afterAvail)

        return RamBoostReport(
            level = level,
            beforeAvailBytes = beforeAvail,
            afterAvailBytes = afterAvail,
            totalBytes = totalMem,
            reclaimedBytes = reclaimed,
            closedApps = closed,
            nonClosableApps = nonClosable,
            cacheTrimResult = cacheTrimResult,
            bridgeUsed = bridge,
            timestampIso = nowIso,
            doubleConfirmed = doubleConfirmed
        )
    }
}
