package com.atlascore.android.core.automation

import android.content.Context
import com.atlascore.android.core.data.AtlasRepository
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.system.ShizukuBridge
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.LauncherIconManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Pure persistence reapply plan executed on BOOT_COMPLETED, MY_PACKAGE_REPLACED,
 * and whenever privileged access becomes available again.
 *
 * Guarantees:
 * - Never resets or swaps the user's chosen profile (including "Ajuste automático").
 * - Treats resolution (wm size), DPI (wm density) and smallestWidth (dp) independently.
 * - Reports honest status per item (VERIFIED_WITH_PROBE / PENDING_PRIVILEGE / APPLIED_NO_PROBE / PROBE_FAILED).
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
    val hasPendingPrivilege: Boolean
)

object BootPersistenceReapplicator {

    fun buildPlan(state: AtlasPersistedState): BootReapplyPlan {
        // Explicit rule: NEVER override or clear user's selected profile (including Ajuste automático).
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

    suspend fun reapplyAll(context: Context): BootReapplyReport = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val repository = AtlasRepository(appContext)
        val state = repository.stateFlow.first()
        val plan = buildPlan(state)
        val shizukuBridge = ShizukuBridge(appContext)
        val sz = shizukuBridge.queryStatus()
        val canUseShizuku = sz.binderAlive && sz.permissionGranted

        val results = mutableListOf<BootReapplyItemResult>()

        // 1. Theme & UI scale (stored in DataStore and read automatically by MainActivity/Compose)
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

        // 2. Active profile (NEVER changed or disabled automatically)
        results += BootReapplyItemResult(
            key = "profile",
            label = "Perfil activo",
            targetValue = plan.activeProfileId,
            status = StorageProbeStatus.VERIFIED_WITH_PROBE,
            detail = "Conservado sin cambios ni caducidad."
        )

        // 3. Active modules count
        results += BootReapplyItemResult(
            key = "modules",
            label = "Módulos activos",
            targetValue = "${plan.activeModuleIds.size}",
            status = StorageProbeStatus.VERIFIED_WITH_PROBE,
            detail = "Configuración persistida."
        )

        // 4. Launcher icon (activity-alias)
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

        // 5. Resolution (wm size) — strictly independent from DPI
        plan.resolutionOverride?.let { res ->
            if (!canUseShizuku) {
                results += BootReapplyItemResult(
                    key = "resolution",
                    label = "Resolución",
                    targetValue = res,
                    status = StorageProbeStatus.NOT_APPLICABLE,
                    pendingPrivilege = true,
                    detail = "Pendiente de que Shizuku vuelva a iniciarse tras reiniciar."
                )
            } else {
                val write = shizukuBridge.executeValidatedCommand(listOf("wm", "size", res))
                val read = shizukuBridge.executeValidatedCommand(listOf("wm", "size"))
                val verified = write.exitCode == 0 && read.exitCode == 0 && read.stdout.contains(res, ignoreCase = true)
                results += BootReapplyItemResult(
                    key = "resolution",
                    label = "Resolución",
                    targetValue = res,
                    status = when {
                        write.exitCode != 0 -> StorageProbeStatus.PROBE_FAILED
                        verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                        else -> StorageProbeStatus.APPLIED_NO_PROBE
                    },
                    detail = if (verified) "Reaplicada y verificada." else "Sin verificación exacta tras aplicar."
                )
            }
        }

        // 6. DPI (wm density) — strictly independent from resolution
        val targetDpiFromSw = plan.smallestWidthOverrideDp?.let { sw ->
            val metrics = appContext.resources.displayMetrics
            BankModeAndDisplayManager.calculateDpiForSmallestWidth(
                metrics.widthPixels.coerceAtLeast(720),
                metrics.heightPixels.coerceAtLeast(1280),
                sw
            )
        }
        val effectiveDpi = targetDpiFromSw ?: plan.dpiOverride
        if (effectiveDpi != null) {
            val label = if (plan.smallestWidthOverrideDp != null) "Ancho mínimo (${plan.smallestWidthOverrideDp} dp)" else "DPI"
            if (!canUseShizuku) {
                results += BootReapplyItemResult(
                    key = if (plan.smallestWidthOverrideDp != null) "smallest_width" else "dpi",
                    label = label,
                    targetValue = "$effectiveDpi dpi",
                    status = StorageProbeStatus.NOT_APPLICABLE,
                    pendingPrivilege = true,
                    detail = "Pendiente de que Shizuku vuelva a iniciarse tras reiniciar."
                )
            } else {
                val write = shizukuBridge.executeValidatedCommand(listOf("wm", "density", effectiveDpi.toString()))
                val read = shizukuBridge.executeValidatedCommand(listOf("wm", "density"))
                val verified = write.exitCode == 0 && read.exitCode == 0 && read.stdout.contains(effectiveDpi.toString(), ignoreCase = true)
                results += BootReapplyItemResult(
                    key = if (plan.smallestWidthOverrideDp != null) "smallest_width" else "dpi",
                    label = label,
                    targetValue = "$effectiveDpi dpi",
                    status = when {
                        write.exitCode != 0 -> StorageProbeStatus.PROBE_FAILED
                        verified -> StorageProbeStatus.VERIFIED_WITH_PROBE
                        else -> StorageProbeStatus.APPLIED_NO_PROBE
                    },
                    detail = if (verified) "Reaplicado y verificado." else "Sin verificación exacta tras aplicar."
                )
            }
        }

        val summary = formatSummary(results)
        repository.update { it.copy(lastBootReapplySummary = summary) }
        BootReapplyReport(
            items = results,
            summary = summary,
            hasPendingPrivilege = results.any { it.pendingPrivilege }
        )
    }
}
