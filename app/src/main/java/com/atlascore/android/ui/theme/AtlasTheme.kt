package com.atlascore.android.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.core.model.ThemePreset

enum class UiDensityScale(val id: String, val label: String, val padMultiplier: Float) {
    COMPACT("compact", "Compacta", 0.8f),
    COMFORTABLE("comfortable", "Cómoda", 1.0f),
    SPACIOUS("spacious", "Amplia", 1.2f);

    companion object {
        fun fromId(raw: String): UiDensityScale = entries.firstOrNull { it.id == raw } ?: COMFORTABLE
    }
}

val LocalUiDensity = staticCompositionLocalOf { UiDensityScale.COMFORTABLE }

/**
 * Exact semantic token palette mirrored 1:1 with web src/index.css.
 * All dark/light presets stay cohesive with Atlas Core's Carbon identity — no jarring light-blue overrides.
 */
data class AtlasColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val border: Color,
    val borderStrong: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentInk: Color,
    val ok: Color,
    val okSoft: Color,
    val warn: Color,
    val warnSoft: Color,
    val danger: Color,
    val dangerSoft: Color
)

private val CarbonPalette = AtlasColors(
    bg = Color(0xFF0E1113),
    surface = Color(0xFF161B1F),
    surface2 = Color(0xFF1E252A),
    border = Color(0x1AEBF2F0),
    borderStrong = Color(0x33EBF2F0),
    ink = Color(0xFFEEF3F2),
    inkMuted = Color(0xFF98A7A5),
    accent = Color(0xFF34BFA4),
    accentSoft = Color(0x2434BFA4),
    accentInk = Color(0xFF07201B),
    ok = Color(0xFF4ADE80),
    okSoft = Color(0x1F4ADE80),
    warn = Color(0xFFFBBF24),
    warnSoft = Color(0x1FFBBF24),
    danger = Color(0xFFF87171),
    dangerSoft = Color(0x24F87171)
)

private val AmoledPalette = CarbonPalette.copy(
    bg = Color(0xFF000000),
    surface = Color(0xFF0B0D0E),
    surface2 = Color(0xFF14181A),
    border = Color(0x1CFFFFFF),
    borderStrong = Color(0x38FFFFFF),
    ink = Color(0xFFF2F5F4),
    inkMuted = Color(0xFF9BA7A5),
    accent = Color(0xFF2DD4BF),
    accentSoft = Color(0x242DD4BF),
    accentInk = Color(0xFF042420)
)

private val BosquePalette = CarbonPalette.copy(
    bg = Color(0xFF0B120E),
    surface = Color(0xFF121C16),
    surface2 = Color(0xFF1A2820),
    accent = Color(0xFF34D399),
    accentSoft = Color(0x2434D399),
    accentInk = Color(0xFF052014)
)

private val GrafitoPalette = CarbonPalette.copy(
    bg = Color(0xFF111314),
    surface = Color(0xFF191C1E),
    surface2 = Color(0xFF23272A),
    accent = Color(0xFF5EEAD4),
    accentSoft = Color(0x225EEAD4),
    accentInk = Color(0xFF082320)
)

private val SinfoniaLightPalette = AtlasColors(
    bg = Color(0xFFF4F6F3),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFEBF0EA),
    border = Color(0x1A151F1A),
    borderStrong = Color(0x2E151F1A),
    ink = Color(0xFF141D18),
    inkMuted = Color(0xFF526158),
    accent = Color(0xFF0E6B59),
    accentSoft = Color(0x1C0E6B59),
    accentInk = Color(0xFFFFFFFF),
    ok = Color(0xFF15803D),
    okSoft = Color(0x1A15803D),
    warn = Color(0xFFB45309),
    warnSoft = Color(0x1CB45309),
    danger = Color(0xFFB91C1C),
    dangerSoft = Color(0x1AB91C1C)
)

private val ClaroLightPalette = SinfoniaLightPalette.copy(
    bg = Color(0xFFF6F7F6),
    surface2 = Color(0xFFECF0EE),
    ink = Color(0xFF141C19),
    inkMuted = Color(0xFF51605A),
    accent = Color(0xFF0F766E),
    accentSoft = Color(0x1A0F766E)
)

private val LabLightPalette = SinfoniaLightPalette.copy(
    bg = Color(0xFFF1F3F2),
    surface2 = Color(0xFFE5EAE8),
    ink = Color(0xFF111917),
    inkMuted = Color(0xFF475753),
    accent = Color(0xFF115E59),
    accentSoft = Color(0x1A115E59)
)

private val CandyLightPalette = SinfoniaLightPalette.copy(
    bg = Color(0xFFFBF5F7),
    surface2 = Color(0xFFF4E9EE),
    ink = Color(0xFF2B131F),
    inkMuted = Color(0xFF704B5D),
    accent = Color(0xFFAD1D5E),
    accentSoft = Color(0x1AAD1D5E)
)

