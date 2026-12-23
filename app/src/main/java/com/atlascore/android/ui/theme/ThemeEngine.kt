package com.atlascore.android.ui.theme

import androidx.compose.ui.graphics.Color
import com.atlascore.android.core.model.V4ThemePalette

/**
 * Pure Kotlin Material 3 Expressive theme resolver for Atlas Core v4.0.0.
 * Computes exact color tokens for the 4 curated palettes, Light/Dark,
 * OLED pure black (#000000), and optional state-adaptive accent shifts
 * (Saving = Green, Balanced = Cyan, Apex / Temp > 41 C = Coral/Amber).
 */
object ThemeEngine {

    const val OLED_BLACK_ARGB: Long = 0xFF000000L

    data class PaletteSpec(
        val palette: V4ThemePalette,
        val useDark: Boolean,
        val oledBlack: Boolean,
        val bgHex: String,
        val surfaceHex: String,
        val surface2Hex: String,
        val borderHex: String,
        val inkHex: String,
        val inkMutedHex: String,
        val accentHex: String,
        val secondaryHex: String,
        val accentInkHex: String,
        val adaptiveReason: String? = null
    )

    fun resolveAdaptiveAccentHex(
        baseAccentHex: String,
        activeProfileId: String,
        tempCelsius: Float,
        adaptiveEnabled: Boolean
    ): Pair<String, String?> {
        if (!adaptiveEnabled) return baseAccentHex to null
        return when {
            tempCelsius > 41f -> "#FF6E40" to "Alerta térmica (>41 °C)"
            activeProfileId in setOf("ahorro", "viaje", "noche") -> "#00E676" to "Modo Ahorro"
            activeProfileId in setOf("jugar", "rendimiento") -> "#FFB300" to "Modo Apex"
            activeProfileId in setOf("equilibrado", "diario") -> "#00E5FF" to "Modo Equilibrado"
            else -> baseAccentHex to null
        }
    }

    fun resolveSpec(
        palette: V4ThemePalette,
        useDark: Boolean,
        oledBlack: Boolean = false,
        adaptiveEnabled: Boolean = false,
        activeProfileId: String = "equilibrado",
        tempCelsius: Float = 32f
    ): PaletteSpec {
        val (accent, reason) = resolveAdaptiveAccentHex(
            baseAccentHex = palette.primaryHex,
            activeProfileId = activeProfileId,
            tempCelsius = tempCelsius,
            adaptiveEnabled = adaptiveEnabled
        )

        if (!useDark) {
            return PaletteSpec(
                palette = palette,
                useDark = false,
                oledBlack = false,
                bgHex = palette.lightBgHex,
                surfaceHex = "#FFFFFF",
                surface2Hex = "#E9EFF2",
                borderHex = "#1F142028",
                inkHex = "#111920",
                inkMutedHex = "#4E606B",
                accentHex = when (palette) {
                    V4ThemePalette.APEX_CYBER -> "#00839E"
                    V4ThemePalette.EMERALD_PULSE -> "#00874B"
                    V4ThemePalette.SOLAR_FLARE -> "#CC5200"
                    V4ThemePalette.MONOCHROME_PRO -> "#1F2933"
                },
                secondaryHex = palette.secondaryHex,
                accentInkHex = "#FFFFFF",
                adaptiveReason = reason
            )
        }

        val bg = if (oledBlack) "#000000" else palette.darkBgHex
        val surface = if (oledBlack) "#0A0C0F" else when (palette) {
            V4ThemePalette.APEX_CYBER -> "#111827"
            V4ThemePalette.EMERALD_PULSE -> "#0D1E18"
            V4ThemePalette.SOLAR_FLARE -> "#1F150C"
            V4ThemePalette.MONOCHROME_PRO -> "#14181B"
        }
        val surface2 = if (oledBlack) "#14171C" else when (palette) {
            V4ThemePalette.APEX_CYBER -> "#1B2436"
            V4ThemePalette.EMERALD_PULSE -> "#152B23"
            V4ThemePalette.SOLAR_FLARE -> "#2C1E12"
            V4ThemePalette.MONOCHROME_PRO -> "#1E2429"
        }
        val accentInk = when {
            palette == V4ThemePalette.MONOCHROME_PRO && reason == null -> "#0C0E10"
            else -> "#061318"
        }

        return PaletteSpec(
            palette = palette,
            useDark = true,
            oledBlack = oledBlack,
            bgHex = bg,
            surfaceHex = surface,
            surface2Hex = surface2,
            borderHex = "#24FFFFFF",
            inkHex = "#F1F5F9",
            inkMutedHex = "#94A3B8",
            accentHex = accent,
            secondaryHex = palette.secondaryHex,
            accentInkHex = accentInk,
            adaptiveReason = reason
        )
    }

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF00E5FF)): Color {
        val clean = hex.trim().removePrefix("#")
        return try {
            val value = when (clean.length) {
                6 -> 0xFF000000L or clean.toLong(16)
                8 -> clean.toLong(16)
                else -> return fallback
            }
            Color(value)
        } catch (_: Exception) {
            fallback
        }
    }

    fun toAtlasColors(spec: PaletteSpec): AtlasColors {
        val accent = parseHexColor(spec.accentHex)
        val ok = if (spec.useDark) Color(0xFF00E676) else Color(0xFF15803D)
        val warn = if (spec.useDark) Color(0xFFFFC400) else Color(0xFFB45309)
        val danger = if (spec.useDark) Color(0xFFFF5252) else Color(0xFFB91C1C)
        val border = if (spec.useDark) Color(0x1FFFFFFF) else Color(0x1F111920)
        val borderStrong = if (spec.useDark) Color(0x38FFFFFF) else Color(0x33111920)

        return AtlasColors(
            bg = parseHexColor(spec.bgHex),
            surface = parseHexColor(spec.surfaceHex),
            surface2 = parseHexColor(spec.surface2Hex),
            border = border,
            borderStrong = borderStrong,
            ink = parseHexColor(spec.inkHex),
            inkMuted = parseHexColor(spec.inkMutedHex),
            accent = accent,
            accentSoft = accent.copy(alpha = if (spec.useDark) 0.18f else 0.14f),
            accentInk = parseHexColor(spec.accentInkHex),
            ok = ok,
            okSoft = ok.copy(alpha = 0.16f),
            warn = warn,
            warnSoft = warn.copy(alpha = 0.16f),
            danger = danger,
            dangerSoft = danger.copy(alpha = 0.16f)
        )
    }
}
