package com.atlascore.android

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlascore.android.ui.AtlasCoreScaffold
import com.atlascore.android.ui.AtlasViewModel
import com.atlascore.android.ui.theme.AtlasTheme
import com.atlascore.android.ui.theme.ThemeEngine
import com.atlascore.android.ui.theme.ThemeResolver
import com.atlascore.android.ui.theme.resolveAtlasPalette

import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0E1113")),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#161B1F"))
        )
        setContent {
            val vm: AtlasViewModel = viewModel()
            val persisted by vm.persistedState.collectAsState()
            val startupError by vm.startupError.collectAsState()
            val context = LocalContext.current
            val lifecycleOwner = LocalLifecycleOwner.current

            DisposableEffect(lifecycleOwner, vm) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        vm.onAppResumed()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val systemDark = isSystemInDarkTheme()
            val useDark = ThemeResolver.resolveUseDark(persisted.darkModeOverride, systemDark)
            val baseBarPalette = if (persisted.useV4ExpressiveTheme && persisted.themePreset != com.atlascore.android.core.model.ThemePreset.MATERIAL_YOU) {
                ThemeEngine.toAtlasColors(
                    ThemeEngine.resolveSpec(
                        palette = persisted.v4Palette,
                        useDark = useDark,
                        oledBlack = persisted.oledBlackEnabled,
                        adaptiveEnabled = persisted.adaptiveAccentEnabled,
                        activeProfileId = persisted.activeProfileId
                    )
                )
            } else {
                val raw = resolveAtlasPalette(persisted.themePreset, useDark)
                val customAccent = persisted.accentHex
                if (!customAccent.isNullOrBlank()) {
                    val customCol = ThemeEngine.parseHexColor(customAccent, raw.accent)
                    raw.copy(
                        accent = customCol,
                        accentSoft = customCol.copy(alpha = if (useDark) 0.18f else 0.14f)
                    )
                } else raw
            }

            val activePalette = when {
                persisted.themePreset == com.atlascore.android.core.model.ThemePreset.MATERIAL_YOU &&
                    android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S -> {
                    val dyn = if (useDark) {
                        androidx.compose.material3.dynamicDarkColorScheme(context)
                    } else {
                        androidx.compose.material3.dynamicLightColorScheme(context)
                    }
                    baseBarPalette.copy(
                        bg = when {
                            persisted.highContrastEnabled && useDark -> androidx.compose.ui.graphics.Color.Black
                            persisted.highContrastEnabled && !useDark -> androidx.compose.ui.graphics.Color.White
                            useDark && persisted.oledBlackEnabled -> androidx.compose.ui.graphics.Color.Black
                            else -> dyn.background
                        },
                        surface = when {
                            persisted.highContrastEnabled && useDark -> androidx.compose.ui.graphics.Color(0xFF0A0D10)
                            persisted.highContrastEnabled && !useDark -> androidx.compose.ui.graphics.Color(0xFFFAFAFA)
                            useDark && persisted.oledBlackEnabled -> androidx.compose.ui.graphics.Color(0xFF0A0C0F)
                            else -> dyn.surface
                        }
                    )
                }
                persisted.highContrastEnabled && useDark -> baseBarPalette.copy(
                    bg = androidx.compose.ui.graphics.Color.Black,
                    surface = androidx.compose.ui.graphics.Color(0xFF0A0D10)
                )
                persisted.highContrastEnabled && !useDark -> baseBarPalette.copy(
                    bg = androidx.compose.ui.graphics.Color.White,
                    surface = androidx.compose.ui.graphics.Color(0xFFFAFAFA)
                )
                useDark && persisted.oledBlackEnabled -> baseBarPalette.copy(
                    bg = androidx.compose.ui.graphics.Color.Black,
                    surface = androidx.compose.ui.graphics.Color(0xFF0A0C0F)
                )
                else -> baseBarPalette
            }

            LaunchedEffect(useDark, activePalette.bg, activePalette.surface) {
                val bgArgb = activePalette.bg.toArgb()
                val surfaceArgb = activePalette.surface.toArgb()
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) {
                        SystemBarStyle.dark(bgArgb)
                    } else {
                        SystemBarStyle.light(bgArgb, AndroidColor.parseColor("#141D18"))
                    },
                    navigationBarStyle = if (useDark) {
                        SystemBarStyle.dark(surfaceArgb)
                    } else {
                        SystemBarStyle.light(surfaceArgb, AndroidColor.parseColor("#141D18"))
                    }
                )
            }

            AtlasTheme(
                preset = persisted.themePreset,
                darkModeOverride = persisted.darkModeOverride,
                cornerRadiusDp = persisted.cornerRadiusDp,
                fontScale = persisted.uiScale,
                v4Palette = persisted.v4Palette,
                useV4ExpressiveTheme = persisted.useV4ExpressiveTheme,
                oledBlack = persisted.oledBlackEnabled,
                adaptiveAccentEnabled = persisted.adaptiveAccentEnabled,
                activeProfileId = persisted.activeProfileId,
                customAccentHex = persisted.accentHex,
                highContrastEnabled = persisted.highContrastEnabled,
                uiDensity = persisted.uiDensity
            ) {
                val currentStartupError = startupError
                if (currentStartupError != null) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                "Atlas Core — Arranque seguro",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Se detectó un problema durante la inicialización, pero tus datos siguen protegidos.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            Text(
                                currentStartupError,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(20.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { vm.retryStartup() },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reintentar")
                                }
                                OutlinedButton(
                                    onClick = {
                                        val diag = vm.buildRedactedDiagnostics()
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Diagnóstico redactado")
                                            putExtra(Intent.EXTRA_TEXT, diag)
                                        }
                                        runCatching {
                                            context.startActivity(Intent.createChooser(share, "Exportar diagnóstico redactado"))
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Exportar")
                                }
                            }
                        }
                    }
                } else {
                    AtlasCoreScaffold(viewModel = vm)
                }
            }
        }
    }
}