val LocalAtlasColors = staticCompositionLocalOf { CarbonPalette }

fun resolveAtlasPalette(preset: ThemePreset, useDark: Boolean): AtlasColors = when (preset) {
    ThemePreset.CARBON -> if (useDark) CarbonPalette else SinfoniaLightPalette
    ThemePreset.AMOLED -> if (useDark) AmoledPalette else ClaroLightPalette
    ThemePreset.BOSQUE -> if (useDark) BosquePalette else SinfoniaLightPalette
    ThemePreset.GRAFITO -> if (useDark) GrafitoPalette else LabLightPalette
    ThemePreset.SINFONIA -> if (useDark) CarbonPalette else SinfoniaLightPalette
    ThemePreset.CLARO -> if (useDark) GrafitoPalette else ClaroLightPalette
    ThemePreset.LAB -> if (useDark) CarbonPalette.copy(accent = Color(0xFF2DD4BF), accentSoft = Color(0x242DD4BF)) else LabLightPalette
    ThemePreset.CANDY -> if (useDark) CarbonPalette.copy(accent = Color(0xFFF472B6), accentSoft = Color(0x24F472B6)) else CandyLightPalette
    ThemePreset.MATERIAL_YOU -> if (useDark) CarbonPalette else SinfoniaLightPalette
}

private fun toM3Scheme(palette: AtlasColors, dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = palette.accent,
        onPrimary = palette.accentInk,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.accent,
        secondary = palette.ok,
        tertiary = palette.warn,
        error = palette.danger,
        background = palette.bg,
        onBackground = palette.ink,
        surface = palette.surface,
        onSurface = palette.ink,
        surfaceVariant = palette.surface2,
        onSurfaceVariant = palette.inkMuted,
        outline = palette.border,
        outlineVariant = palette.borderStrong
    )
} else {
    lightColorScheme(
        primary = palette.accent,
        onPrimary = palette.accentInk,
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.accent,
        secondary = palette.ok,
        tertiary = palette.warn,
        error = palette.danger,
        background = palette.bg,
        onBackground = palette.ink,
        surface = palette.surface,
        onSurface = palette.ink,
        surfaceVariant = palette.surface2,
        onSurfaceVariant = palette.inkMuted,
        outline = palette.border,
        outlineVariant = palette.borderStrong
    )
}

