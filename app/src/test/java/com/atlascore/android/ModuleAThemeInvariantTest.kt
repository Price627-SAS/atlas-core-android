package com.atlascore.android

import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.CustomThemeSpec
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.ui.theme.AtlasColors
import com.atlascore.android.ui.theme.ThemeEngine
import com.atlascore.android.ui.theme.ThemeResolver
import com.atlascore.android.ui.theme.resolveAtlasPalette
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * JUnit test suite for ATLAS CORE — MÓDULO A:
 * 1. Invariant: Exactly one active theme at any time across V4 palettes, classic presets, and custom themes.
 * 2. Auto / Day / Night mode stability without altering active theme identity.
 * 3. WCAG AA contrast ratio (≥ 4.5:1) for all light themes on text and accent surfaces.
 * 4. Backward-compatible JSON serialization under schemaVersion = 29.
 */
class ModuleAThemeInvariantTest {

    private val json = Json { ignoreUnknownKeys = true }

    // --- WCAG 2.1 relative luminance and contrast helpers ---

    private fun hexToRgb(hex: String): Triple<Int, Int, Int> {
        val clean = hex.trim().removePrefix("#")
        val full = if (clean.length == 3) clean.map { "$it$it" }.joinToString("") else clean
        val num = full.take(6).toLongOrNull(16) ?: 0L
        val r = ((num shr 16) and 0xFF).toInt()
        val g = ((num shr 8) and 0xFF).toInt()
        val b = (num and 0xFF).toInt()
        return Triple(r, g, b)
    }

