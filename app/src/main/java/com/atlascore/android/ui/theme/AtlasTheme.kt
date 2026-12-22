package com.atlascore.android.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.atlascore.android.core.model.ThemePreset

private fun sinfoniaScheme(): ColorScheme = lightColorScheme(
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

private fun claroScheme(): ColorScheme = lightColorScheme(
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

private fun labScheme(): ColorScheme = lightColorScheme(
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

private fun candyScheme(): ColorScheme = lightColorScheme(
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
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = when (preset) {
        ThemePreset.SINFONIA -> sinfoniaScheme()
        ThemePreset.CLARO -> claroScheme()
        ThemePreset.CARBON -> carbonScheme()
        ThemePreset.LAB -> labScheme()
        ThemePreset.CANDY -> candyScheme()
        ThemePreset.AMOLED -> amoledScheme()
        ThemePreset.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (preset.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                sinfoniaScheme()
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        content = content
    )
}
