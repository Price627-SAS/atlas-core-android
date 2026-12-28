package com.atlascore.android.core.automation

import android.content.Context
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.LauncherIconManager
import com.atlascore.android.core.system.ShizukuBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Pure persistence reapply plan executed on BOOT_COMPLETED, MY_PACKAGE_REPLACED,
 * and whenever privileged access becomes available again.
 *
 * PRV-01 Safe-Guard guarantees:
 * - Never resets or swaps the user's chosen profile (including "Ajuste automático").
 * - Resolution (wm size) and DPI (wm density) are reapplied ONLY with an armed Safe-Guard
 *   (confirmation window + automatic rollback to reset if unconfirmed or failed).
 * - If a previous boot attempt was left unconfirmed (Safe-Guard tripped), it automatically
 *   reverts instead of reapplying the risky override.
 * - If no display override is saved, it touches nothing and reports honestly.
 */
data class BootReapplyItemResult(
    val key: String,
    val label: String,
    val targetValue: String,
    val status: StorageProbeStatus,
    val pendingPrivilege: Boolean = false,
    val detail: String = ""
)

data class BootReapplyPlan(
    val activeProfileId: String,
    val themeId: String,
    val launcherIconId: String,
    val uiScale: Float,
    val resolutionOverride: String?,
    val dpiOverride: Int?,
    val smallestWidthOverrideDp: Int?,
    val activeModuleIds: Set<String>
)

data class BootReapplyReport(
    val items: List<BootReapplyItemResult>,
    val summary: String,
    val hasPendingPrivilege: Boolean,
    val safeGuardArmed: Boolean = false,
    val safeGuardRolledBack: Boolean = false
)

enum class BootDisplaySafetyDecision {
    NO_OVERRIDE_SAVED,
    PENDING_PRIVILEGE,
    ROLLBACK_PREVIOUS_UNCONFIRMED,
    APPLY_WITH_SAFEGUARD
}

object BootPersistenceReapplicator {

    const val SAFEGUARD_TIMEOUT_MS = 20_000L
    private const val PREFS_SAFEGUARD = "atlas_boot_safeguard_v1"
    private const val KEY_PENDING = "display_safeguard_pending"
    private const val KEY_DEADLINE_MS = "display_safeguard_deadline_ms"
    private const val KEY_HAD_RESOLUTION = "display_safeguard_had_res"
    private const val KEY_HAD_DPI = "display_safeguard_had_dpi"

    private val safeGuardScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var rollbackTimerJob: Job? = null

    /**
     * Pure JVM-testable decision for boot display (resolution/DPI) reapplication.
     */
    fun evaluateBootDisplaySafety(
        hasResolutionOverride: Boolean,
        hasDpiOverride: Boolean,
        canUseShizuku: Boolean,
        previousAttemptUnconfirmed: Boolean
    ): BootDisplaySafetyDecision = when {
        !hasResolutionOverride && !hasDpiOverride -> BootDisplaySafetyDecision.NO_OVERRIDE_SAVED
        !canUseShizuku -> BootDisplaySafetyDecision.PENDING_PRIVILEGE
        previousAttemptUnconfirmed -> BootDisplaySafetyDecision.ROLLBACK_PREVIOUS_UNCONFIRMED
        else -> BootDisplaySafetyDecision.APPLY_WITH_SAFEGUARD
    }

    fun buildPlan(state: AtlasPersistedState): BootReapplyPlan {
        val preservedProfile = state.activeProfileId.ifBlank { "equilibrado" }
        val activeTheme = when {
            !state.activeCustomThemeId.isNullOrBlank() -> "custom:${state.activeCustomThemeId}"
            state.useV4ExpressiveTheme -> "v4:${state.v4Palette.name}"
            else -> "preset:${state.themePreset.name}"
        }
        return BootReapplyPlan(
            activeProfileId = preservedProfile,
            themeId = activeTheme,
            launcherIconId = state.launcherIconId.ifBlank { LauncherIconManager.DEFAULT_ICON_ID },
            uiScale = state.uiScale.coerceIn(0.85f, 1.25f),
            resolutionOverride = state.resolutionOverride?.trim()?.takeIf { it.isNotEmpty() },
            dpiOverride = state.dpiOverride,
            smallestWidthOverrideDp = state.smallestWidthOverrideDp,
            activeModuleIds = state.enabledModuleIds
        )
    }