@Composable
fun AtlasTheme(
    preset: ThemePreset,
    darkModeOverride: Boolean? = null,
    cornerRadiusDp: Int = 18,
    fontScale: Float = 1.0f,
    v4Palette: com.atlascore.android.core.model.V4ThemePalette = com.atlascore.android.core.model.V4ThemePalette.APEX_CYBER,
    useV4ExpressiveTheme: Boolean = true,
    oledBlack: Boolean = false,
    adaptiveAccentEnabled: Boolean = true,
    activeProfileId: String = "equilibrado",
    tempCelsius: Float = 32f,
    customAccentHex: String? = null,
    highContrastEnabled: Boolean = false,
    uiDensity: String = "comfortable",
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val useDark = ThemeResolver.resolveUseDark(darkModeOverride, systemDark)
    val basePalette = if (useV4ExpressiveTheme && preset != ThemePreset.MATERIAL_YOU) {
        val spec = ThemeEngine.resolveSpec(
            palette = v4Palette,
            useDark = useDark,
            oledBlack = oledBlack,
            adaptiveEnabled = adaptiveAccentEnabled,
            activeProfileId = activeProfileId,
            tempCelsius = tempCelsius
        )
        ThemeEngine.toAtlasColors(spec)
    } else {
        val raw = resolveAtlasPalette(preset, useDark)
        if (!customAccentHex.isNullOrBlank()) {
            val customCol = ThemeEngine.parseHexColor(customAccentHex, raw.accent)
            raw.copy(
                accent = customCol,
                accentSoft = customCol.copy(alpha = if (useDark) 0.18f else 0.14f)
            )
        } else raw
    }

    val dynamicColorScheme = if (preset == ThemePreset.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val base = if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        when {
            highContrastEnabled && useDark -> base.copy(
                background = Color(0xFF000000),
                surface = Color(0xFF0A0D10),
                surfaceVariant = Color(0xFF151B21),
                onBackground = Color.White,
                onSurface = Color.White
            )
            highContrastEnabled && !useDark -> base.copy(
                background = Color.White,
                surface = Color(0xFFFAFAFA),
                surfaceVariant = Color(0xFFE6ECE9),
                onBackground = Color.Black,
                onSurface = Color.Black
            )
            useDark && oledBlack -> base.copy(
                background = Color(0xFF000000),
                surface = Color(0xFF0A0C0F),
                surfaceVariant = Color(0xFF14171C)
            )
            else -> base
        }
    } else null

    val palette = if (dynamicColorScheme != null) {
        AtlasColors(
            bg = dynamicColorScheme.background,
            surface = dynamicColorScheme.surface,
            surface2 = dynamicColorScheme.surfaceVariant,
            border = dynamicColorScheme.outline.copy(alpha = if (highContrastEnabled) 0.72f else 0.28f),
            borderStrong = dynamicColorScheme.outlineVariant.copy(alpha = if (highContrastEnabled) 0.92f else 0.55f),
            ink = dynamicColorScheme.onBackground,
            inkMuted = dynamicColorScheme.onSurfaceVariant,
            accent = dynamicColorScheme.primary,
            accentSoft = dynamicColorScheme.primary.copy(alpha = if (useDark) 0.20f else 0.14f),
            accentInk = dynamicColorScheme.onPrimary,
            ok = if (useDark) Color(0xFF4ADE80) else Color(0xFF15803D),
            okSoft = if (useDark) Color(0x1F4ADE80) else Color(0x1A15803D),
            warn = if (useDark) Color(0xFFFBBF24) else Color(0xFFB45309),
            warnSoft = if (useDark) Color(0x1FFBBF24) else Color(0x1CB45309),
            danger = dynamicColorScheme.error,
            dangerSoft = dynamicColorScheme.error.copy(alpha = 0.16f)
        )
    } else if (highContrastEnabled) {
        if (useDark) {
            basePalette.copy(
                bg = Color(0xFF000000),
                surface = Color(0xFF0A0D10),
                surface2 = Color(0xFF151B21),
                border = Color(0x66FFFFFF),
                borderStrong = Color(0xCCFFFFFF),
                ink = Color(0xFFFFFFFF),
                inkMuted = Color(0xFFD6E0DF)
            )
        } else {
            basePalette.copy(
                bg = Color(0xFFFFFFFF),
                surface = Color(0xFFFAFAFA),
                surface2 = Color(0xFFE6ECE9),
                border = Color(0x66000000),
                borderStrong = Color(0xCC000000),
                ink = Color(0xFF000000),
                inkMuted = Color(0xFF1F2B26)
            )
        }
    } else if (useDark && oledBlack) {
        basePalette.copy(
            bg = Color(0xFF000000),
            surface = Color(0xFF0A0C0F),
            surface2 = Color(0xFF14171C)
        )
    } else {
        basePalette
    }

    val colorScheme = dynamicColorScheme ?: toM3Scheme(palette, useDark)

    val isFlatClassic = !useV4ExpressiveTheme && preset in setOf(
        ThemePreset.SINFONIA,
        ThemePreset.CLARO,
        ThemePreset.LAB,
        ThemePreset.CANDY
    )
    val effectiveRadius = if (cornerRadiusDp in 6..28) cornerRadiusDp else ThemeEngine.resolveRadiusForUiScale(fontScale, isFlatClassic)
    val shapes = Shapes(
        small = RoundedCornerShape((effectiveRadius - 6).coerceAtLeast(6).dp),
        medium = RoundedCornerShape(effectiveRadius.dp),
        large = RoundedCornerShape((effectiveRadius + 6).coerceAtMost(32).dp)
    )

    val scale = fontScale.coerceIn(0.85f, 1.3f)
    val base = Typography()
    val scaledTypography = base.copy(
        displaySmall = base.displaySmall.copy(
            fontSize = (32 * scale).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.9).sp,
            fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum"
        ),
        headlineMedium = base.headlineMedium.copy(
            fontSize = (26 * scale).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.7).sp,
            fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum"
        ),
        headlineSmall = base.headlineSmall.copy(
            fontSize = (21 * scale).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            fontFamily = FontFamily.SansSerif
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = (18 * scale).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
            fontFamily = FontFamily.SansSerif
        ),
        titleMedium = base.titleMedium.copy(
            fontSize = (16 * scale).sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.1).sp,
            fontFamily = FontFamily.SansSerif
        ),
        bodyMedium = base.bodyMedium.copy(
            fontSize = (14 * scale).sp,
            lineHeight = (20 * scale).sp,
            fontFamily = FontFamily.SansSerif
        ),
        bodySmall = base.bodySmall.copy(
            fontSize = (12.5 * scale).sp,
            lineHeight = (18 * scale).sp,
            fontFamily = FontFamily.SansSerif
        ),
        labelLarge = base.labelLarge.copy(
            fontSize = (13 * scale).sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp,
            fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum"
        ),
        labelMedium = base.labelMedium.copy(
            fontSize = (12 * scale).sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum"
        ),
        labelSmall = base.labelSmall.copy(
            fontSize = (11 * scale).sp,
            fontFamily = FontFamily.SansSerif,
            fontFeatureSettings = "tnum"
        )
    )

    CompositionLocalProvider(
        LocalAtlasColors provides palette,
        LocalUiDensity provides UiDensityScale.fromId(uiDensity)
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = scaledTypography,
            content = content
        )
    }
}
