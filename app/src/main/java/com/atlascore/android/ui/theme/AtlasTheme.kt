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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.core.model.ThemePreset

private fun sinfoniaScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFF4ED4B7),
        onPrimary = Color(0xFF05241D),
        primaryContainer = Color(0xFF13483C),
        onPrimaryContainer = Color(0xFFCFF5EC),
        background = Color(0xFF0E1411),
        onBackground = Color(0xFFECF3EE),
        surface = Color(0xFF151D19),
        onSurface = Color(0xFFECF3EE),
        surfaceVariant = Color(0xFF1E2823),
        onSurfaceVariant = Color(0xFF9FB0A6),
        outline = Color(0x28EBF5EF)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF0E6B59),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFD5EDE6),
        onPrimaryContainer = Color(0xFF0A382F),
        background = Color(0xFFF4F6F3),
        onBackground = Color(0xFF141D18),
        surface = Color.White,
        onSurface = Color(0xFF141D18),
        surfaceVariant = Color(0xFFEBF0EA),
        onSurfaceVariant = Color(0xFF526158),
        outline = Color(0x1F151F1A)
    )
}

private fun claroScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFF7CA7FF),
        onPrimary = Color(0xFF0B2252),
        primaryContainer = Color(0xFF1A3775),
        onPrimaryContainer = Color(0xFFDBE7FF),
        background = Color(0xFF0F131A),
        onBackground = Color(0xFFEDF2FA),
        surface = Color(0xFF161C26),
        onSurface = Color(0xFFEDF2FA),
        surfaceVariant = Color(0xFF212938),
        onSurfaceVariant = Color(0xFF9EACBF),
        outline = Color(0x26EBF1FA)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF1D4ED8),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDBEAFE),
        onPrimaryContainer = Color(0xFF1E3A8A),
        background = Color(0xFFF4F5F8),
        onBackground = Color(0xFF121A28),
        surface = Color.White,
        onSurface = Color(0xFF121A28),
        surfaceVariant = Color(0xFFECEFF5),
        onSurfaceVariant = Color(0xFF536074),
        outline = Color(0x1F121A28)
    )
}

private fun carbonScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF34BFA4),
    onPrimary = Color(0xFF07201B),
    primaryContainer = Color(0xFF114037),
    onPrimaryContainer = Color(0xFFC3F2E8),
    background = Color(0xFF0E1113),
    onBackground = Color(0xFFEEF3F2),
    surface = Color(0xFF161B1F),
    onSurface = Color(0xFFEEF3F2),
    surfaceVariant = Color(0xFF1E252A),
    onSurfaceVariant = Color(0xFF98A7A5),
    outline = Color(0x22EBF2F0)
)

private fun labScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFF60A5FA),
        onPrimary = Color(0xFF082447),
        background = Color(0xFF0D1117),
        onBackground = Color(0xFFECF2F8),
        surface = Color(0xFF151B23),
        onSurface = Color(0xFFECF2F8),
        surfaceVariant = Color(0xFF1E2631),
        onSurfaceVariant = Color(0xFF94A3B8),
        outline = Color(0x28CBD5E1)
    )
} else {
    lightColorScheme(
        primary = Color(0xFF0B57D0),
        onPrimary = Color.White,
        background = Color(0xFFEEF1F5),
        onBackground = Color(0xFF0F172A),
        surface = Color.White,
        onSurface = Color(0xFF0F172A),
        surfaceVariant = Color(0xFFE4E9F0),
        onSurfaceVariant = Color(0xFF475569),
        outline = Color(0x220F172A)
    )
}

private fun candyScheme(dark: Boolean): ColorScheme = if (dark) {
    darkColorScheme(
        primary = Color(0xFFF472B6),
        onPrimary = Color(0xFF420826),
        background = Color(0xFF180F14),
        onBackground = Color(0xFFFAEBF3),
        surface = Color(0xFF23161D),
        onSurface = Color(0xFFFAEBF3),
        surfaceVariant = Color(0xFF301F28),
        onSurfaceVariant = Color(0xFFC4A0B3),
        outline = Color(0x26FCE7F3)
    )
} else {
    lightColorScheme(
        primary = Color(0xFFAD1D5E),
        onPrimary = Color.White,
        background = Color(0xFFFBF5F7),
        onBackground = Color(0xFF2B131F),
        surface = Color.White,
        onSurface = Color(0xFF2B131F),
        surfaceVariant = Color(0xFFF4E9EE),
        onSurfaceVariant = Color(0xFF704B5D),
        outline = Color(0x1F381426)
    )
}

private fun amoledScheme(): ColorScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF042420),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F5F4),
    surface = Color(0xFF0B0D0E),
    onSurface = Color(0xFFF2F5F4),
    surfaceVariant = Color(0xFF14181A),
    onSurfaceVariant = Color(0xFF9BA7A5),
    outline = Color(0x24FFFFFF)
)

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
    val colorScheme = when (preset) {
        ThemePreset.SINFONIA -> sinfoniaScheme(useDark)
        ThemePreset.CLARO -> claroScheme(useDark)
        ThemePreset.CARBON -> if (darkModeOverride == false) sinfoniaScheme(false) else carbonScheme()
        ThemePreset.LAB -> labScheme(useDark)
        ThemePreset.CANDY -> candyScheme(useDark)
        ThemePreset.AMOLED -> if (darkModeOverride == false) claroScheme(false) else amoledScheme()
        ThemePreset.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                sinfoniaScheme(useDark)
            }
        }
    }

    val radius = cornerRadiusDp.coerceIn(6, 28)
    val shapes = Shapes(
        small = RoundedCornerShape((radius - 6).coerceAtLeast(4).dp),
        medium = RoundedCornerShape(radius.dp),
        large = RoundedCornerShape((radius + 4).coerceAtMost(32).dp)
    )

    val scale = fontScale.coerceIn(0.85f, 1.3f)
    val base = Typography()
    val scaledTypography = base.copy(
        headlineSmall = base.headlineSmall.copy(fontSize = (24 * scale).sp),
        titleMedium = base.titleMedium.copy(fontSize = (16 * scale).sp),
        bodyMedium = base.bodyMedium.copy(fontSize = (14 * scale).sp),
        bodySmall = base.bodySmall.copy(fontSize = (12 * scale).sp),
        labelLarge = base.labelLarge.copy(fontSize = (14 * scale).sp),
        labelSmall = base.labelSmall.copy(fontSize = (11 * scale).sp)
    )

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = shapes,
        typography = scaledTypography,
        content = content
    )
}