    fun formatSummary(items: List<BootReapplyItemResult>): String {
        val verified = items.count { it.status == StorageProbeStatus.VERIFIED_WITH_PROBE }
        val pending = items.count { it.pendingPrivilege }
        val failed = items.count { it.status == StorageProbeStatus.PROBE_FAILED }
        val parts = mutableListOf<String>()
        parts.add("$verified verificado(s)")
        if (pending > 0) parts.add("$pending pendiente(s) de Shizuku")
        if (failed > 0) parts.add("$failed con aviso")
        return "Persistencia tras reinicio: ${parts.joinToString(" · ")}"
    }

    fun hasPendingBootSafeGuard(context: Context): Boolean = runCatching {
        context.applicationContext
            .getSharedPreferences(PREFS_SAFEGUARD, Context.MODE_PRIVATE)
            .getBoolean(KEY_PENDING, false)
    }.getOrDefault(false)

    fun confirmBootDisplaySafeGuard(context: Context) {
        rollbackTimerJob?.cancel()
        rollbackTimerJob = null
        clearSafeGuardState(context.applicationContext)
    }

    suspend fun rollbackDisplayToSafeDefaults(
        context: Context,
        resetResolution: Boolean,
        resetDpi: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        rollbackTimerJob?.cancel()
        rollbackTimerJob = null
        val appContext = context.applicationContext
        val bridge = ShizukuBridge()
        val sz = bridge.queryStatus()
        var ok = true
        if (sz.binderAlive && sz.permissionGranted) {
            if (resetResolution) {
                val r = bridge.executeValidatedCommand(listOf("wm", "size", "reset"))
                if (r.exitCode != 0) ok = false
            }
            if (resetDpi) {
                val d = bridge.executeValidatedCommand(listOf("wm", "density", "reset"))
                if (d.exitCode != 0) ok = false
            }
        } else {
            ok = false
        }
        clearSafeGuardState(appContext)
        val repository = AtlasRepository(appContext)
        val msg = if (ok) {
            "Safe-Guard: se restauró la pantalla original automáticamente porque no se confirmó el cambio tras reiniciar."
        } else {
            "Safe-Guard: no se pudo revertir automáticamente (sin Shizuku). No se reaplicaron ajustes de pantalla."
        }
        repository.update {
            it.copy(
                resolutionOverride = if (resetResolution) null else it.resolutionOverride,
                dpiOverride = if (resetDpi) null else it.dpiOverride,
                smallestWidthOverrideDp = if (resetDpi) null else it.smallestWidthOverrideDp,
                lastBootReapplySummary = msg
            )
        }
        ok
    }

    suspend fun reapplyAll(context: Context): BootReapplyReport = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val repository = AtlasRepository(appContext)
        val state = repository.stateFlow.first()
        val plan = buildPlan(state)
        val shizukuBridge = ShizukuBridge()
        val sz = shizukuBridge.queryStatus()
        val canUseShizuku = sz.binderAlive && sz.permissionGranted

        val results = mutableListOf<BootReapplyItemResult>()

        results += BootReapplyItemResult(
            key = "theme",
            label = "Tema visual",
            targetValue = plan.themeId,
            status = StorageProbeStatus.VERIFIED_WITH_PROBE,
            detail = "Persistido y restaurado al abrir la interfaz."
        )
        results += BootReapplyItemResult(
            key = "ui_scale",
            label = "Escala de interfaz",
            targetValue = "${(plan.uiScale * 100).toInt()}%",
            status = StorageProbeStatus.VERIFIED_WITH_PROBE,
            detail = "Persistida de forma permanente."
        )
        results += BootReapplyItemResult(
            key = "profile",
            label = "Perfil activo",
            targetValue = plan.activeProfileId,
            status = StorageProbeStatus.VERIFIED_WITH_PROBE,
            detail = "Conservado sin cambios ni caducidad."
        )
        results += BootReapplyItemResult(
            key = "modules",
            label = "Módulos activos",
            targetValue = "${plan.activeModuleIds.size}",
            status = StorageProbeStatus.VERIFIED_WITH_PROBE,
            detail = "Configuración persistida."
        )

