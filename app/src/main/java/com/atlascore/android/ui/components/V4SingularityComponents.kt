package com.atlascore.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.atlascore.android.core.model.AgentAutonomyMode
import com.atlascore.android.core.model.ContextualRule
import com.atlascore.android.core.model.OemSettingEntry
import com.atlascore.android.core.model.SessionBenchmark
import com.atlascore.android.core.model.StoreModuleSpec
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.ui.theme.LocalAtlasColors
import com.atlascore.android.ui.theme.ThemeEngine

@Composable
fun ThemeSelectorCard(
    selectedPalette: V4ThemePalette,
    oledBlack: Boolean,
    adaptiveAccent: Boolean,
    onSelectPalette: (V4ThemePalette) -> Unit,
    onToggleOled: (Boolean) -> Unit,
    onToggleAdaptive: (Boolean) -> Unit
) {
    val ac = LocalAtlasColors.current
    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Motor de temas Expressive (v4.0)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ac.ink
        )
        Text(
            "Elige una de las 4 paletas exclusivas, negro puro OLED y acento adaptativo por estado.",
            style = MaterialTheme.typography.bodySmall,
            color = ac.inkMuted
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            V4ThemePalette.entries.forEach { palette ->
                val isSelected = palette == selectedPalette
                val swatch = ThemeEngine.parseHexColor(palette.primaryHex)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) ac.accentSoft else ac.surface2,
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) ac.accent else ac.border),
                    modifier = Modifier.clickable { onSelectPalette(palette) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .clip(CircleShape)
                                .background(swatch)
                        )
                        Text(
                            palette.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) ac.accent else ac.ink,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = ac.border)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Negro puro OLED (#000000)", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Apaga píxeles en pantallas AMOLED/OLED en modo oscuro.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            Switch(checked = oledBlack, onCheckedChange = onToggleOled)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Acento adaptativo por estado", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Verde=Ahorro · Cian=Equilibrado · Ámbar/Coral=Apex o >41 °C.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            Switch(checked = adaptiveAccent, onCheckedChange = onToggleAdaptive)
        }
    }
}

@Composable
fun AgentAutonomyCard(
    mode: AgentAutonomyMode,
    onSelectMode: (AgentAutonomyMode) -> Unit
) {
    val ac = LocalAtlasColors.current
    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Autonomía del Agente IA",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ac.ink
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AgentAutonomyMode.entries.forEach { option ->
                val selected = option == mode
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMode(option) },
                    label = { Text(option.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ac.accentSoft,
                        selectedLabelColor = ac.accent,
                        containerColor = ac.surface2,
                        labelColor = ac.inkMuted
                    )
                )
            }
        }
        Text(mode.description, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
    }
}

@Composable
fun SessionBenchmarkCard(
    benchmarks: List<SessionBenchmark>
) {
    val ac = LocalAtlasColors.current
    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Benchmarks post-partida",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ac.ink
        )
        if (benchmarks.isEmpty()) {
            Text(
                "Aún no hay sesiones registradas. Al cerrar una partida se guardarán FPS promedio, 1% Low, pico térmico y consumo.",
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
        } else {
            val maxFps = benchmarks.maxOf { it.avgFps }.coerceAtLeast(60f)
            benchmarks.take(5).forEach { bench ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            bench.gameName,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            "${bench.avgFps} FPS · 1% ${bench.onePercentLowFps}",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.accent
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (bench.avgFps / maxFps).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape),
                        color = ac.accent,
                        trackColor = ac.surface2
                    )
                    Text(
                        "${bench.durationSec / 60} min · ${bench.startTempC}°→${bench.peakTempC}°C · Bat ${bench.batteryStartPct}%→${bench.batteryEndPct}% · ${bench.profileUsed}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
            }
        }
    }
}

@Composable
fun OemScannerCard(
    entries: List<OemSettingEntry>,
    scanning: Boolean,
    onScan: (String) -> Unit
) {
    val ac = LocalAtlasColors.current
    var query by remember { mutableStateOf("") }

    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Escáner OEM de ajustes ocultos",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ac.ink
        )
        Text(
            "Inspección read-only en system/secure/global filtrando game, touch, refresh, gpu, thermal, fps, charge y pass_through.",
            style = MaterialTheme.typography.bodySmall,
            color = ac.inkMuted
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Filtro opcional (ej. refresh, touch)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        Button(
            onClick = { onScan(query) },
            enabled = !scanning,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
        ) {
            Text(if (scanning) "Escaneando..." else "Escanear ajustes OEM")
        }
        if (entries.isNotEmpty()) {
            HorizontalDivider(color = ac.border)
            entries.take(12).forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${entry.namespace}:${entry.key}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.ink,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        entry.value,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.accent,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun ContextualAutomationCard(
    rules: List<ContextualRule>,
    onToggleRule: (String, Boolean) -> Unit
) {
    val ac = LocalAtlasColors.current
    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            "Automatización contextual",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = ac.ink
        )
        rules.forEach { rule ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(rule.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ac.ink)
                    Text(rule.note.ifBlank { rule.trigger.label }, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                Switch(checked = rule.enabled, onCheckedChange = { onToggleRule(rule.id, it) })
            }
        }
    }
}

@Composable
fun StoreModulesCatalogCard(
    modules: List<StoreModuleSpec>,
    installedIds: Set<String>,
    revokedIds: Set<String>,
    onInstallToggle: (StoreModuleSpec, Boolean) -> Unit,
    onRevoke: (String, Boolean) -> Unit
) {
    val ac = LocalAtlasColors.current
    var pendingInstall by remember { mutableStateOf<Pair<StoreModuleSpec, Boolean>?>(null) }
    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Tienda curada v4.0 (SHA-256)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
            AtlasPillLabel(text = "${modules.size} packs", color = ac.accent, bgColor = ac.accentSoft)
        }
        modules.forEach { mod ->
            val installed = mod.id in installedIds
            val revoked = mod.id in revokedIds
            HorizontalDivider(color = ac.border)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(mod.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("${mod.category} · sha256:${mod.sha256.take(10)}…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        enabled = !revoked,
                        onClick = { pendingInstall = mod to !installed }
                    ) {
                        Text(if (installed) "Retirar" else "Instalar", color = if (installed) ac.ok else ac.accent)
                    }
                    if (revoked) {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            onClick = { onRevoke(mod.id, false) }
                        ) { Text("Restaurar", color = ac.warn) }
                    } else {
                        TextButton(onClick = { onRevoke(mod.id, true) }) {
                            Text("Revocar", color = ac.warn)
                        }
                    }
                }
                Text(mod.description, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            }
        }
    }
    pendingInstall?.let { (module, install) ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingInstall = null },
            title = { Text(if (install) "Instalar módulo" else "Retirar módulo") },
            text = {
                Text(
                    if (install) "Se guardará «${module.title}» en la biblioteca local tras verificar su SHA-256. Esta acción no ejecuta comandos del sistema."
                    else "Se retirará «${module.title}» de la biblioteca instalada."
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        onInstallToggle(module, install)
                        pendingInstall = null
                    }
                ) { Text(if (install) "Confirmar instalación" else "Confirmar retirada") }
            },
            dismissButton = {
                TextButton(onClick = { pendingInstall = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}
