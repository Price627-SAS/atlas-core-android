package com.atlascore.android.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.model.AgentAutonomyMode
import com.atlascore.android.core.model.ContextualRule
import com.atlascore.android.core.model.OemSettingEntry
import com.atlascore.android.core.model.SessionBenchmark
import com.atlascore.android.core.model.StoreModuleSpec
import com.atlascore.android.core.model.V4ThemePalette
import android.os.Build
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.ui.theme.LocalAtlasColors
import com.atlascore.android.ui.theme.ThemeEngine
import com.atlascore.android.ui.theme.UiDensityScale

@Composable
fun ThemeSelectorCard(
    selectedPalette: V4ThemePalette?,
    useV4ExpressiveTheme: Boolean = true,
    themePreset: com.atlascore.android.core.model.ThemePreset = com.atlascore.android.core.model.ThemePreset.CARBON,
    activeCustomThemeId: String? = null,
    darkModeOverride: Boolean? = true,
    oledBlack: Boolean,
    adaptiveAccent: Boolean,
    highContrastEnabled: Boolean = false,
    uiDensity: String = "comfortable",
    uiScale: Float = 1.0f,
    launcherIconId: String = "default",
    isMaterialYouActive: Boolean = false,
    onSelectPalette: (V4ThemePalette) -> Unit,
    onSelectPreset: (com.atlascore.android.core.model.ThemePreset) -> Unit = {},
    onSetDarkModeOverride: (Boolean?) -> Unit = {},
    onToggleOled: (Boolean) -> Unit,
    onToggleAdaptive: (Boolean) -> Unit,
    onToggleHighContrast: (Boolean) -> Unit = {},
    onSelectDensity: (String) -> Unit = {},
    onChangeUiScale: (Float) -> Unit = {},
    onSelectLauncherIcon: (String) -> Unit = {},
    onRevertLauncherIcon: () -> Unit = {},
    onSelectMaterialYou: () -> Unit = {}
) {
    val ac = LocalAtlasColors.current
    var activeCategory by remember { mutableStateOf(com.atlascore.android.ui.theme.ThemeCategory.ALL) }
    val filteredThemes = remember(activeCategory) {
        com.atlascore.android.ui.theme.UnifiedThemeCatalog.filterByCategory(activeCategory)
    }
    val activeLauncherVariant = remember(launcherIconId) {
        com.atlascore.android.core.system.LauncherIconManager.resolveVariant(launcherIconId)
    }

    AtlasCard(modifier = Modifier.fillMaxWidth(), sculpted = true) {
        Text(
            "Apariencia y temas",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = ac.ink
        )
        Text(
            "Todos los temas reunidos en un solo lugar: Material You dinámico, Clásico plano, Monocromáticos, Adaptativos y AMOLED. Solo un tema permanece Activo.",
            style = MaterialTheme.typography.bodySmall,
            color = ac.inkMuted
        )

        // Live Interactive Theme Preview Stage
        Surface(
            shape = AtlasSculptedHeroShape,
            color = ac.surface2,
            border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(ac.accent.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AtlasMark(
                            sizeDp = 36.dp,
                            bgColor = ThemeEngine.parseHexColor(activeLauncherVariant.bgHex),
                            fgColor = ThemeEngine.parseHexColor(activeLauncherVariant.fgHex),
                            ringColor = ThemeEngine.parseHexColor(activeLauncherVariant.accentHex)
                        )
                        Column {
                            Text(
                                "Escenario en vivo",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ac.accent
                            )
                            Text(
                                "“Tipografía y contraste sincronizados.”",
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = ac.ink
                            )
                        }
                    }
                    AtlasPillLabel(
                        text = "${String.format(java.util.Locale.US, "%.2f", uiScale)}x",
                        color = ac.accent,
                        bgColor = ac.surface
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = AtlasSculptedButtonShape,
                        color = ac.accent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            AtlasExpressiveIcon(
                                kind = AtlasIconKind.DIAGNOSTIC,
                                sizeDp = 15.dp,
                                tint = ac.accentInk
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                "Botón activo",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = ac.accentInk
                            )
                        }
                    }
                    AtlasPillLabel(
                        text = activeLauncherVariant.label,
                        color = ac.ink,
                        bgColor = ac.surface
                    )
                }
            }
        }

        // Claro / Oscuro / Auto día-noche
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(null to "Auto", false to "Día", true to "Noche").forEach { (overrideVal, label) ->
                FilterChip(
                    selected = darkModeOverride == overrideVal,
                    onClick = { onSetDarkModeOverride(overrideVal) },
                    label = { Text(label, maxLines = 1) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ac.accentSoft,
                        selectedLabelColor = ac.accent,
                        containerColor = ac.surface2,
                        labelColor = ac.inkMuted
                    )
                )
            }
        }

        // Unified category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            com.atlascore.android.ui.theme.ThemeCategory.entries.forEach { cat ->
                FilterChip(
                    selected = activeCategory == cat,
                    onClick = { activeCategory = cat },
                    label = { Text(cat.label, maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ac.accentSoft,
                        selectedLabelColor = ac.accent,
                        containerColor = ac.surface2,
                        labelColor = ac.inkMuted
                    )
                )
            }
        }

        // Unified single list of themes (strictly one Active badge at any time)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            filteredThemes.forEach { entry ->
                val isSelected = if (entry.classicPreset == com.atlascore.android.core.model.ThemePreset.MATERIAL_YOU) {
                    isMaterialYouActive
                } else if (entry.v4Palette != null) {
                    useV4ExpressiveTheme && activeCustomThemeId == null && (selectedPalette == entry.v4Palette)
                } else {
                    !useV4ExpressiveTheme && activeCustomThemeId == null && themePreset == entry.classicPreset
                }
                val swatch = if (entry.classicPreset == com.atlascore.android.core.model.ThemePreset.MATERIAL_YOU) {
                    MaterialTheme.colorScheme.primary
                } else {
                    ThemeEngine.parseHexColor(entry.primaryHex)
                }
                val bgPreview = ThemeEngine.parseHexColor(entry.previewBgHex)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) ac.accentSoft else ac.surface2,
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) ac.accent else ac.border),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            when {
                                entry.classicPreset == com.atlascore.android.core.model.ThemePreset.MATERIAL_YOU -> onSelectMaterialYou()
                                entry.v4Palette != null -> onSelectPalette(entry.v4Palette)
                                entry.classicPreset != null -> onSelectPreset(entry.classicPreset)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(bgPreview),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                            )
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) ac.accent else ac.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                entry.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isSelected) {
                            AtlasPillLabel(text = "Activo", color = ac.accent, bgColor = ac.bg)
                        } else {
                            AtlasPillLabel(
                                text = entry.category.label,
                                color = ac.inkMuted,
                                bgColor = ac.surface
                            )
                        }
                    }
                }
            }
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(
                "Nota: Material You dinámico requiere Android 12+. En este equipo se usa la paleta base segura.",
                style = MaterialTheme.typography.labelSmall,
                color = ac.warn
            )
        }

        HorizontalDivider(color = ac.border)

        // Material You Switches
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Negro puro para ahorro", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Apaga píxeles negros en pantallas compatibles en modo oscuro.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            AtlasSwitch(checked = oledBlack, onCheckedChange = onToggleOled)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Alto contraste (WCAG AAA)", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Refuerza bordes y legibilidad de textos en todas las pantallas.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            AtlasSwitch(checked = highContrastEnabled, onCheckedChange = onToggleHighContrast)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text("Acento adaptativo por estado", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Verde=Ahorro · Cian=Equilibrado · Ámbar/Coral=Rendimiento o >41 °C.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            AtlasSwitch(checked = adaptiveAccent, onCheckedChange = onToggleAdaptive)
        }

        HorizontalDivider(color = ac.border)

        // Unified Escala de interfaz (replaces separate corner radius & font scale sliders)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Escala de interfaz", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ac.ink)
                Text(
                    "Ajusta de forma conjunta texto, bordes y espaciado (${String.format(java.util.Locale.US, "%.2f", uiScale)}x).",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.inkMuted
                )
            }
            TextButton(onClick = { onChangeUiScale(1.0f) }) {
                Text("1.00x", color = ac.accent, fontSize = 12.sp)
            }
        }
        androidx.compose.material3.Slider(
            value = uiScale.coerceIn(0.85f, 1.25f),
            onValueChange = onChangeUiScale,
            valueRange = 0.85f..1.25f,
            steps = 7,
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = ac.accent,
                activeTrackColor = ac.accent
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(0.85f to "Compacta", 1.0f to "Normal", 1.15f to "Amplia", 1.25f to "Máxima").forEach { (valScale, label) ->
                val close = kotlin.math.abs(uiScale - valScale) < 0.03f
                FilterChip(
                    selected = close,
                    onClick = { onChangeUiScale(valScale) },
                    label = { Text(label, maxLines = 1, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ac.accentSoft,
                        selectedLabelColor = ac.accent,
                        containerColor = ac.surface2,
                        labelColor = ac.inkMuted
                    )
                )
            }
        }

        HorizontalDivider(color = ac.border)

        // Launcher Icon variants (reversible to original)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Icono de Atlas Core", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ac.ink)
                Text(
                    "Cambia el icono en la pantalla de inicio y vuelve al original cuando quieras.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.inkMuted
                )
            }
            if (launcherIconId != com.atlascore.android.core.system.LauncherIconManager.DEFAULT_ICON_ID) {
                TextButton(onClick = onRevertLauncherIcon) {
                    Text("Original", color = ac.accent, fontSize = 12.sp)
                }
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            com.atlascore.android.core.system.LauncherIconManager.variants.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pair.forEach { variant ->
                        val active = launcherIconId == variant.id
                        Surface(
                            shape = AtlasSculptedCardShape,
                            color = if (active) ac.accentSoft else ac.surface2,
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) ac.accent else ac.border),
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onSelectLauncherIcon(variant.id) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    AtlasMark(
                                        sizeDp = 44.dp,
                                        bgColor = ThemeEngine.parseHexColor(variant.bgHex),
                                        fgColor = ThemeEngine.parseHexColor(variant.fgHex),
                                        ringColor = ThemeEngine.parseHexColor(variant.accentHex)
                                    )
                                    if (active) {
                                        AtlasPillLabel("Activo", color = ac.accent, bgColor = ac.bg)
                                    }
                                }
                                Text(
                                    variant.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) ac.accent else ac.ink,
                                    maxLines = 2
                                )
                                Text(
                                    variant.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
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
    revokedIds: Set<String> = emptySet(),
    revocationVerified: Boolean = false,
    catalogChecking: Boolean = false,
    onCheckUpdates: () -> Unit = {},
    onInstallToggle: (StoreModuleSpec, Boolean) -> Unit,
    isBeginner: Boolean = false
) {
    val ac = LocalAtlasColors.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todos") }
    var visibleLimit by remember { mutableIntStateOf(14) }
    var detailModule by remember { mutableStateOf<StoreModuleSpec?>(null) }
    var showTechInDetail by remember { mutableStateOf(false) }
    var pendingRiskEnable by remember { mutableStateOf<StoreModuleSpec?>(null) }

    val categories = remember { listOf("Todos") + DefaultModuleCatalog.STORE_CATEGORIES }
    val filtered = remember(modules, query, selectedCategory) {
        modules.filter { mod ->
            val catOk = selectedCategory == "Todos" || mod.category.equals(selectedCategory, ignoreCase = true)
            val textOk = query.isBlank() ||
                mod.title.contains(query, ignoreCase = true) ||
                mod.beginnerSummary.contains(query, ignoreCase = true) ||
                mod.description.contains(query, ignoreCase = true) ||
                mod.category.contains(query, ignoreCase = true) ||
                mod.tags.any { it.contains(query, ignoreCase = true) }
            catOk && textOk
        }
    }
    val visibleModules = remember(filtered, visibleLimit) { filtered.take(visibleLimit) }

    AtlasCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    if (isBeginner) "Catálogo de complementos" else "Tienda firmada ECDSA P-256 + SHA-256",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Text(
                    if (revocationVerified) "Lista de revocados verificada · ${modules.size} packs reales"
                    else "${modules.size} packs reales en 11 categorías",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (revocationVerified) ac.ok else ac.inkMuted
                )
            }
            OutlinedButton(
                enabled = !catalogChecking,
                shape = RoundedCornerShape(10.dp),
                onClick = onCheckUpdates
            ) {
                Text(if (catalogChecking) "Validando…" else "Validar", fontSize = 11.sp, color = ac.accent, maxLines = 1)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = {
                query = it
                visibleLimit = 18
            },
            label = { Text(if (isBeginner) "Buscar mejora (ej. batería, juegos, limpiar, brillo)" else "Buscar módulo o etiqueta…") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val countForCat = if (cat == "Todos") modules.size else modules.count { it.category.equals(cat, ignoreCase = true) }
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = {
                        selectedCategory = cat
                        visibleLimit = 18
                    },
                    label = { Text("$cat ($countForCat)", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ac.accentSoft,
                        selectedLabelColor = ac.accent,
                        containerColor = ac.surface2,
                        labelColor = ac.inkMuted
                    )
                )
            }
        }

        if (filtered.isEmpty()) {
            Text(
                "No hay complementos que coincidan con esa búsqueda.",
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
        } else {
            visibleModules.forEach { mod ->
                val installed = mod.id in installedIds
                val revoked = mod.id in revokedIds
                val summaryText = if (isBeginner) {
                    AntiJargon.humanizeForBeginners(mod.beginnerSummary.ifBlank { mod.description }, true)
                } else {
                    mod.description
                }
                HorizontalDivider(color = ac.border)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            showTechInDetail = !isBeginner
                            detailModule = mod
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${mod.title} · v${mod.version}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.ink
                            )
                            Text(
                                if (isBeginner) "${mod.category} · Riesgo: ${mod.riskLevel} · Toca para ver detalle"
                                else "${mod.category} · ${mod.requiredBridge} · sha256:${mod.sha256.take(10)}…",
                                fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (revoked) ac.danger else ac.inkMuted
                            )
                        }
                        if (revoked) {
                            AtlasPillLabel("Revocado", color = ac.danger, bgColor = ac.dangerSoft)
                        } else {
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                onClick = {
                                    if (!installed && !mod.riskLevel.equals("Seguro", ignoreCase = true)) {
                                        pendingRiskEnable = mod
                                    } else {
                                        onInstallToggle(mod, !installed)
                                    }
                                }
                            ) {
                                Text(
                                    if (installed) "Activo" else "Activar",
                                    color = if (installed) ac.ok else ac.accent,
                                    fontSize = 12.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Text(
                        summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (filtered.size > visibleModules.size) {
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { visibleLimit += 20 }
                ) {
                    Text("Ver más (${filtered.size - visibleModules.size} restantes)", color = ac.accent)
                }
            }
        }
    }

    detailModule?.let { mod ->
        val installed = mod.id in installedIds
        val revoked = mod.id in revokedIds
        val integrity = remember(mod) { DefaultModuleCatalog.verifyModuleIntegrity(mod) }
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { detailModule = null },
            title = { Text("${mod.title} (v${mod.version})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AtlasPillLabel(mod.category, color = ac.accent, bgColor = ac.accentSoft)
                        AtlasPillLabel("Riesgo: ${mod.riskLevel}", color = if (mod.riskLevel.equals("Seguro", true)) ac.ok else ac.warn, bgColor = ac.surface2)
                        if (revoked) AtlasPillLabel("Revocado", color = ac.danger, bgColor = ac.dangerSoft)
                    }
                    Text(
                        AntiJargon.humanizeForBeginners(mod.beginnerSummary.ifBlank { mod.description }, true),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ac.ink
                    )
                    Text(
                        "Reversible: ${if (mod.reversible) "Sí (guarda copia previa y puedes restaurar)" else "No"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ok
                    )
                    Text(
                        "Permiso o vía requerida: ${AntiJargon.humanizeForBeginners(mod.requiredBridge, isBeginner)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    if (mod.preconditions.isNotEmpty()) {
                        Text(
                            "Requisitos: ${AntiJargon.humanizeForBeginners(mod.preconditions.joinToString("; "), isBeginner)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                    }
                    TextButton(onClick = { showTechInDetail = !showTechInDetail }) {
                        Text(if (showTechInDetail) "Ocultar detalle técnico" else "Ver detalle técnico", color = ac.accent)
                    }
                    if (showTechInDetail) {
                        HorizontalDivider(color = ac.border)
                        if (mod.advancedDetail.isNotBlank()) {
                            Text(mod.advancedDetail, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                        }
                        Text(
                            "Integridad SHA-256: ${if (integrity.valid) "Verificada (${mod.sha256.take(16)}…)" else integrity.reason}",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (integrity.valid) ac.ok else ac.danger
                        )
                        if (mod.commands.isNotEmpty()) {
                            Text(
                                "Allowlist: ${mod.commands.joinToString(" | ")}",
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted
                            )
                        }
                        Text(
                            "Rollback: ${mod.rollbackStrategy}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                    }
                }
            },
            confirmButton = {
                if (!revoked) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = if (installed) ac.warn else ac.accent, contentColor = ac.accentInk),
                        onClick = {
                            detailModule = null
                            if (!installed && !mod.riskLevel.equals("Seguro", ignoreCase = true)) {
                                pendingRiskEnable = mod
                            } else {
                                onInstallToggle(mod, !installed)
                            }
                        }
                    ) {
                        Text(if (installed) "Desactivar y restaurar" else "Activar ahora")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { detailModule = null }) { Text("Cerrar", color = ac.inkMuted) }
            }
        )
    }

    pendingRiskEnable?.let { mod ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingRiskEnable = null },
            title = { Text("Confirmar activación (${mod.riskLevel})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(mod.title, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text(
                        AntiJargon.humanizeForBeginners(mod.beginnerSummary.ifBlank { mod.description }, true),
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Text(
                        "Antes de aplicar se guardará tu valor anterior para poder restaurarlo en cualquier momento.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.ok
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        pendingRiskEnable = null
                        onInstallToggle(mod, true)
                    }
                ) { Text("Confirmar y activar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRiskEnable = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}