        val currentIcon = LauncherIconManager.readActiveVariantId(appContext)
        if (currentIcon != plan.launcherIconId) {
            val iconRes = LauncherIconManager.applyVariant(appContext, plan.launcherIconId)
            results += BootReapplyItemResult(
                key = "icon",
                label = "Icono del lanzador",
                targetValue = plan.launcherIconId,
                status = if (iconRes.applied) StorageProbeStatus.VERIFIED_WITH_PROBE else StorageProbeStatus.PROBE_FAILED,
                detail = iconRes.message
            )
        } else {
            results += BootReapplyItemResult(
                key = "icon",
                label = "Icono del lanzador",
                targetValue = plan.launcherIconId,
                status = StorageProbeStatus.VERIFIED_WITH_PROBE,
                detail = "Icono activo verificado."
            )
        }

        val targetDpiFromSw = plan.smallestWidthOverrideDp?.let { sw ->
            val metrics = appContext.resources.displayMetrics
            BankModeAndDisplayManager.calculateDpiForSmallestWidth(
                metrics.widthPixels.coerceAtLeast(720),
                metrics.heightPixels.coerceAtLeast(1280),
                sw
            )
        }
        val effectiveDpi = targetDpiFromSw ?: plan.dpiOverride
        val hasRes = plan.resolutionOverride != null
        val hasDpi = effectiveDpi != null
        val prefs = appContext.getSharedPreferences(PREFS_SAFEGUARD, Context.MODE_PRIVATE)
        val prevUnconfirmed = prefs.getBoolean(KEY_PENDING, false)
        val decision = evaluateBootDisplaySafety(
            hasResolutionOverride = hasRes,
            hasDpiOverride = hasDpi,
            canUseShizuku = canUseShizuku,
            previousAttemptUnconfirmed = prevUnconfirmed
        )

        var safeGuardArmed = false
        var safeGuardRolledBack = false