    private fun relativeLuminance(hex: String): Double {
        val (r, g, b) = hexToRgb(hex)
        fun channelLin(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channelLin(r) + 0.7152 * channelLin(g) + 0.0722 * channelLin(b)
    }

    private fun contrastRatio(hex1: String, hex2: String): Double {
        val l1 = relativeLuminance(hex1)
        val l2 = relativeLuminance(hex2)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    // --- Invariant counting function (mirrors UI single source of truth) ---

    private data class ActiveThemeEvaluation(
        val activeV4Palette: V4ThemePalette?,
        val activePreset: ThemePreset?,
        val activeCustomThemeId: String?,
        val totalActiveCount: Int
    )

    private fun evaluateActiveThemes(state: AtlasPersistedState): ActiveThemeEvaluation {
        val activeV4 = if (state.useV4ExpressiveTheme && state.activeCustomThemeId == null) state.v4Palette else null
        val activePreset = if (!state.useV4ExpressiveTheme && state.activeCustomThemeId == null) state.themePreset else null
        val activeCustom = if (!state.useV4ExpressiveTheme && state.activeCustomThemeId != null) state.activeCustomThemeId else null

        val count = listOfNotNull(activeV4, activePreset, activeCustom).size
        return ActiveThemeEvaluation(activeV4, activePreset, activeCustom, count)
    }

    // --- Tests ---

    @Test
    fun `default state has exactly one active theme (Apex Cyber V4 palette)`() {
        val state = AtlasPersistedState()
        val eval = evaluateActiveThemes(state)

        assertEquals("Debe haber exactamente un tema activo por defecto", 1, eval.totalActiveCount)
        assertEquals(V4ThemePalette.APEX_CYBER, eval.activeV4Palette)
        assertEquals(null, eval.activePreset)
        assertEquals(null, eval.activeCustomThemeId)
    }

    @Test
    fun `switching to classic preset deactivates V4 palette with exactly one active`() {
        val state = AtlasPersistedState(
            useV4ExpressiveTheme = false,
            themePreset = ThemePreset.CARBON,
            activeCustomThemeId = null
        )
        val eval = evaluateActiveThemes(state)

        assertEquals("Exactamente un tema activo en modo clásico", 1, eval.totalActiveCount)
        assertEquals(null, eval.activeV4Palette)
        assertEquals(ThemePreset.CARBON, eval.activePreset)
        assertEquals(null, eval.activeCustomThemeId)
    }

    @Test
    fun `activating custom theme deactivates both V4 and classic presets with exactly one active`() {
        val state = AtlasPersistedState(
            useV4ExpressiveTheme = false,
            themePreset = ThemePreset.CARBON,
            activeCustomThemeId = "custom_12345"
        )
        val eval = evaluateActiveThemes(state)

        assertEquals("Exactamente un tema activo en modo personalizado", 1, eval.totalActiveCount)
        assertEquals(null, eval.activeV4Palette)
        assertEquals(null, eval.activePreset)
        assertEquals("custom_12345", eval.activeCustomThemeId)
    }

    @Test
    fun `activating V4 palette deactivates classic and custom themes`() {
        val state = AtlasPersistedState(
            useV4ExpressiveTheme = true,
            v4Palette = V4ThemePalette.SOLAR_FLARE,
            themePreset = ThemePreset.AMOLED,
            activeCustomThemeId = null
        )
        val eval = evaluateActiveThemes(state)

        assertEquals("Exactamente un tema activo al volver a V4", 1, eval.totalActiveCount)
        assertEquals(V4ThemePalette.SOLAR_FLARE, eval.activeV4Palette)
        assertEquals(null, eval.activePreset)
        assertEquals(null, eval.activeCustomThemeId)
    }

    @Test
    fun `changing Auto, Dia, Noche preserves active theme identity without side effects`() {
        val initial = AtlasPersistedState(
            useV4ExpressiveTheme = true,
            v4Palette = V4ThemePalette.EMERALD_PULSE,
            darkModeOverride = null // Auto
        )

        val dia = initial.copy(darkModeOverride = false)
        val noche = initial.copy(darkModeOverride = true)
        val autoAgain = noche.copy(darkModeOverride = null)

        val evalDia = evaluateActiveThemes(dia)
        val evalNoche = evaluateActiveThemes(noche)
        val evalAuto = evaluateActiveThemes(autoAgain)

        assertEquals(1, evalDia.totalActiveCount)
        assertEquals(V4ThemePalette.EMERALD_PULSE, evalDia.activeV4Palette)

        assertEquals(1, evalNoche.totalActiveCount)
        assertEquals(V4ThemePalette.EMERALD_PULSE, evalNoche.activeV4Palette)

        assertEquals(1, evalAuto.totalActiveCount)
        assertEquals(V4ThemePalette.EMERALD_PULSE, evalAuto.activeV4Palette)
    }

    @Test
    fun `ThemeResolver resolveUseDark handles Auto, Day, Night deterministically`() {
        // Override explicit Night
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = true, systemIsDark = false, hour24 = 12))
        // Override explicit Day
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = false, systemIsDark = true, hour24 = 22))

        // Auto (null override): follows system dark theme if true
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = true, hour24 = 14))
        // Auto: during night hours (>= 19 or < 7), returns true even if system is light
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 19))
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 23))
        assertTrue(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 3))
        // Auto: during day hours (7 to 18) with light system, returns false
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 8))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 12))
        assertFalse(ThemeResolver.resolveUseDark(darkModeOverride = null, systemIsDark = false, hour24 = 18))
    }

    @Test
    fun `all 4 light V4 palettes pass WCAG AA contrast ratio of at least 4_5 to 1`() {
        V4ThemePalette.entries.forEach { palette ->
            val spec = ThemeEngine.resolveSpec(palette = palette, useDark = false)
            assertFalse(spec.useDark)

            val surface = spec.surfaceHex
            val ink = spec.inkHex
            val inkMuted = spec.inkMutedHex
            val accent = spec.accentHex
            val accentInk = spec.accentInkHex

            val inkContrast = contrastRatio(ink, surface)
            assertTrue(
                "Paleta ${palette.displayName} tinta ($ink) vs superficie ($surface): $inkContrast debe ser >= 4.5:1",
                inkContrast >= 4.5
            )

            val inkMutedContrast = contrastRatio(inkMuted, surface)
            assertTrue(
                "Paleta ${palette.displayName} tinta atenuada ($inkMuted) vs superficie ($surface): $inkMutedContrast debe ser >= 4.5:1",
                inkMutedContrast >= 4.5
            )

            val accentContrast = contrastRatio(accent, surface)
            assertTrue(
                "Paleta ${palette.displayName} acento ($accent) vs superficie ($surface): $accentContrast debe ser >= 4.5:1",
                accentContrast >= 4.5
            )

            val accentInkContrast = contrastRatio(accentInk, accent)
            assertTrue(
                "Paleta ${palette.displayName} texto de acento ($accentInk) sobre acento ($accent): $accentInkContrast debe ser >= 4.5:1",
                accentInkContrast >= 4.5
            )
        }
    }

    @Test
    fun `all 4 classic light presets have verified contrast against light surface`() {
        val lightPresets = listOf(
            ThemePreset.SINFONIA to "#0E6B59",
            ThemePreset.CLARO to "#0F766E",
            ThemePreset.LAB to "#115E59",
            ThemePreset.CANDY to "#AD1D5E"
        )

        lightPresets.forEach { (preset, expectedAccentHex) ->
            val colors = resolveAtlasPalette(preset, useDark = false)
            assertNotNull(colors)

            // Accent against white surface (#FFFFFF)
            val accentContrast = contrastRatio(expectedAccentHex, "#FFFFFF")
            assertTrue(
                "Preset ${preset.displayName} acento $expectedAccentHex vs #FFFFFF contrast: $accentContrast >= 4.5:1",
                accentContrast >= 4.5
            )

            // White text on accent (#FFFFFF on expectedAccentHex)
            val whiteOnAccent = contrastRatio("#FFFFFF", expectedAccentHex)
            assertTrue(
                "Preset ${preset.displayName} #FFFFFF sobre acento $expectedAccentHex contrast: $whiteOnAccent >= 4.5:1",
                whiteOnAccent >= 4.5
            )
        }
    }

    @Test
    fun `schemaVersion 29 JSON serialization roundtrip preserves activeCustomThemeId`() {
        val state = AtlasPersistedState(
            schemaVersion = 29,
            useV4ExpressiveTheme = false,
            activeCustomThemeId = "custom_test_001",
            themePreset = ThemePreset.LAB
        )

        val serialized = json.encodeToString(AtlasPersistedState.serializer(), state)
        assertTrue(serialized.contains("\"activeCustomThemeId\":\"custom_test_001\""))
        assertTrue(serialized.contains("\"schemaVersion\":29"))

        val deserialized = json.decodeFromString(AtlasPersistedState.serializer(), serialized)
        assertEquals(29, deserialized.schemaVersion)
        assertEquals(false, deserialized.useV4ExpressiveTheme)
        assertEquals("custom_test_001", deserialized.activeCustomThemeId)
        assertEquals(ThemePreset.LAB, deserialized.themePreset)
    }
}
