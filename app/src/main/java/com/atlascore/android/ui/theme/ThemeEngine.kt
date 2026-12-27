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
                inkMutedHex = "#455661",
                accentHex = when (palette) {
                    V4ThemePalette.APEX_CYBER -> "#006B82"
                    V4ThemePalette.EMERALD_PULSE -> "#006E3C"
                    V4ThemePalette.SOLAR_FLARE -> "#B34700"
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

    /**
     * Derives corner radius coherently from the single unified "Escala de interfaz" control.
     * Flat classic presets keep crisp 10–14 dp corners; expressive/adaptive presets scale smoothly.
     */
    fun resolveRadiusForUiScale(uiScale: Float, isFlatClassic: Boolean = false): Int {
        val safe = uiScale.coerceIn(0.85f, 1.25f)
        val base = if (isFlatClassic) 12f else 18f
        return kotlin.math.round(base * safe).toInt().coerceIn(8, 28)
    }
}

enum class ThemeCategory(val id: String, val label: String) {
    ALL("all", "Todos"),
    MATERIAL_YOU("material_you", "Material You"),
    CLASSIC("classic", "Clásico plano"),
    MONOCHROME("monochrome", "Monocromático"),
    ADAPTIVE("adaptive", "Adaptativo"),
    AMOLED("amoled", "AMOLED")
}

data class UnifiedThemeEntry(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: ThemeCategory,
    val isDark: Boolean,
    val primaryHex: String,
    val secondaryHex: String,
    val previewBgHex: String,
    val v4Palette: V4ThemePalette? = null,
    val classicPreset: com.atlascore.android.core.model.ThemePreset? = null
)

/**
 * Single unified source of truth for all Atlas Core themes inside one Appearance section.
 * Enforces the single-active-theme invariant across Material You, Classic flat, Monochrome,
 * Adaptive color palettes, and AMOLED.
 */
