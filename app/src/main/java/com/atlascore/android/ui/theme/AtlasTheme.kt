package com.atlascore.android.ui.theme

import android.os.Build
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

/**
 * Exact semantic token palette mirrored 1:1 from web src/index.css.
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
    bg = Color(0xFF111214),
    surface = Color(0xFF191B1F),
    surface2 = Color(0xFF23262C),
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
    bg = Color(0xFFF4F5F8),
    surface2 = Color(0xFFECEFF5),
    ink = Color(0xFF121A28),
    inkMuted = Color(0xFF536074),
    accent = Color(0xFF1D4ED8),
    accentSoft = Color(0x1A1D4ED8)
)

private val LabLightPalette = SinfoniaLightPalette.copy(
    bg = Color(0xFFEEF1F5),
    surface2 = Color(0xFFE4E9F0),
    ink = Color(0xFF0F172A),
    inkMuted = Color(0xFF475569),
    accent = Color(0xFF0B57D0),
    accentSoft = Color(0x1A0B57D0)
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
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val useDark = darkModeOverride ?: preset.isDark

    val palette = when (preset) {
        ThemePreset.CARBON -> if (darkModeOverride == false) SinfoniaLightPalette else CarbonPalette
        ThemePreset.AMOLED -> if (darkModeOverride == false) ClaroLightPalette else AmoledPalette
        ThemePreset.BOSQUE -> if (darkModeOverride == false) SinfoniaLightPalette else BosquePalette
        ThemePreset.GRAFITO -> if (darkModeOverride == false) LabLightPalette else GrafitoPalette
        ThemePreset.SINFONIA -> if (useDark) CarbonPalette else SinfoniaLightPalette
        ThemePreset.CLARO -> if (useDark) CarbonPalette.copy(accent = Color(0xFF60A5FA), accentSoft = Color(0x2460A5FA)) else ClaroLightPalette
        ThemePreset.LAB -> if (useDark) CarbonPalette.copy(accent = Color(0xFF60A5FA), accentSoft = Color(0x2460A5FA)) else LabLightPalette
        ThemePreset.CANDY -> if (useDark) CarbonPalette.copy(accent = Color(0xFFF472B6), accentSoft = Color(0x24F472B6)) else CandyLightPalette
        ThemePreset.MATERIAL_YOU -> if (useDark) CarbonPalette else SinfoniaLightPalette
    }

    val colorScheme = if (preset == ThemePreset.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        toM3Scheme(palette, useDark)
    }

    val radius = cornerRadiusDp.coerceIn(6, 28)
    val shapes = Shapes(
        small = RoundedCornerShape((radius - 6).coerceAtLeast(6).dp),
        medium = RoundedCornerShape(radius.dp),
        large = RoundedCornerShape((radius + 6).coerceAtMost(32).dp)
    )

    val scale = fontScale.coerceIn(0.85f, 1.3f)
    val base = Typography()
    val scaledTypography = base.copy(
        headlineMedium = base.headlineMedium.copy(fontSize = (28 * scale).sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineSmall = base.headlineSmall.copy(fontSize = (22 * scale).sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
        titleLarge = base.titleLarge.copy(fontSize = (18 * scale).sp, fontWeight = FontWeight.SemiBold),
        titleMedium = base.titleMedium.copy(fontSize = (16 * scale).sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = base.bodyMedium.copy(fontSize = (14 * scale).sp),
        bodySmall = base.bodySmall.copy(fontSize = (12 * scale).sp),
        labelLarge = base.labelLarge.copy(fontSize = (13 * scale).sp, fontWeight = FontWeight.SemiBold),
        labelSmall = base.labelSmall.copy(fontSize = (11 * scale).sp, fontFamily = FontFamily.SansSerif)
    )

    CompositionLocalProvider(LocalAtlasColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = scaledTypography,
            content = content
        )
    }
}