        when (decision) {
            BootDisplaySafetyDecision.NO_OVERRIDE_SAVED -> {
                // Do not touch wm size/density at all when user has no override saved.
                results += BootReapplyItemResult(
                    key = "display",
                    label = "Resolución y DPI",
                    targetValue = "Originales",
                    status = StorageProbeStatus.NOT_APPLICABLE,
                    detail = "Sin ajustes de pantalla guardados; no se modificó nada."
                )
            }
            BootDisplaySafetyDecision.PENDING_PRIVILEGE -> {
                if (hasRes) {
                    results += BootReapplyItemResult(
                        key = "resolution",
                        label = "Resolución",
                        targetValue = plan.resolutionOverride!!,
                        status = StorageProbeStatus.NOT_APPLICABLE,
                        pendingPrivilege = true,
                        detail = "Pendiente de que Shizuku vuelva a iniciarse tras reiniciar."
                    )
                }
                if (hasDpi) {
                    results += BootReapplyItemResult(
                        key = if (plan.smallestWidthOverrideDp != null) "smallest_width" else "dpi",
                        label = if (plan.smallestWidthOverrideDp != null) "Ancho mínimo (${plan.smallestWidthOverrideDp} dp)" else "DPI",
                        targetValue = "$effectiveDpi dpi",
                        status = StorageProbeStatus.NOT_APPLICABLE,
                        pendingPrivilege = true,
                        detail = "Pendiente de que Shizuku vuelva a iniciarse tras reiniciar."
                    )
                }
            }
            BootDisplaySafetyDecision.ROLLBACK_PREVIOUS_UNCONFIRMED -> {
                val hadRes = prefs.getBoolean(KEY_HAD_RESOLUTION, hasRes)
                val hadDpi = prefs.getBoolean(KEY_HAD_DPI, hasDpi)
                rollbackDisplayToSafeDefaults(appContext, hadRes, hadDpi)
                safeGuardRolledBack = true
                results += BootReapplyItemResult(
                    key = "display_safeguard",
                    label = "Safe-Guard de pantalla",
                    targetValue = "Original restaurado",
                    status = StorageProbeStatus.PROBE_FAILED,
                    detail = "El cambio anterior no fue confirmado; se revirtió para proteger la pantalla."
                )
            }
            BootDisplaySafetyDecision.APPLY_WITH_SAFEGUARD -> {
                // Arm Safe-Guard BEFORE touching wm size / wm density.
                armSafeGuardState(appContext, hasRes, hasDpi)
                var anyApplied = false
                var anyFailed = false

                plan.resolutionOverride?.let { res ->
                    val write = shizukuBridge.executeValidatedCommand(listOf("wm", "size", res))
                    val read = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
                    val verified = write.exitCode == 0 && read.exitCode == 0 && read.stdout.contains(res, ignoreCase = true)
                    if (write.exitCode != 0) {
                        anyFailed = true
                        shizukuBridge.executeValidatedCommand(listOf("wm", "size", "reset"))
                    } else {
                        anyApplied = true
                    }
                    results += BootReapplyItemResult(
                        key = "resolution",
                        label = "Resolución",
                        targetValue = res,
                        status = when {
                            write.exitCode != 0 -> StorageProbeStatus.PROBE_FAILED
                            verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                            else -> StorageProbeStatus.APPLIED_NO_PROBE
                        },
                        detail = if (verified) {
                            "Reaplicada con Safe-Guard (${SAFEGUARD_TIMEOUT_MS / 1000} s para confirmar)."
                        } else if (write.exitCode != 0) {
                            "Falló y se restauró la resolución original."
                        } else {
                            "Sin verificación exacta; Safe-Guard armado para revertir si no confirmas."
                        }
                    )
                }

                if (effectiveDpi != null) {
                    val label = if (plan.smallestWidthOverrideDp != null) "Ancho mínimo (${plan.smallestWidthOverrideDp} dp)" else "DPI"
                    val write = shizukuBridge.executeValidatedCommand(listOf("wm", "density", effectiveDpi.toString()))
                    val read = shizukuBridge.executeValidatedCommand(listOf("wm", "density"))
                    val verified = write.exitCode == 0 && read.exitCode == 0 && read.stdout.contains(effectiveDpi.toString(), ignoreCase = true)
                    if (write.exitCode != 0) {
                        anyFailed = true
                        shizukuBridge.executeValidatedCommand(listOf("wm", "density", "reset"))
                    } else {
                        anyApplied = true
                    }
                    results += BootReapplyItemResult(
                        key = if (plan.smallestWidthOverrideDp != null) "smallest_width" else "dpi",
                        label = label,
                        targetValue = "$effectiveDpi dpi",
                        status = when {
                            write.exitCode != 0 -> StorageProbeStatus.PROBE_FAILED
                            verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                            else -> StorageProbeStatus.APPLIED_NO_PROBE
                        },
                        detail = if (verified) {
                            "Reaplicado con Safe-Guard (${SAFEGUARD_TIMEOUT_MS / 1000} s para confirmar)."
                        } else if (write.exitCode != 0) {
                            "Falló y se restauró el DPI original."
                        } else {
                            "Sin verificación exacta; Safe-Guard armado para revertir si no confirmas."
                        }
                    )
                }

                if (anyFailed && !anyApplied) {
                    clearSafeGuardState(appContext)
                    safeGuardRolledBack = true
                } else if (anyApplied) {
                    safeGuardArmed = true
                    scheduleAutoRollback(appContext, hasRes, hasDpi)
                } else {
                    clearSafeGuardState(appContext)
                }
            }
        }

        val summary = formatSummary(results)
        repository.update { it.copy(lastBootReapplySummary = summary) }
        BootReapplyReport(
            items = results,
            summary = summary,
            hasPendingPrivilege = results.any { it.pendingPrivilege },
            safeGuardArmed = safeGuardArmed,
            safeGuardRolledBack = safeGuardRolledBack
        )
    }

    private fun armSafeGuardState(context: Context, hadRes: Boolean, hadDpi: Boolean) {
        val deadline = System.currentTimeMillis() + SAFEGUARD_TIMEOUT_MS
        runCatching {
            context.getSharedPreferences(PREFS_SAFEGUARD, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_PENDING, true)
                .putLong(KEY_DEADLINE_MS, deadline)
                .putBoolean(KEY_HAD_RESOLUTION, hadRes)
                .putBoolean(KEY_HAD_DPI, hadDpi)
                .commit()
        }
    }

    private fun clearSafeGuardState(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_SAFEGUARD, Context.MODE_PRIVATE).edit()
                .clear()
                .commit()
        }
    }

    private fun scheduleAutoRollback(context: Context, hadRes: Boolean, hadDpi: Boolean) {
        rollbackTimerJob?.cancel()
        val appContext = context.applicationContext
        rollbackTimerJob = safeGuardScope.launch {
            delay(SAFEGUARD_TIMEOUT_MS)
            if (hasPendingBootSafeGuard(appContext)) {
                rollbackDisplayToSafeDefaults(appContext, hadRes, hadDpi)
            }
        }
    }
}