object UnifiedThemeCatalog {
    val allThemes: List<UnifiedThemeEntry> = listOf(
        UnifiedThemeEntry(
            id = "preset.material_you",
            name = "Material You dinámico",
            subtitle = "Toma los colores del fondo de pantalla (Android 12+)",
            category = ThemeCategory.MATERIAL_YOU,
            isDark = false,
            primaryHex = "#34BFA4",
            secondaryHex = "#0E6B59",
            previewBgHex = "#E8F0EE",
            classicPreset = com.atlascore.android.core.model.ThemePreset.MATERIAL_YOU
        ),
        UnifiedThemeEntry(
            id = "v4.apex_cyber",
            name = "Apex Cyber",
            subtitle = "Cian eléctrico + grafito profundo (adaptativo)",
            category = ThemeCategory.ADAPTIVE,
            isDark = true,
            primaryHex = "#00E5FF",
            secondaryHex = "#34D399",
            previewBgHex = "#090D16",
            v4Palette = V4ThemePalette.APEX_CYBER
        ),
        UnifiedThemeEntry(
            id = "v4.emerald_pulse",
            name = "Emerald Pulse",
            subtitle = "Verde táctico luminoso (adaptativo)",
            category = ThemeCategory.ADAPTIVE,
            isDark = true,
            primaryHex = "#00E676",
            secondaryHex = "#1DE9B6",
            previewBgHex = "#07120E",
            v4Palette = V4ThemePalette.EMERALD_PULSE
        ),
        UnifiedThemeEntry(
            id = "v4.solar_flare",
            name = "Solar Flare",
            subtitle = "Ámbar intenso + contraste cálido (adaptativo)",
            category = ThemeCategory.ADAPTIVE,
            isDark = true,
            primaryHex = "#FF6D00",
            secondaryHex = "#FFC400",
            previewBgHex = "#140D07",
            v4Palette = V4ThemePalette.SOLAR_FLARE
        ),
        UnifiedThemeEntry(
            id = "preset.carbon",
            name = "Carbon",
            subtitle = "Oscuro sobrio equilibrado de Atlas Core",
            category = ThemeCategory.ADAPTIVE,
            isDark = true,
            primaryHex = "#34BFA4",
            secondaryHex = "#1E252A",
            previewBgHex = "#0E1113",
            classicPreset = com.atlascore.android.core.model.ThemePreset.CARBON
        ),
        UnifiedThemeEntry(
            id = "preset.bosque",
            name = "Bosque nocturno",
            subtitle = "Verde profundo de descanso nocturno",
            category = ThemeCategory.ADAPTIVE,
            isDark = true,
            primaryHex = "#34D399",
            secondaryHex = "#1A2820",
            previewBgHex = "#0B120E",
            classicPreset = com.atlascore.android.core.model.ThemePreset.BOSQUE
        ),
        UnifiedThemeEntry(
            id = "preset.amoled",
            name = "AMOLED Puro",
            subtitle = "Negro real #000000 para ahorro en pantallas OLED",
            category = ThemeCategory.AMOLED,
            isDark = true,
            primaryHex = "#2DD4BF",
            secondaryHex = "#14181A",
            previewBgHex = "#000000",
            classicPreset = com.atlascore.android.core.model.ThemePreset.AMOLED
        ),
        UnifiedThemeEntry(
            id = "v4.monochrome_pro",
            name = "Monochrome Pro",
            subtitle = "Escala de grises neutra sin distracciones",
            category = ThemeCategory.MONOCHROME,
            isDark = true,
            primaryHex = "#ECEFF1",
            secondaryHex = "#90A4AE",
            previewBgHex = "#0C0E10",
            v4Palette = V4ThemePalette.MONOCHROME_PRO
        ),
        UnifiedThemeEntry(
            id = "preset.grafito",
            name = "Grafito",
            subtitle = "Gris técnico con toque sutil menta",
            category = ThemeCategory.MONOCHROME,
            isDark = true,
            primaryHex = "#5EEAD4",
            secondaryHex = "#23272A",
            previewBgHex = "#111314",
            classicPreset = com.atlascore.android.core.model.ThemePreset.GRAFITO
        ),
        UnifiedThemeEntry(
            id = "preset.sinfonia",
            name = "Sinfonía Orgánica",
            subtitle = "Material Clásico plano en marfil y esmeralda",
            category = ThemeCategory.CLASSIC,
            isDark = false,
            primaryHex = "#0E6B59",
            secondaryHex = "#EBF0EA",
            previewBgHex = "#F4F6F3",
            classicPreset = com.atlascore.android.core.model.ThemePreset.SINFONIA
        ),
        UnifiedThemeEntry(
            id = "preset.claro",
            name = "Claro Expresivo",
            subtitle = "Material Clásico luminoso de uso diurno",
            category = ThemeCategory.CLASSIC,
            isDark = false,
            primaryHex = "#0F766E",
            secondaryHex = "#ECF0EE",
            previewBgHex = "#F6F7F6",
            classicPreset = com.atlascore.android.core.model.ThemePreset.CLARO
        ),
        UnifiedThemeEntry(
            id = "preset.lab",
            name = "Lab",
            subtitle = "Plano de laboratorio con lectura precisa",
            category = ThemeCategory.CLASSIC,
            isDark = false,
            primaryHex = "#115E59",
            secondaryHex = "#E5EAE8",
            previewBgHex = "#F1F3F2",
            classicPreset = com.atlascore.android.core.model.ThemePreset.LAB
        ),
        UnifiedThemeEntry(
            id = "preset.candy",
            name = "Candy",
            subtitle = "Material plano en rosa vino y crema",
            category = ThemeCategory.CLASSIC,
            isDark = false,
            primaryHex = "#AD1D5E",
            secondaryHex = "#F4E9EE",
            previewBgHex = "#FBF5F7",
            classicPreset = com.atlascore.android.core.model.ThemePreset.CANDY
        )
    )

    fun filterByCategory(category: ThemeCategory): List<UnifiedThemeEntry> =
        if (category == ThemeCategory.ALL) allThemes else allThemes.filter { it.category == category }

    fun isEntryActive(
        entry: UnifiedThemeEntry,
        useV4ExpressiveTheme: Boolean,
        v4Palette: V4ThemePalette,
        themePreset: com.atlascore.android.core.model.ThemePreset,
        activeCustomThemeId: String?
    ): Boolean {
        if (activeCustomThemeId != null) return false
        return if (entry.v4Palette != null) {
            useV4ExpressiveTheme && v4Palette == entry.v4Palette
        } else {
            !useV4ExpressiveTheme && themePreset == entry.classicPreset
        }
    }
}
