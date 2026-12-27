package com.atlascore.android.core.system

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

data class LauncherIconVariant(
    val id: String,
    val label: String,
    val subtitle: String,
    val aliasClassName: String,
    val bgHex: String,
    val fgHex: String,
    val accentHex: String,
    val isDefault: Boolean = false
)

data class LauncherIconApplyResult(
    val applied: Boolean,
    val activeVariantId: String,
    val message: String
)

/**
 * Manages real Android launcher icon variants using <activity-alias> components.
 * Invariant: exactly one launcher alias is enabled at any time, and reverting to
 * "default" is always available with one tap.
 */
object LauncherIconManager {

    const val DEFAULT_ICON_ID = "default"

    val variants: List<LauncherIconVariant> = listOf(
        LauncherIconVariant(
            id = "default",
            label = "Esmeralda Atlas",
            subtitle = "Original · Equilibrado y legible en cualquier fondo",
            aliasClassName = "com.atlascore.android.MainActivityDefault",
            bgHex = "#0E6B59",
            fgHex = "#FFFFFF",
            accentHex = "#34D399",
            isDefault = true
        ),
        LauncherIconVariant(
            id = "obsidian",
            label = "Obsidiana AMOLED",
            subtitle = "Negro profundo con cian nítido",
            aliasClassName = "com.atlascore.android.MainActivityObsidian",
            bgHex = "#050709",
            fgHex = "#2DD4BF",
            accentHex = "#5EEAD4"
        ),
        LauncherIconVariant(
            id = "cyber",
            label = "Apex Cyber",
            subtitle = "Azul grafito con emblema eléctrico",
            aliasClassName = "com.atlascore.android.MainActivityCyber",
            bgHex = "#090D16",
            fgHex = "#00E5FF",
            accentHex = "#34D399"
        ),
        LauncherIconVariant(
            id = "mono",
            label = "Monocromático",
            subtitle = "Minimalista en blanco y grafito",
            aliasClassName = "com.atlascore.android.MainActivityMono",
            bgHex = "#14181B",
            fgHex = "#ECEFF1",
            accentHex = "#90A4AE"
        ),
        LauncherIconVariant(
            id = "solar",
            label = "Solar Flare",
            subtitle = "Oscuro cálido con emblema ámbar",
            aliasClassName = "com.atlascore.android.MainActivitySolar",
            bgHex = "#1C1006",
            fgHex = "#FF6D00",
            accentHex = "#FFC400"
        ),
        LauncherIconVariant(
            id = "classic",
            label = "Clásico Claro",
            subtitle = "Fondo marfil plano y emblema verde oscuro",
            aliasClassName = "com.atlascore.android.MainActivityClassic",
            bgHex = "#F4F6F3",
            fgHex = "#0E6B59",
            accentHex = "#115E59"
        )
    )

    fun resolveVariant(id: String?): LauncherIconVariant =
        variants.firstOrNull { it.id == id } ?: variants.first()

    /**
     * Reads which <activity-alias> is currently enabled according to PackageManager.
     * Never fabricates success: returns DEFAULT_ICON_ID if PackageManager throws.
     */
    fun readActiveVariantId(context: Context): String {
        val pm = context.packageManager
        val pkg = context.packageName
        for (variant in variants) {
            val cn = ComponentName(pkg, variant.aliasClassName)
            val state = runCatching { pm.getComponentEnabledSetting(cn) }.getOrNull() ?: continue
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                return variant.id
            }
        }
        return DEFAULT_ICON_ID
    }

    /**
     * Switches the launcher icon via PackageManager.setComponentEnabledSetting.
     * Enables the target alias first, then disables all other aliases to prevent
     * missing launcher icons on strict OEM launchers.
     */
    fun applyVariant(context: Context, variantId: String): LauncherIconApplyResult {
        val target = resolveVariant(variantId)
        val pm = context.packageManager
        val pkg = context.packageName
        return runCatching {
            val targetComponent = ComponentName(pkg, target.aliasClassName)
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            for (other in variants) {
                if (other.id == target.id) continue
                val otherComponent = ComponentName(pkg, other.aliasClassName)
                pm.setComponentEnabledSetting(
                    otherComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            LauncherIconApplyResult(
                applied = true,
                activeVariantId = target.id,
                message = "Icono «${target.label}» aplicado. El lanzador puede tardar unos segundos en actualizarlo."
            )
        }.getOrElse { err ->
            LauncherIconApplyResult(
                applied = false,
                activeVariantId = readActiveVariantId(context),
                message = "No se pudo cambiar el icono en este lanzador: ${err.message ?: "error del sistema"}."
            )
        }
    }

    fun revertToDefault(context: Context): LauncherIconApplyResult =
        applyVariant(context, DEFAULT_ICON_ID)
}
