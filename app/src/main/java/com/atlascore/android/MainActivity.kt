package com.atlascore.android

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.atlascore.android.ui.AtlasCoreScaffold
import com.atlascore.android.ui.AtlasViewModel
import com.atlascore.android.ui.theme.AtlasTheme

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
            val useDark = persisted.darkModeOverride ?: persisted.themePreset.isDark

            LaunchedEffect(useDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDark) {
                        SystemBarStyle.dark(AndroidColor.parseColor("#0E1113"))
                    } else {
                        SystemBarStyle.light(AndroidColor.parseColor("#F4F6F3"), AndroidColor.parseColor("#141D18"))
                    },
                    navigationBarStyle = if (useDark) {
                        SystemBarStyle.dark(AndroidColor.parseColor("#161B1F"))
                    } else {
                        SystemBarStyle.light(AndroidColor.parseColor("#FFFFFF"), AndroidColor.parseColor("#141D18"))
                    }
                )
            }

            AtlasTheme(
                preset = persisted.themePreset,
                darkModeOverride = persisted.darkModeOverride,
                cornerRadiusDp = persisted.cornerRadiusDp,
                fontScale = persisted.fontScale
            ) {
                if (startupError != null) {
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
                                startupError ?: "",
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
