package com.atlascore.android.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.provider.Settings
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.BuildConfig
import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.DiagnosticCheckResult
import com.atlascore.android.core.model.DiagnosticCheckStatus
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.JournalActor
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.system.DnsProfileSpec
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.NetworkDnsProbe
import com.atlascore.android.core.system.UpdateCheckResult
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.ui.components.AgentAutonomyCard
import com.atlascore.android.ui.components.ApexFirewallAndHibernationCard
import com.atlascore.android.ui.components.ApexOverlayAndCrosshairCard
import com.atlascore.android.ui.components.ApexUltraSessionControlsCard
import com.atlascore.android.ui.components.AtlasCard
import com.atlascore.android.ui.components.AtlasMark
import com.atlascore.android.ui.components.AtlasMetricTile
import com.atlascore.android.ui.components.AtlasPillLabel
import com.atlascore.android.ui.components.ContextualAutomationCard
import com.atlascore.android.ui.components.FeatureCard
import com.atlascore.android.ui.components.FloatingNavBar
import com.atlascore.android.ui.components.FloatingNavItem
import com.atlascore.android.ui.components.HealthScoreRing
import com.atlascore.android.ui.components.OemScannerCard
import com.atlascore.android.ui.components.SessionBenchmarkCard
import com.atlascore.android.ui.components.ThemeSelectorCard
import com.atlascore.android.ui.components.ZeroTouchMasterCard
import com.atlascore.android.ui.components.isZeroTouchAccessibilityEnabled
import com.atlascore.android.ui.theme.LocalAtlasColors
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private enum class AtlasTab(val label: String, val icon: ImageVector) {
    INICIO("Inicio", Icons.Rounded.Home),
    JUEGOS("Juegos", Icons.Rounded.SportsEsports),
    HERRAMIENTAS("Herramientas", Icons.Rounded.Build),
    MODULOS("Módulos", Icons.Rounded.Extension),
    AUDITORIA("Auditoría", Icons.Rounded.VerifiedUser),
    DIARIO("Diario", Icons.Rounded.Lock),
    IA("IA", Icons.Rounded.AutoAwesome),
    SISTEMA("Sistema", Icons.Rounded.Settings),
    OPTIMIZAR("Optimizar", Icons.Rounded.Tune),
    LISTAS("Listas", Icons.Rounded.Shield)
}

private val PRIMARY_BOTTOM_TABS = listOf(
    AtlasTab.INICIO,
    AtlasTab.JUEGOS,
    AtlasTab.HERRAMIENTAS
)

private val CORE_HUB_TABS = setOf(
    AtlasTab.IA,
    AtlasTab.MODULOS,
    AtlasTab.SISTEMA,
    AtlasTab.DIARIO,
    AtlasTab.AUDITORIA,
    AtlasTab.OPTIMIZAR,
    AtlasTab.LISTAS
)

private val MORE_SHEET_TABS = listOf(
    AtlasTab.AUDITORIA to "Permisos y BOOT",
    AtlasTab.DIARIO to "AES-256-GCM y rollback",
    AtlasTab.IA to "Tendencias y chat local",
    AtlasTab.SISTEMA to "4 oscuros + 4 claros, QR y permisos",
    AtlasTab.OPTIMIZAR to "Animaciones y reglas",
    AtlasTab.LISTAS to "Lista blanca / negra"
)

private data class SearchableFeatureItem(
    val title: String,
    val description: String,
    val risk: RiskLevel,
    val targetTab: AtlasTab
)

private val GLOBAL_SEARCH_CATALOG = listOf(
    SearchableFeatureItem("Escalas de animación (3 claves)", "window, transition y animator via Shizuku", RiskLevel.SEGURO, AtlasTab.OPTIMIZAR),
    SearchableFeatureItem("Todo listo autónomo", "Diagnóstico + escala preferida idempotente", RiskLevel.SEGURO, AtlasTab.INICIO),
    SearchableFeatureItem("Perfiles (11 modos)", "Diario, Jugar, Ahorro, Privacidad, Rendimiento y más", RiskLevel.SEGURO, AtlasTab.INICIO),
    SearchableFeatureItem("Módulos declarativos (10)", "Contrato SHA-256 y sonda real de audio", RiskLevel.SEGURO, AtlasTab.MODULOS),
    SearchableFeatureItem("Escaneo Wi-Fi segundo plano", "wifi_scan_throttle_enabled", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Mostrar toques", "Indicador visual de pulsaciones", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Luz cálida", "night_display_activated", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Mantenimiento fstrim", "sm fstrim con guardas térmicas ≤38 °C", RiskLevel.AVANZADO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("GameManager / Juegos", "Modo rendimiento, estándar o ahorro por paquete", RiskLevel.NORMAL, AtlasTab.JUEGOS),
    SearchableFeatureItem("Compilación ART speed-profile", "cmd package compile -m speed-profile", RiskLevel.AVANZADO, AtlasTab.JUEGOS),
    SearchableFeatureItem("Benchmark CPU/IO real", "Medición local sin simulación", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Lilith", "Tu IA local: decide, explica y aprende en tu equipo", RiskLevel.SEGURO, AtlasTab.IA),
    SearchableFeatureItem("Automatización y reglas", "Disparadores con histéresis 120 s", RiskLevel.NORMAL, AtlasTab.OPTIMIZAR),
    SearchableFeatureItem("Lista blanca / negra", "Anti-inyección y doble confirmación", RiskLevel.RIESGO, AtlasTab.LISTAS),
    SearchableFeatureItem("Auditoría de permisos", "PackageManager + BOOT_COMPLETED", RiskLevel.SEGURO, AtlasTab.AUDITORIA),
    SearchableFeatureItem("Diario Keystore AES-256-GCM", "Cadena SHA-256 y rollback", RiskLevel.SEGURO, AtlasTab.DIARIO),
    SearchableFeatureItem("Temas día/noche y respaldo", "Carbon por defecto, Material You, PBKDF2, QR", RiskLevel.SEGURO, AtlasTab.SISTEMA)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtlasCoreScaffold(viewModel: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    var currentTab by remember { mutableStateOf(AtlasTab.INICIO) }
    var showSearch by remember { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showDiagnosticDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMsg by viewModel.statusMessage.collectAsState()
    val moreSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    val isMoreTabActive = currentTab !in PRIMARY_BOTTOM_TABS
    BackHandler(enabled = currentTab != AtlasTab.INICIO) {
        currentTab = AtlasTab.INICIO
    }

    Scaffold(
        containerColor = ac.bg,
        topBar = {
            Column(Modifier.background(ac.surface)) {
                TopAppBar(
                    windowInsets = TopAppBarDefaults.windowInsets,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = ac.surface,
                        titleContentColor = ac.ink
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            AtlasMark(sizeDp = 28.dp)
                            Column(Modifier.weight(1f, fill = false)) {
                                Text(
                                    text = "Atlas Core",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = ac.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME} · ${currentTab.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        Surface(
                            onClick = { showSearch = true },
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.border)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Search,
                                    contentDescription = "Buscar funciones",
                                    tint = ac.inkMuted,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Buscar",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ac.ink,
                                    maxLines = 1
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Button(
                            onClick = { viewModel.runTodoListo() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ac.accent,
                                contentColor = ac.accentInk
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            modifier = Modifier.padding(end = 8.dp)
                        ) {
                            Text(
                                text = "Todo listo",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                )
                HorizontalDivider(color = ac.border)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            val selectedNavId = when {
                currentTab == AtlasTab.INICIO -> "panel"
                currentTab == AtlasTab.JUEGOS -> "juegos"
                currentTab == AtlasTab.HERRAMIENTAS -> "herramientas"
                else -> "core"
            }
            FloatingNavBar(
                items = listOf(
                    FloatingNavItem("panel", "Panel", Icons.Rounded.Home),
                    FloatingNavItem("juegos", "Juegos", Icons.Rounded.SportsEsports),
                    FloatingNavItem("herramientas", "Herramientas", Icons.Rounded.Build),
                    FloatingNavItem("core", "Centro Core", Icons.Rounded.AutoAwesome)
                ),
                selectedId = selectedNavId,
                onSelect = { id ->
                    currentTab = when (id) {
                        "panel" -> AtlasTab.INICIO
                        "juegos" -> AtlasTab.JUEGOS
                        "herramientas" -> AtlasTab.HERRAMIENTAS
                        else -> if (currentTab in CORE_HUB_TABS) currentTab else AtlasTab.IA
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(ac.bg)
                .padding(padding)
        ) {
            if (currentTab in CORE_HUB_TABS) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        AtlasTab.IA to "Lilith",
                        AtlasTab.MODULOS to "Módulos",
                        AtlasTab.SISTEMA to "Sistema",
                        AtlasTab.DIARIO to "Diario",
                        AtlasTab.AUDITORIA to "Auditoría",
                        AtlasTab.LISTAS to "Listas"
                    ).forEach { (tab, label) ->
                        FilterChip(
                            selected = currentTab == tab,
                            onClick = { currentTab = tab },
                            label = { Text(label, maxLines = 1) },
                            colors = atlasChipColors()
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (currentTab) {
                AtlasTab.INICIO -> InicioScreen(
                    viewModel,
                    onNavigate = { currentTab = it },
                    onOpenDiagnostics = {
                        showDiagnosticDialog = true
                        viewModel.runSafeDiagnosticSuite()
                    }
                )
                AtlasTab.OPTIMIZAR -> OptimizarScreen(viewModel, onOpenJournal = { currentTab = AtlasTab.DIARIO })
                AtlasTab.JUEGOS -> JuegosScreen(viewModel, onOpenJournal = { currentTab = AtlasTab.DIARIO })
                AtlasTab.HERRAMIENTAS -> HerramientasScreen(
                    viewModel,
                    onOpenJournal = { currentTab = AtlasTab.DIARIO },
                    onOpenModules = { currentTab = AtlasTab.MODULOS }
                )
                AtlasTab.MODULOS -> ModulosCatalogScreen(viewModel)
                AtlasTab.IA -> IaScreen(viewModel)
                AtlasTab.LISTAS -> ModulosListasScreen(viewModel)
                AtlasTab.AUDITORIA -> AuditoriaScreen(viewModel)
                AtlasTab.DIARIO -> DiarioScreen(
                    viewModel,
                    onOpenDiagnostics = {
                        showDiagnosticDialog = true
                        viewModel.runSafeDiagnosticSuite()
                    }
                )
                AtlasTab.SISTEMA -> SistemaScreen(viewModel)
            }
            }
        }
    }

    if (showMoreSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = moreSheetState,
            containerColor = ac.surface,
            contentColor = ac.ink
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Más secciones",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    AtlasPillLabel("Atlas Core v${BuildConfig.VERSION_NAME}", color = ac.accent, bgColor = ac.accentSoft)
                }
                MORE_SHEET_TABS.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { (tab, subtitle) ->
                            val selected = currentTab == tab
                            AtlasCard(
                                modifier = Modifier.weight(1f),
                                highlighted = selected,
                                onClick = {
                                    currentTab = tab
                                    showMoreSheet = false
                                }
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    tint = if (selected) ac.accent else ac.inkMuted,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = tab.label,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ink,
                                    maxLines = 1
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (showSearch) {
        GlobalSearchDialog(
            onDismiss = { showSearch = false },
            onSelectTab = {
                currentTab = it
                showSearch = false
            }
        )
    }

    if (showDiagnosticDialog) {
        DiagnosticSuiteDialog(
            vm = viewModel,
            onDismiss = { showDiagnosticDialog = false }
        )
    }
}

@Composable
private fun AtlasBottomNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ac = LocalAtlasColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Box(
            modifier = Modifier
                .background(if (selected) ac.accentSoft else Color.Transparent, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ac.accent else ac.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) ac.accent else ac.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GlobalSearchDialog(
    onDismiss: () -> Unit,
    onSelectTab: (AtlasTab) -> Unit
) {
    val ac = LocalAtlasColors.current
    var query by remember { mutableStateOf("") }
    var selectedRisk by remember { mutableStateOf<RiskLevel?>(null) }
    val filtered = GLOBAL_SEARCH_CATALOG.filter { item ->
        val matchesText = query.isBlank() ||
            item.title.contains(query, ignoreCase = true) ||
            item.description.contains(query, ignoreCase = true)
        val matchesRisk = selectedRisk == null || item.risk == selectedRisk
        matchesText && matchesRisk
    }

    AlertDialog(
        containerColor = ac.surface,
        titleContentColor = ac.ink,
        textContentColor = ac.inkMuted,
        onDismissRequest = onDismiss,
        title = { Text("Buscar funciones") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Ej. animación, fstrim, juego, IA…") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedRisk == null,
                        onClick = { selectedRisk = null },
                        label = { Text("Todos") },
                        colors = atlasChipColors()
                    )
                    listOf(RiskLevel.SEGURO, RiskLevel.NORMAL, RiskLevel.AVANZADO, RiskLevel.RIESGO).forEach { r ->
                        FilterChip(
                            selected = selectedRisk == r,
                            onClick = { selectedRisk = r },
                            label = { Text(r.label) },
                            colors = atlasChipColors()
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(230.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered) { item ->
                        Surface(
                            onClick = { onSelectTab(item.targetTab) },
                            shape = RoundedCornerShape(12.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.border)
                        ) {
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                                Text(
                                    "${item.targetTab.label} · ${item.risk.label} · ${item.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ac.inkMuted
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = ac.accent) }
        }
    )
}

@Composable
private fun atlasChipColors() = FilterChipDefaults.filterChipColors(
    selectedContainerColor = LocalAtlasColors.current.accentSoft,
    selectedLabelColor = LocalAtlasColors.current.accent,
    containerColor = LocalAtlasColors.current.surface2,
    labelColor = LocalAtlasColors.current.inkMuted
)

@Composable
private fun InicioScreen(
    vm: AtlasViewModel,
    onNavigate: (AtlasTab) -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val sz by vm.shizukuStatus.collectAsState()
    val warnings by vm.startupWarnings.collectAsState()
    val journal by vm.journal.collectAsState()
    val context = LocalContext.current
    val dhizukuInstalled = remember(context) { isDhizukuInstalled(context) }
    var revealDns by remember { mutableStateOf(false) }
    var showAdbGuide by remember { mutableStateOf(false) }

    val report = remember(snap) { AtlasDefaults.calculateHealthReport(snap) }
    val dnsDisplay = if (revealDns) snap.privateDnsHost else DiagnosticSanitizer.maskPrivateDnsHost(snap.privateDnsHost)
    val canRevealDns = !DiagnosticSanitizer.isSystemDnsLabel(snap.privateDnsHost)

    val tempZoneColor = when {
        snap.tempCelsius >= 42f -> ac.danger
        snap.tempCelsius > 38f -> ac.warn
        else -> ac.ok
    }

    val ramPct = if (snap.ramTotalMb > 0) ((snap.ramUsedMb * 100) / snap.ramTotalMb).toInt() else 0
    val diskPct = if (snap.storageTotalGb > 0) ((snap.storageUsedGb * 100) / snap.storageTotalGb).toInt() else 0

    val novedades = remember {
        listOf(
            Triple("10 Módulos", "Contrato SHA-256 deduplicado", AtlasTab.MODULOS),
            Triple("Optimizar", "Escalas y reglas 120 s", AtlasTab.OPTIMIZAR),
            Triple("Tendencias IA", "Análisis local y votos", AtlasTab.IA),
            Triple("Deshacer todo", "Rollback en Diario", AtlasTab.DIARIO),
            Triple("HUD Juegos", "Temp, RAM y cronómetro", AtlasTab.JUEGOS),
            Triple("Sistema y temas", "Carbon, día/noche y QR", AtlasTab.SISTEMA)
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        // 1. Hero Salud card matching InicioView.tsx
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HealthScoreRing(score = report.score, sizeDp = 108.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Tu equipo, en su mejor punto.",
                            style = MaterialTheme.typography.labelLarge,
                            color = ac.accent
                        )
                        Text(
                            text = "Salud del equipo",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = ac.ink
                        )
                        Text(
                            text = report.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                    }
                }
                HorizontalDivider(color = ac.border)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { vm.runTodoListo() },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Todo listo", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { onNavigate(AtlasTab.DIARIO) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Ver diario (${journal.size})", color = ac.ink, maxLines = 1)
                    }
                }
                state.lastTodoListoMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = ac.accent)
                }
                OutlinedButton(
                    onClick = onOpenDiagnostics,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Prueba / Diagnóstico seguro (sin cambiar DNS ni perfil)", fontSize = 12.sp, color = ac.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 2. Deducciones explicadas
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Deducciones explicadas",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    AtlasPillLabel(
                        text = if (report.deductions.isEmpty()) "Sin penalizaciones" else "${report.deductions.size} activas",
                        color = if (report.deductions.isEmpty()) ac.ok else ac.warn,
                        bgColor = if (report.deductions.isEmpty()) ac.okSoft else ac.warnSoft
                    )
                }
                if (report.deductions.isEmpty()) {
                    Text(
                        "No hay alertas térmicas, de memoria, almacenamiento ni privilegios ahora mismo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                } else {
                    report.deductions.forEach { d ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(d.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = ac.ink)
                                Text(d.fixHint, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            AtlasPillLabel("${d.points} pts", color = ac.warn, bgColor = ac.warnSoft)
                        }
                    }
                }
            }
        }

        // 3. 2x2 Hardware Metrics Grid (100% real data)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AtlasMetricTile(
                        label = "Batería",
                        value = "${snap.batteryPct}%",
                        subtext = if (snap.charging) "Cargando" else "En descarga",
                        icon = if (snap.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        subtextColor = if (snap.batteryPct <= 20 && !snap.charging) ac.warn else ac.ok,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "Temperatura",
                        value = "${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C",
                        subtext = snap.thermalStatusLabel,
                        icon = Icons.Rounded.Thermostat,
                        subtextColor = tempZoneColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AtlasMetricTile(
                        label = "RAM · Disco",
                        value = "$ramPct% RAM",
                        subtext = "${snap.ramUsedMb}/${snap.ramTotalMb} MB · $diskPct% disco",
                        icon = Icons.Rounded.Memory,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "Red y DNS privado",
                        value = snap.networkTransport + if (snap.vpnActive) " · VPN" else "",
                        subtext = dnsDisplay,
                        icon = Icons.Rounded.Wifi,
                        modifier = Modifier.weight(1f),
                        action = if (canRevealDns) {
                            {
                                Text(
                                    text = if (revealDns) "Ocultar" else "Ver",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.accent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { revealDns = !revealDns }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else null
                    )
                }
            }
        }

        // Real Display & Animation readout strip
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Animaciones reales · ${snap.densityDpi} dpi · ${snap.refreshRateHz.toInt()} Hz",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = "Actualizar lectura",
                        tint = ac.accent,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { vm.refreshDevice() }
                    )
                }
                Text(
                    text = "w=${snap.windowAnimationScale}x · t=${snap.transitionAnimationScale}x · a=${snap.animatorDurationScale}x",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = ac.ink
                )
            }
        }

        if (warnings.isNotEmpty()) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Avisos de lectura segura", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = ac.warn)
                    warnings.forEach { w -> Text("• $w", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted) }
                }
            }
        }

        // 4. Privilegios y conexión (Shizuku / AxManager / Sin Shizuku + ADB inalámbrico)
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Privilegios y conexión",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val modes = listOf(
                        Triple("Shizuku", snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000, ac.accent),
                        Triple("AxManager", snap.privilegeMode == PrivilegeMode.AXMANAGER_UID2000, ac.accent),
                        Triple("Sin Shizuku", snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU, ac.warn)
                    )
                    modes.forEach { (label, active, color) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(if (active) ac.accentSoft else ac.surface2, RoundedCornerShape(10.dp))
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) color else ac.inkMuted,
                                maxLines = 1
                            )
                        }
                    }
                }
                Text(
                    "Binder: ${if (sz.binderAlive) "Activo" else "Detenido"} · API_V23: ${if (sz.permissionGranted) "UID ${sz.uid}" else "Pendiente"} · UserService: ${if (sz.userServiceBound) "AIDL OK" else "Standby"} · Shizuku: ${if (snap.shizukuInstalled) "Sí" else "No"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                val zeroTouchOn = state.apexConfig.zeroTouchEnabled && isZeroTouchAccessibilityEnabled(context)
                val hudOn = state.apexConfig.overlayEnabled || state.activeGameSession?.overlayActive == true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AtlasPillLabel(
                        text = if (zeroTouchOn) "Automatización: Activa" else "Automatización: Inactiva",
                        color = if (zeroTouchOn) ac.ok else ac.inkMuted,
                        bgColor = if (zeroTouchOn) ac.okSoft else ac.surface2
                    )
                    AtlasPillLabel(
                        text = if (hudOn) "HUD Flotante: Activo" else "HUD Flotante: Listo",
                        color = if (hudOn) ac.accent else ac.inkMuted,
                        bgColor = if (hudOn) ac.accentSoft else ac.surface2
                    )
                }
                if (sz.binderAlive && !sz.permissionGranted) {
                    Button(
                        onClick = { vm.requestShizukuAuthorization() },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Autorizar en Shizuku", fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api")))
                            }
                        }
                    ) { Text("Play Store", color = ac.ink, fontSize = 11.sp, maxLines = 1) }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases")))
                            }
                        }
                    ) { Text("GitHub", color = ac.ink, fontSize = 11.sp, maxLines = 1) }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Diagnóstico redactado")
                                putExtra(Intent.EXTRA_TEXT, vm.buildRedactedDiagnostics())
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(share, "Exportar diagnóstico redactado"))
                            }
                        }
                    ) { Text("Diagnóstico", color = ac.ink, fontSize = 11.sp, maxLines = 1) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showAdbGuide = !showAdbGuide }
                        .padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Guía ADB inalámbrico", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = ac.accent)
                    Icon(
                        if (showAdbGuide) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = ac.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (showAdbGuide) {
                    Text(
                        "1. Activa Opciones de desarrollador y Depuración inalámbrica.\n" +
                            "2. Abre Shizuku → Emparejamiento → introduce el código de 6 dígitos.\n" +
                            "3. Pulsa Iniciar en Shizuku y vuelve a Atlas Core para autorizar API_V23.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                }
                Text(
                    "Dhizuku: ${if (dhizukuInstalled) "detectado" else "no detectado"}; integración pendiente, no se usa para ejecutar comandos. Atlas usa Shizuku/AxManager y ofrece una guía para iniciar Shizuku por ADB inalámbrico.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.warn
                )
            }
        }

        // 5. Guardas térmicas (3 zonas)
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Guardas térmicas",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isNormal = snap.tempCelsius <= 38f
                    val isCaution = snap.tempCelsius > 38f && snap.tempCelsius < 42f
                    val isCritical = snap.tempCelsius >= 42f
                    listOf(
                        Triple("Normal", "≤38 °C", Triple(isNormal, ac.ok, ac.okSoft)),
                        Triple("Precaución", "39–41 °C", Triple(isCaution, ac.warn, ac.warnSoft)),
                        Triple("Crítico", "≥42 °C", Triple(isCritical, ac.danger, ac.dangerSoft))
                    ).forEach { (title, range, style) ->
                        val (active, fg, bg) = style
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) bg else ac.surface2,
                            border = BorderStroke(1.dp, if (active) fg else ac.border)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) fg else ac.inkMuted, maxLines = 1)
                                Text(range, fontSize = 11.sp, color = ac.inkMuted, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }
        }

        // 6. Perfiles para cada situación (2-column grid, 11 profiles)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Perfiles para cada situación",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                AtlasPillLabel("${AtlasDefaults.builtInProfiles.size} modos", color = ac.accent, bgColor = ac.accentSoft)
            }
        }
        items(AtlasDefaults.builtInProfiles.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { profile ->
                    val active = state.activeProfileId == profile.id
                    AtlasCard(
                        modifier = Modifier.weight(1f),
                        highlighted = active,
                        onClick = { vm.applyProfile(profile.id) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = profile.name,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            AtlasPillLabel(
                                text = if (active) "Activo" else "${profile.animationScale.value}x",
                                color = if (active) ac.accent else ac.inkMuted,
                                bgColor = if (active) ac.accentSoft else ac.surface2
                            )
                        }
                        Text(
                            text = profile.description,
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        if (state.savedExitAnimationScale != null) {
            item {
                OutlinedButton(
                    onClick = { vm.exitProfileAndRestore() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Salir de perfil y restaurar (${state.savedExitAnimationScale}x)", color = ac.accent)
                }
            }
        }

        // 7. Compatibilidad OEM honesta
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Compatibilidad OEM: ${vm.oemProfile.vendor} (${vm.oemProfile.skin})",
                    fontWeight = FontWeight.SemiBold,
                    style = MaterialTheme.typography.titleMedium,
                    color = ac.ink
                )
                Text("Shizuku: ${vm.oemProfile.shizukuStability}", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                Text("Límites honestos: ${vm.oemProfile.readOnlyCaveats}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text(vm.oemProfile.recommendedNote, style = MaterialTheme.typography.labelSmall, color = ac.accent)
            }
        }

        // 8. Novedades y accesos directos (2-column grid)
        item {
            Text(
                "Novedades y accesos directos",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
        }
        items(novedades.chunked(2)) { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { (title, desc, target) ->
                    AtlasCard(
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(target) }
                    ) {
                        Text(title, fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1)
                        Text(desc, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun OptimizarScreen(vm: AtlasViewModel, onOpenJournal: () -> Unit) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        item {
            val targetScale = AtlasDefaults.resolveTodoListoTarget(state)
            FeatureCard(
                id = "feat.anim_scales",
                title = "Escalas de animación (3 claves)",
                description = "Ejecuta settings put global sobre window, transition y animator_duration_scale (0.0x–1.0x) vía Shizuku y verifica con settings get global.",
                currentValue = "w=${snap.windowAnimationScale} · t=${snap.transitionAnimationScale} · a=${snap.animatorDurationScale}",
                normalParam = "1.0x (fábrica)",
                optimalParam = "${targetScale.value}x (tu selección)",
                risk = RiskLevel.SEGURO,
                requirement = "Shizuku UID 2000",
                verifiedLabel = if (kotlin.math.abs(snap.windowAnimationScale - snap.transitionAnimationScale) < 0.02f) "Coherente en 3 claves" else "Desalineado",
                checked = kotlin.math.abs(snap.windowAnimationScale - targetScale.floatValue) < 0.02f,
                isFavorite = "feat.anim_scales" in state.favoriteFeatureIds,
                onToggleFavorite = { vm.toggleFavorite("feat.anim_scales") },
                onToggle = { enable -> vm.applyAnimationScale(if (enable) targetScale else AnimationScale.X10) },
                onApply = { vm.applyAnimationScale(targetScale) },
                onRestore = { vm.applyAnimationScale(AnimationScale.X10) },
                onOpenJournal = onOpenJournal,
                enabled = canWrite,
                extraContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                        AnimationScale.entries.forEach { scale ->
                            val isSelected = kotlin.math.abs(snap.windowAnimationScale - scale.floatValue) < 0.02f
                            OutlinedButton(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
                                border = BorderStroke(1.dp, if (isSelected) ac.accent else ac.borderStrong),
                                onClick = { vm.applyAnimationScale(scale) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("${scale.value}x", fontSize = 11.sp, maxLines = 1, color = if (isSelected) ac.accent else ac.ink)
                            }
                        }
                    }
                }
            )
        }

        item {
            Text("Perfiles completos (restauración exacta)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
        }
        items(AtlasDefaults.builtInProfiles) { profile ->
            val active = state.activeProfileId == profile.id
            AtlasCard(
                modifier = Modifier.fillMaxWidth(),
                highlighted = active,
                onClick = { vm.applyProfile(profile.id) }
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("${profile.description} · Hz: ${profile.targetHzLabel}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                    AtlasPillLabel(
                        text = if (active) "Activo" else "${profile.animationScale.value}x",
                        color = if (active) ac.accent else ac.inkMuted,
                        bgColor = if (active) ac.accentSoft else ac.surface2
                    )
                }
            }
        }
        if (state.savedExitAnimationScale != null) {
            item {
                OutlinedButton(
                    onClick = { vm.exitProfileAndRestore() },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Salir de perfil y restaurar snapshot (${state.savedExitAnimationScale}x)", color = ac.accent)
                }
            }
        }

        item {
            HorizontalDivider(color = ac.border)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Automatización (histéresis 120 s)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (state.automationsPaused) "Pausa" else "Activa", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    Switch(
                        checked = !state.automationsPaused,
                        colors = atlasSwitchColors(),
                        onCheckedChange = { vm.toggleAutomationsPaused(!it) }
                    )
                }
            }
        }
        items(state.automationRules, key = { it.id }) { rule ->
            AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = rule.enabled) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(rule.name, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("${rule.trigger.label}: ${rule.threshold} → ${rule.actionSummary}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                    Switch(checked = rule.enabled, colors = atlasSwitchColors(), onCheckedChange = { vm.toggleAutomationRule(rule.id, it) })
                }
                TextButton(onClick = { vm.testAutomationRule(rule) }) { Text("Probar condición actual", color = ac.accent) }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun atlasSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = LocalAtlasColors.current.accentInk,
    checkedTrackColor = LocalAtlasColors.current.accent,
    uncheckedThumbColor = LocalAtlasColors.current.inkMuted,
    uncheckedTrackColor = LocalAtlasColors.current.surface2,
    uncheckedBorderColor = LocalAtlasColors.current.borderStrong
)

@Composable
private fun JuegosScreen(vm: AtlasViewModel, onOpenJournal: () -> Unit) {
    val ac = LocalAtlasColors.current
    val state by vm.persistedState.collectAsState()
    val snap by vm.snapshot.collectAsState()
    val apps by vm.auditedApps.collectAsState()
    val installedPkgs by vm.installedPackages.collectAsState()
    val gfxReport by vm.gameGfxReport.collectAsState()
    val antiConflict by vm.antiConflictWarning.collectAsState()
    val aotCompilingPkg by vm.aotCompilingPackage.collectAsState()
    var query by remember { mutableStateOf("") }
    var newGameName by remember { mutableStateOf("") }
    var newGamePkg by remember { mutableStateOf("") }
    var showCatalog by remember { mutableStateOf(false) }
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    val (installedGames, catalogNotInstalled) = remember(state.games, installedPkgs, query) {
        val filtered = state.games.filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
        }
        filtered.partition { it.packageName in installedPkgs }
    }
    val detectedGames = remember(apps, state.games, query) {
        val existingPkgs = state.games.map { it.packageName }.toSet()
        apps.filter {
            it.isLikelyGame &&
                it.packageName !in existingPkgs &&
                (query.isBlank() || it.label.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true))
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "games_benchmarks") {
            SessionBenchmarkCard(benchmarks = state.sessionBenchmarks)
        }
        item(key = "games_header") {
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Biblioteca y GameManager", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Visibilidad Android 11+: ${installedPkgs.size} paquetes leídos. Solo juegos instalados son accionables.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }
                IconButton(onClick = { vm.refreshDevice() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reescanear juegos", tint = ac.accent)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar juego o paquete") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        item(key = "games_zero_touch_master") {
            val szStatus by vm.shizukuStatus.collectAsState()
            ZeroTouchMasterCard(
                config = state.apexConfig,
                advancedMode = state.uxMode == UxMode.AVANZADO,
                userServiceBound = szStatus.userServiceBound,
                onToggleZeroTouch = { vm.toggleZeroTouchAutomation(it) },
                onOpenAccessibilitySettings = { vm.openAccessibilitySettings() }
            )
        }
        state.activeGameSession?.takeIf { it.active }?.let { session ->
            item(key = "games_active_session") {
                AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sesión activa: ${session.gameName ?: session.packageName}", fontWeight = FontWeight.SemiBold, color = ac.accent, modifier = Modifier.weight(1f))
                        AtlasPillLabel("Snapshot guardado", color = ac.ok, bgColor = ac.okSoft)
                    }
                    antiConflict?.let { warn ->
                        Text(warn, style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    }
                    Button(
                        enabled = canWrite,
                        onClick = { vm.endApexGameSessionRollback() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Terminar sesión y restaurar (DND + escalas + Apex)") }
                }
            }
        }
        item(key = "games_hud") {
            var hudRunning by remember { mutableStateOf(false) }
            var hudSeconds by remember { mutableIntStateOf(0) }
            LaunchedEffect(hudRunning) {
                while (hudRunning) {
                    kotlinx.coroutines.delay(1000L)
                    hudSeconds += 1
                }
            }
            AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = hudRunning) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("HUD real de sesión", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = ac.ink)
                    AtlasPillLabel("${hudSeconds / 60}:${"%02d".format(hudSeconds % 60)}", color = ac.accent, bgColor = ac.accentSoft)
                }
                Text(
                    "Temp: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat: ${snap.batteryPct}% · RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.ink
                )
                gfxReport?.let { gfx ->
                    Text(
                        "Jank/Frametime (${gfx.packageName}): ${gfx.summary}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.accent
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { hudRunning = !hudRunning },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                    ) { Text(if (hudRunning) "Pausar" else "Iniciar") }
                    TextButton(onClick = { hudRunning = false; hudSeconds = 0 }) { Text("Reiniciar", color = ac.inkMuted) }
                }
            }
        }
        item(key = "games_installed_title") {
            Text(
                "Instalados en este equipo (${installedGames.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
        }
        if (installedGames.isEmpty()) {
            item(key = "games_installed_empty") {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Ningún juego del catálogo está instalado actualmente. No se enviará ningún paquete ausente a GameManager.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                }
            }
        }
        items(installedGames, key = { "inst_${it.packageName}" }) { game ->
            FeatureCard(
                id = "feat.game_${game.packageName}",
                title = "${game.name} (${game.region})",
                description = "Paquete instalado: ${game.packageName}. GameManager (${game.mode}) · Intervention (${game.targetFps} FPS / ${game.renderScale}x) · ART speed-profile.",
                currentValue = "Modo: ${game.mode} · ${game.targetHzLabel} · ${game.targetFps} FPS",
                normalParam = "standard",
                optimalParam = "performance",
                risk = RiskLevel.NORMAL,
                requirement = "Shizuku UID 2000",
                verifiedLabel = if (canWrite) "Instalado · Listo" else "Instalado · Solo lectura",
                checked = game.gameMode == GameMode.PERFORMANCE,
                isFavorite = false,
                onToggleFavorite = {},
                onToggle = { vm.applyGameMode(game, if (it) GameMode.PERFORMANCE else GameMode.STANDARD) },
                onApply = { vm.applyGameMode(game, GameMode.PERFORMANCE) },
                onRestore = { vm.applyGameMode(game, GameMode.STANDARD) },
                onOpenJournal = onOpenJournal,
                enabled = canWrite,
                extraContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Perfil individual Apex Engine",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.accent
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(100 to "100%", 85 to "85%", 75 to "75%").forEach { (pct, label) ->
                                FilterChip(
                                    selected = game.resolutionPercent == pct,
                                    onClick = { vm.updateGameApexProfile(game.packageName, resolutionPercent = pct) },
                                    label = { Text("Res $label", fontSize = 10.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Auto", "60 Hz", "90 Hz", "120 Hz").forEach { hz ->
                                FilterChip(
                                    selected = game.targetHzLabel == hz,
                                    onClick = { vm.updateGameApexProfile(game.packageName, targetHzLabel = hz) },
                                    label = { Text(hz, fontSize = 10.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = game.autoOverlay,
                                onClick = { vm.updateGameApexProfile(game.packageName, autoOverlay = !game.autoOverlay) },
                                label = { Text("HUD Flotante", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = game.autoFirewall,
                                onClick = { vm.updateGameApexProfile(game.packageName, autoFirewall = !game.autoFirewall) },
                                label = { Text("Firewall VPN", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = game.useGameOverlay,
                                onClick = { vm.updateGameApexProfile(game.packageName, useGameOverlay = !game.useGameOverlay) },
                                label = { Text("Overlay 3D", fontSize = 10.sp) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyGameMode(game, GameMode.BATTERY) }) { Text("Ahorro (3)", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            OutlinedButton(enabled = canWrite && aotCompilingPkg != game.packageName, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1.3f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.compileGameAot(game, "speed-profile") }) {
                                Text(
                                    if (aotCompilingPkg == game.packageName) "Compilando..." else "Optimizar Código AOT",
                                    fontSize = 10.sp,
                                    color = ac.ink,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(0.9f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.inspectGameFrametime(game) }) { Text("Jank", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        }
                        if (aotCompilingPkg == game.packageName) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ac.accent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(enabled = canWrite && aotCompilingPkg != game.packageName, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.compileGameAot(game, "everything") }) { Text("AOT Full", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyGameIntervention(game, 90, "0.85") }) { Text("90 FPS · 0.85x", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            Button(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), colors = ButtonDefaults.buttonColors(containerColor = ac.accentSoft, contentColor = ac.accent), onClick = { vm.startApexGameSession(game) }) { Text("Sesión Apex", fontSize = 11.sp, maxLines = 1) }
                        }
                        Text(
                            "Game Overlay nativo (device_config) sin deformar UI + respaldo proporcional wm size/density." +
                                (game.aotCompiledMode?.let { " · AOT: $it" } ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                    }
                }
            )
        }
        if (detectedGames.isNotEmpty()) {
            item(key = "games_detected_title") {
                Text("Detectados en este dispositivo (CATEGORY_GAME)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
            }
            items(detectedGames, key = { "det_${it.packageName}" }) { app ->
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.SemiBold, color = ac.ink)
                            Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        }
                        OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.addCustomGame(app.label, app.packageName) }) {
                            Text("Añadir", color = ac.accent)
                        }
                    }
                }
            }
        }
        item(key = "games_add_custom") {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Agregar juego personalizado", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, color = ac.ink)
                Text("Se valida contra PackageManager/Shizuku: si no está instalado queda marcado como «No instalado».", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                OutlinedTextField(value = newGameName, onValueChange = { newGameName = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                OutlinedTextField(value = newGamePkg, onValueChange = { newGamePkg = it }, label = { Text("Paquete (com.estudio.juego)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Button(
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        vm.addCustomGame(newGameName, newGamePkg)
                        newGameName = ""; newGamePkg = ""
                    }
                ) { Text("Añadir y validar") }
            }
        }
        item(key = "games_catalog_toggle") {
            OutlinedButton(
                onClick = { showCatalog = !showCatalog },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "${if (showCatalog) "Ocultar" else "Ver"} catálogo no instalado (${catalogNotInstalled.size}) — desactivado",
                    color = ac.inkMuted
                )
            }
        }
        if (showCatalog) {
            items(catalogNotInstalled, key = { "cat_${it.packageName}" }) { game ->
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${game.name} (${game.region})", fontWeight = FontWeight.Medium, color = ac.inkMuted)
                            Text(game.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        }
                        AtlasPillLabel("No instalado", color = ac.inkMuted, bgColor = ac.surface2)
                    }
                }
            }
        }
        item(key = "games_spacer") { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun HerramientasScreen(
    vm: AtlasViewModel,
    onOpenJournal: () -> Unit,
    onOpenModules: () -> Unit
) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val bench by vm.benchmarkReport.collectAsState()
    val sensors by vm.sensors.collectAsState()
    val auditedApps by vm.auditedApps.collectAsState()
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(2.dp))
            Text("Herramientas del sistema", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = ac.ink)
        }

        item {
            ApexOverlayAndCrosshairCard(
                config = state.apexConfig,
                advancedMode = state.uxMode == UxMode.AVANZADO,
                onToggleOverlayDefault = { vm.setOverlayDefaultEnabled(it) },
                onLaunchTestOverlay = { vm.launchTestOverlay() },
                onStopOverlay = { vm.stopOverlayService() },
                onOpenOverlayPermission = { vm.openOverlayPermissionSettings() },
                onUpdateCrosshair = { enabled, style, colorHex, sizeDp ->
                    vm.updateCrosshairConfig(enabled, style, colorHex, sizeDp)
                },
                onUpdateOverlayStyle = { size, colorHex, opacity ->
                    vm.updateOverlayStyle(size, colorHex, opacity)
                },
                onToggleOledPixelShift = { vm.updateApexUltraFlags(oledPixelShiftEnabled = it) }
            )
        }

        item {
            ApexUltraSessionControlsCard(
                config = state.apexConfig,
                hasDndPolicyAccess = vm.hasNotificationPolicyAccess(),
                onToggleWifiLowLatency = { vm.updateApexUltraFlags(wifiLowLatencyEnabled = it) },
                onToggleDndPolicyInGame = { vm.updateApexUltraFlags(dndPolicyInGameEnabled = it) },
                onTogglePreferGameOverlay = { vm.updateApexUltraFlags(preferNativeGameOverlay = it) },
                onOpenDndPolicySettings = { vm.openNotificationPolicySettings() }
            )
        }

        item {
            val thermal = state.thermalGuardConfig
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Guardas térmicas configurables", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text(
                    "Protege con sensores reales: batería en °C y estado térmico agregado de Android (CPU/GPU no se exponen por separado en muchos equipos).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Estado térmico Android: ${thermal.systemWarnStatus} aviso / ${thermal.systemRollbackStatus} rollback · lectura actual ${snap.systemThermalStatus ?: "N/D"}", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                    Switch(checked = thermal.systemThermalGuardEnabled, onCheckedChange = {
                        vm.updateThermalGuardConfig(thermal.copy(systemThermalGuardEnabled = it))
                    })
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Guarda batería: límite ${thermal.batteryCriticalCelsius.toInt()} °C · lectura ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                    Switch(checked = thermal.batteryGuardEnabled, onCheckedChange = {
                        vm.updateThermalGuardConfig(thermal.copy(batteryGuardEnabled = it))
                    })
                }
                Text("Reintentar fstrim al enfriar: ≤${thermal.coolingResumeCelsius.toInt()} °C", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                Slider(
                    value = thermal.coolingResumeCelsius,
                    onValueChange = { vm.updateThermalGuardConfig(thermal.copy(coolingResumeCelsius = it)) },
                    valueRange = 34f..38f,
                    steps = 3
                )
                Text("Aviso batería: ${thermal.batteryCriticalCelsius.toInt()} °C", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                Slider(
                    value = thermal.batteryCriticalCelsius,
                    onValueChange = { vm.updateThermalGuardConfig(thermal.copy(batteryCriticalCelsius = it)) },
                    valueRange = 39f..45f,
                    steps = 5
                )
                Text("Los umbrales de escritura conservan el límite crítico fijo de seguridad aunque ajustes tus avisos.", style = MaterialTheme.typography.labelSmall, color = ac.warn)
            }
        }

        item {
            val oemEntries by vm.oemSettings.collectAsState()
            val oemScanning by vm.oemScanning.collectAsState()
            OemScannerCard(
                entries = oemEntries,
                scanning = oemScanning,
                onScan = { q -> vm.scanOemSettings(q) }
            )
        }

        item {
            ContextualAutomationCard(
                rules = state.contextualRules,
                onToggleRule = { id, enabled -> vm.toggleContextualRule(id, enabled) }
            )
        }

        item {
            ApexFirewallAndHibernationCard(
                config = state.apexConfig,
                auditedApps = auditedApps,
                canWriteShizuku = canWrite,
                onToggleFirewallPackage = { vm.toggleFirewallPackage(it) },
                onStartFirewallVpn = { vm.startLocalFirewallVpn() },
                onStopFirewallVpn = { vm.stopLocalFirewallVpn() },
                onToggleHibernationPackage = { vm.toggleHibernationPackage(it) },
                onFreeHibernationNow = { vm.freeHibernationAppsNow() }
            )
        }

        item {
            FeatureCard(
                id = "feat.wifi_throttle",
                title = "Limitación escaneo Wi-Fi",
                description = "Reduce el escaneo continuo en segundo plano para ahorrar batería.",
                currentValue = snap.wifiScanThrottleEnabled?.let { if (it) "Activado (1)" else "Desactivado (0)" } ?: "No expuesto",
                normalParam = "1 (activado)",
                optimalParam = "1 (activado)",
                risk = RiskLevel.SEGURO,
                requirement = "Shizuku UID 2000",
                verifiedLabel = "Reversible P-S-E-V-J",
                checked = snap.wifiScanThrottleEnabled == true,
                isFavorite = "feat.wifi_throttle" in state.favoriteFeatureIds,
                onToggleFavorite = { vm.toggleFavorite("feat.wifi_throttle") },
                onToggle = { enable ->
                    val v = if (enable) "1" else "0"
                    vm.executeValidatedFeatureCommand(
                        "feat.wifi_throttle", "Escaneo Wi-Fi → $v", "atlas.wifi_scan_throttle",
                        listOf("settings", "put", "global", "wifi_scan_throttle_enabled", v),
                        RiskLevel.SEGURO,
                        beforeArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        verifyArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        expectedOutput = v,
                        rollbackArgv = listOf("settings", "put", "global", "wifi_scan_throttle_enabled", if (enable) "0" else "1")
                    )
                },
                onApply = {
                    vm.executeValidatedFeatureCommand(
                        "feat.wifi_throttle", "Escaneo Wi-Fi → 1", "atlas.wifi_scan_throttle",
                        listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "1"),
                        RiskLevel.SEGURO,
                        beforeArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        verifyArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        expectedOutput = "1",
                        rollbackArgv = listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "0")
                    )
                },
                onRestore = {
                    vm.executeValidatedFeatureCommand(
                        "feat.wifi_throttle", "Restaurar escaneo Wi-Fi → 0", "atlas.wifi_scan_throttle",
                        listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "0"),
                        RiskLevel.SEGURO,
                        beforeArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        verifyArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        expectedOutput = "0",
                        rollbackArgv = listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "1")
                    )
                },
                onOpenJournal = onOpenJournal,
                enabled = canWrite
            )
        }

        item {
            FeatureCard(
                id = "feat.show_touches",
                title = "Mostrar toques",
                description = "Útil para grabar pruebas o diagnosticar respuesta táctil.",
                currentValue = snap.showTouchesEnabled?.let { if (it) "Activado (1)" else "Desactivado (0)" } ?: "No expuesto",
                normalParam = "0 (desactivado)",
                optimalParam = "0 (uso normal)",
                risk = RiskLevel.SEGURO,
                requirement = "Shizuku UID 2000",
                verifiedLabel = "Reversible P-S-E-V-J",
                checked = snap.showTouchesEnabled == true,
                isFavorite = "feat.show_touches" in state.favoriteFeatureIds,
                onToggleFavorite = { vm.toggleFavorite("feat.show_touches") },
                onToggle = { enable ->
                    val v = if (enable) "1" else "0"
                    vm.executeValidatedFeatureCommand(
                        "feat.show_touches", "Mostrar toques → $v", "atlas.display_density_aod",
                        listOf("settings", "put", "system", "show_touches", v),
                        RiskLevel.SEGURO,
                        verifyArgv = listOf("settings", "get", "system", "show_touches"),
                        expectedOutput = v,
                        rollbackArgv = listOf("settings", "put", "system", "show_touches", if (enable) "0" else "1")
                    )
                },
                onApply = {
                    vm.executeValidatedFeatureCommand(
                        "feat.show_touches", "Mostrar toques → 1", "atlas.display_density_aod",
                        listOf("settings", "put", "system", "show_touches", "1"), RiskLevel.SEGURO,
                        verifyArgv = listOf("settings", "get", "system", "show_touches"), expectedOutput = "1"
                    )
                },
                onRestore = {
                    vm.executeValidatedFeatureCommand(
                        "feat.show_touches", "Mostrar toques → 0", "atlas.display_density_aod",
                        listOf("settings", "put", "system", "show_touches", "0"), RiskLevel.SEGURO,
                        verifyArgv = listOf("settings", "get", "system", "show_touches"), expectedOutput = "0"
                    )
                },
                onOpenJournal = onOpenJournal,
                enabled = canWrite
            )
        }

        item {
            FeatureCard(
                id = "feat.night_display",
                title = "Luz cálida / descanso visual",
                description = "Activa night_display_activated en pantallas compatibles.",
                currentValue = snap.nightDisplayEnabled?.let { if (it) "Activa (1)" else "Inactiva (0)" } ?: "No expuesto",
                normalParam = "0 (inactiva)",
                optimalParam = "1 en noche",
                risk = RiskLevel.SEGURO,
                requirement = "Shizuku UID 2000",
                verifiedLabel = "Depende de soporte OEM",
                checked = snap.nightDisplayEnabled == true,
                isFavorite = false,
                onToggleFavorite = {},
                onToggle = { enable ->
                    val v = if (enable) "1" else "0"
                    vm.executeValidatedFeatureCommand(
                        "feat.night_display", "Luz cálida → $v", "atlas.display_density_aod",
                        listOf("settings", "put", "secure", "night_display_activated", v),
                        RiskLevel.SEGURO,
                        verifyArgv = listOf("settings", "get", "secure", "night_display_activated"),
                        expectedOutput = v
                    )
                },
                onApply = {
                    vm.executeValidatedFeatureCommand(
                        "feat.night_display", "Activar luz cálida", "atlas.display_density_aod",
                        listOf("settings", "put", "secure", "night_display_activated", "1"), RiskLevel.SEGURO
                    )
                },
                onRestore = {
                    vm.executeValidatedFeatureCommand(
                        "feat.night_display", "Desactivar luz cálida", "atlas.display_density_aod",
                        listOf("settings", "put", "secure", "night_display_activated", "0"), RiskLevel.SEGURO
                    )
                },
                onOpenJournal = onOpenJournal,
                enabled = canWrite
            )
        }

        item {
            FeatureCard(
                id = "feat.fstrim",
                title = "Mantenimiento TRIM (sm fstrim)",
                description = "Optimiza bloques libres de almacenamiento flash. Exige temp ≤38 °C y batería ≥30% o cargando.",
                currentValue = "Temp ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat ${snap.batteryPct}%",
                normalParam = "No ejecutado",
                optimalParam = "Periódico con guardas",
                risk = RiskLevel.AVANZADO,
                requirement = "Shizuku UID 2000 + guardas",
                verifiedLabel = "Protegido por ThermalGuard",
                checked = false,
                isFavorite = "feat.fstrim" in state.favoriteFeatureIds,
                onToggleFavorite = { vm.toggleFavorite("feat.fstrim") },
                onToggle = {},
                onApply = { vm.runFstrimWithRetry(autoScheduleOnHot = true) },
                extraContent = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (state.fstrimRetryWhenCool) "Reintento pendiente al enfriar (≤38 °C)" else "Reintentar automático al enfriar",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (state.fstrimRetryWhenCool) ac.warn else ac.inkMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = state.fstrimRetryWhenCool,
                            colors = atlasSwitchColors(),
                            onCheckedChange = { vm.setFstrimRetryWhenCool(it) }
                        )
                    }
                },
                onOpenJournal = onOpenJournal,
                onExplain = {
                    vm.explainFeaturePlain("Mantenimiento TRIM (sm fstrim)", RiskLevel.AVANZADO, "${snap.tempCelsius}°C · ${snap.batteryPct}%", "Automático Android", "Periódico ≤38 °C")
                },
                enabled = canWrite
            )
        }

        // v2.8: Verificación real (blur, Hz, SystemUI) + alternativas sin root y OEM/Honor
        item {
            val context = LocalContext.current
            val netProto by vm.networkProtocols.collectAsState()
            val lowLevel by vm.lowLevelReport.collectAsState()
            val dnsLat by vm.dnsLatenciesMs.collectAsState()
            var confirmWifiRestart by remember { mutableStateOf(false) }
            var confirmDataRestart by remember { mutableStateOf(false) }
            var confirmSystemUi by remember { mutableStateOf(false) }
            var pendingDns by remember { mutableStateOf<DnsProfileSpec?>(null) }

            val liveBlurLabel = when (snap.crossWindowBlurEnabled) {
                true -> "Blur real: ACTIVO"
                false -> "Blur real: DESACTIVADO"
                null -> "Blur real: no expuesto (Android <12 / OEM)"
            }
            val supportedHzText = if (snap.supportedRefreshRatesHz.isNotEmpty()) {
                "Panel: ${snap.supportedRefreshRatesHz.joinToString("/")} Hz"
            } else {
                "Panel: modos no expuestos"
            }

            val wmSize by vm.wmSizeSummary.collectAsState()
            val wmDensity by vm.wmDensitySummary.collectAsState()
            val antiConflict by vm.antiConflictWarning.collectAsState()
            var targetDpi by remember(snap.densityDpi) {
                mutableIntStateOf(snap.densityDpi.coerceIn(160, 640))
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Optimización extrema sin root (verificable)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                        AtlasPillLabel("v2.9 No-Root", color = ac.accent, bgColor = ac.accentSoft)
                    }
                    Text(
                        "Freezer: ${snap.cachedAppsFreezer ?: "no expuesto"} · Ahorro (low_power): ${snap.lowPowerEnabled?.let { if (it) "ON" else "OFF" } ?: "?"} · Resolución: ${wmSize ?: "No expuesta"}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.ink
                    )
                    antiConflict?.let { warn ->
                        Text(warn, style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyCachedAppsFreezer("enabled") }) { Text("Freezer ON", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyCachedAppsFreezer("device_default") }) { Text("Freezer Auto", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyFixedPerformanceMode(true) }) { Text("Perf Fijo", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.runTrimCaches() }) { Text("Limpiar caché", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.runBgDexoptJob() }) { Text("ART (90 s)", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyLowPowerMode(snap.lowPowerEnabled != true) }) { Text("Ahorro sys", fontSize = 11.sp, color = ac.inkMuted, maxLines = 1) }
                    }
                    Text(
                        "ART global puede tardar hasta 90 s o continuar en segundo plano por Android (déjalo en reposo cargando).",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                    Text("Resolución (independiente del DPI) · ${wmSize ?: "no expuesta"}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(75, 85, 100).forEach { percent ->
                            OutlinedButton(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                onClick = { vm.applyWmResolutionScale(percent) }
                            ) { Text(if (percent == 100) "Nativa" else "$percent%", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        }
                    }
                    Text("Densidad DPI (independiente) · ${wmDensity ?: "${snap.densityDpi} dpi"}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    Slider(
                        value = targetDpi.toFloat(),
                        onValueChange = { targetDpi = it.toInt() },
                        valueRange = 160f..640f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            onClick = { vm.applyWmDensity(targetDpi.toString()) }
                        ) { Text("Aplicar ${targetDpi} dpi", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            onClick = { vm.applyWmDensity("reset") }
                        ) { Text("DPI nativo", fontSize = 11.sp, color = ac.inkMuted, maxLines = 1) }
                    }
                    Button(
                        enabled = canWrite,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.warnSoft, contentColor = ac.warn),
                        onClick = { vm.activateEmergencyBankMode() }
                    ) { Text("Modo Banco / Emergencia", fontSize = 11.sp, maxLines = 1) }
                }
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Liberar, impulsar y restablecer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                        AtlasPillLabel("Verificado real", color = ac.accent, bgColor = ac.accentSoft)
                    }
                    Text(
                        "Nunca reporta OK solo por exit=0. Si Honor/MagicOS ignora blur, Hz o bloquea pkill, se muestra la causa real y una alternativa sin root.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Text(
                        "$liveBlurLabel · Activa: ${String.format(Locale.US, "%.1f", snap.refreshRateHz)} Hz · $supportedHzText",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.ink
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            onClick = { vm.freeBackgroundRam() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Liberar RAM", maxLines = 1) }
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            onClick = { vm.applyWindowBlur(disable = true) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Sin blur", color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            onClick = { vm.applyWindowBlur(disable = false) }
                        ) { Text("Blur", color = ac.inkMuted, maxLines = 1) }
                    }
                    Text(
                        "Requiere root si el compositor OEM ignora disable_window_blurs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(60, 90, 120).forEach { hz ->
                            val isSupported = snap.supportedRefreshRatesHz.isEmpty() || snap.supportedRefreshRatesHz.any { kotlin.math.abs(it - hz) <= 2 }
                            val isCurrent = kotlin.math.abs(snap.refreshRateHz - hz.toFloat()) <= 4f
                            OutlinedButton(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, if (isCurrent) ac.accent else ac.border),
                                onClick = { vm.applyRefreshRate(hz) }
                            ) {
                                Text(
                                    text = "$hz Hz",
                                    color = if (isCurrent) ac.accent else if (isSupported) ac.ink else ac.inkMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), onClick = { confirmWifiRestart = true }, modifier = Modifier.weight(1f)) {
                            Text("Reiniciar Wi-Fi", color = ac.warn, maxLines = 1)
                        }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), onClick = { confirmDataRestart = true }, modifier = Modifier.weight(1f)) {
                            Text("Reiniciar datos", color = ac.warn, maxLines = 1)
                        }
                    }
                    OutlinedButton(
                        enabled = canWrite,
                        shape = RoundedCornerShape(10.dp),
                        onClick = { confirmSystemUi = true },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Restablecer SystemUI (Requiere root en OEM)", color = ac.ink, maxLines = 1) }
                    val sysUiFallback by vm.systemUiFallbackRecommended.collectAsState()
                    if (sysUiFallback) {
                        Text(
                            "El sistema rechazó reiniciar SystemUI sin root. Usa estas alternativas seguras:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.warn
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (sysUiFallback) ac.accent else ac.border),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            onClick = { vm.collapseStatusBarShade() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Contraer cortina", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },
                            modifier = Modifier.weight(1f)
                        ) { Text("Accesibilidad", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                            onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) } },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pantalla", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                    }
                    Text(
                        "Nota honesta Hz/LTPO: en pantallas adaptativas el fabricante varía los Hz según la app aunque fijes peak_refresh_rate.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }

                // DNS por situación (10 perfiles) con latencia TCP real
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("DNS por situación (10 perfiles)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                            Text("Solo lectura si no hay Shizuku. Hostname redactado por defecto.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        }
                        OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.measureAllDnsLatencies() }) {
                            Text("Medir", color = ac.accent)
                        }
                    }
                    NetworkDnsProbe.dnsProfiles.forEach { profile ->
                        val active = state.selectedDnsProfileId == profile.id
                        val lat = dnsLat[profile.id]
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) ac.accentSoft else ac.surface2,
                            border = BorderStroke(1.dp, if (active) ac.accent else ac.border)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(profile.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                                    Text(
                                        "${profile.situation}${if (lat != null) " · ${lat} ms" else ""} — ${profile.plainDescription}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted
                                    )
                                }
                                TextButton(enabled = canWrite, onClick = { pendingDns = profile }) {
                                    Text(if (active) "Activo" else "Aplicar", color = ac.accent)
                                }
                            }
                        }
                    }
                }

                // Protocolos de red y Gobernadores CPU/GPU/zRAM (lectura honesta)
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Protocolos de red reales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Transporte: ${netProto.transport} · IPv4: ${if (netProto.ipv4List.isNotEmpty()) "Sí" else "No"} · IPv6: ${if (netProto.ipv6Present) "Sí" else "No"} · VPN: ${if (netProto.vpnActive) "Activa" else "No"}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("DNS DoT: ${netProto.privateDnsMode} · Servidores: ${netProto.dnsServersCount} · Medida: ${netProto.metered?.let { if (it) "Sí" else "No" } ?: "?"}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("Bluetooth: ${netProto.bluetoothEnabled?.let { if (it) "Encendido" else "Apagado" } ?: "No expuesto"} · NFC: ${if (netProto.nfcSupported) (if (netProto.nfcEnabled == true) "Encendido" else "Apagado") else "No disponible"}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }

                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Gobernadores CPU / GPU / zRAM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                        AtlasPillLabel("Requiere root", color = ac.warn, bgColor = ac.warnSoft)
                    }
                    Text("CPU0 governor: ${lowLevel.cpuGovernor}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                    Text("Frecuencias CPU0: ${lowLevel.cpuFreqRangeMhz}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("zRAM / Swap: ${lowLevel.zramStatus}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text(
                        "GPU: driver no expuesto por API estándar · ${lowLevel.hwuiBackend} · MemDisponible: ${lowLevel.memAvailableMb.takeIf { it > 0L }?.let { "$it MB" } ?: "no expuesta"}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Text("Gobernadores y frecuencias son lecturas CPU0; no se fuerza un modo de kernel. Escritura bloqueada por kernel/SELinux en UID 2000.", style = MaterialTheme.typography.labelSmall, color = ac.warn)
                }
            }

            if (confirmWifiRestart) {
                AlertDialog(
                    containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
                    onDismissRequest = { confirmWifiRestart = false },
                    title = { Text("Reiniciar Wi-Fi") },
                    text = { Text("Se desconectará Wi-Fi por ~1.2 segundos y volverá a encenderse mediante Shizuku.") },
                    confirmButton = { Button(colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), onClick = { confirmWifiRestart = false; vm.restartNetworkInterface("wifi") }) { Text("Confirmar") } },
                    dismissButton = { TextButton(onClick = { confirmWifiRestart = false }) { Text("Cancelar", color = ac.inkMuted) } }
                )
            }
            if (confirmDataRestart) {
                AlertDialog(
                    containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
                    onDismissRequest = { confirmDataRestart = false },
                    title = { Text("Reiniciar datos móviles") },
                    text = { Text("Se desconectarán los datos móviles por ~1.2 segundos y volverán a encenderse.") },
                    confirmButton = { Button(colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), onClick = { confirmDataRestart = false; vm.restartNetworkInterface("data") }) { Text("Confirmar") } },
                    dismissButton = { TextButton(onClick = { confirmDataRestart = false }) { Text("Cancelar", color = ac.inkMuted) } }
                )
            }
            if (confirmSystemUi) {
                AlertDialog(
                    containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
                    onDismissRequest = { confirmSystemUi = false },
                    title = { Text("Restablecer cortina y navegación") },
                    text = {
                        Text(
                            "Habrá un parpadeo breve de 1–3 s si el OEM lo permite. En Honor/MagicOS y HyperOS pkill suele devolver exit=1 (Requiere root). " +
                                "Alternativa segura sin root: «Contraer cortina» o Accesibilidad. ${vm.oemProfile.systemUiRestartNote}"
                        )
                    },
                    confirmButton = { Button(colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), onClick = { confirmSystemUi = false; vm.resetSystemUiAndNavigation() }) { Text("Intentar pkill") } },
                    dismissButton = {
                        Row {
                            TextButton(onClick = { confirmSystemUi = false; vm.collapseStatusBarShade() }) { Text("Contraer", color = ac.accent) }
                            TextButton(onClick = { confirmSystemUi = false }) { Text("Cancelar", color = ac.inkMuted) }
                        }
                    }
                )
            }
            pendingDns?.let { target ->
                val replacesPrivate = EffectVerifier.shouldConfirmPrivateDnsOverride(
                    currentModeRaw = null,
                    currentHostRaw = snap.privateDnsHost,
                    targetMode = target.mode
                )
                AlertDialog(
                    containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
                    onDismissRequest = { pendingDns = null },
                    title = { Text(if (replacesPrivate) "Atención: tienes DNS privado activo" else "Cambiar DNS privado") },
                    text = {
                        Text(
                            if (replacesPrivate) {
                                "Actualmente usas un DNS privado configurado. ¿Seguro que deseas cambiarlo a «${target.name}»? Atlas Core nunca desactiva tu DNS privado automáticamente; se guardará el valor previo para poder revertirlo."
                            } else {
                                "¿Aplicar el perfil «${target.name}»? Se guardará tu DNS anterior en el Diario cifrado para poder volver atrás."
                            }
                        )
                    },
                    confirmButton = {
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = if (replacesPrivate) ac.warn else ac.accent, contentColor = ac.accentInk),
                            onClick = {
                                vm.applyDnsProfile(target, confirmDisablePrivateDns = replacesPrivate)
                                pendingDns = null
                            }
                        ) { Text(if (replacesPrivate) "Sí, reemplazar DNS" else "Aplicar DNS") }
                    },
                    dismissButton = { TextButton(onClick = { pendingDns = null }) { Text("Cancelar", color = ac.inkMuted) } }
                )
            }
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Benchmark del dispositivo (medición real)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text(
                    bench?.summary ?: "Pulsa Ejecutar para medir rendimiento real en JVM y caché privada.",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Text(
                    "Interpretación: menos ms indica menor latencia en esta prueba local; compara solo en el mismo dispositivo y condiciones. No mide GPU ni representa una puntuación universal.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.inkMuted
                )
                Button(
                    onClick = { vm.runMicroBenchmark() },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                ) { Text("Ejecutar benchmark") }
                state.deviceBenchmarkHistory.firstOrNull()?.let { record ->
                    HorizontalDivider(color = ac.border)
                    Text(
                        "CPU ${record.cpuDurationMs} ms (${record.cpuScoreOpsPerSec} op/s) · I/O ${record.ioWriteReadMs} ms · red ${record.networkTcpLatencyMs?.let { "$it ms TCP" } ?: "No disponible"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ink
                    )
                    Text(
                        "Antes → después: batería ${record.before.batteryPct}% → ${record.after.batteryPct}% · " +
                            "temp ${String.format(Locale.US, "%.1f", record.before.tempCelsius)} → ${String.format(Locale.US, "%.1f", record.after.tempCelsius)} °C · " +
                            "RAM ${record.before.ramUsedMb} → ${record.after.ramUsedMb} MB · disco ${record.before.storageUsedGb} → ${record.after.storageUsedGb} GB",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                    Text(
                        "GPU: ${record.gpuStatus}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
            }
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Sensores hardware reales (${sensors.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                if (sensors.isEmpty()) {
                    Text("No expuestos por el dispositivo.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                } else {
                    sensors.groupBy { it.substringBefore(" · ") }.forEach { (category, categorySensors) ->
                        Text(category, style = MaterialTheme.typography.labelMedium, color = ac.ink)
                        categorySensors.forEach { sensor ->
                            Text(
                                "• ${sensor.substringAfter(" · ")}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = ac.inkMuted
                            )
                        }
                    }
                }
            }
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenModules) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Catálogo de módulos declarativos", fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("Consulta los 10 contratos SHA-256 deduplicados en la pestaña Módulos.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                    AtlasPillLabel("Abrir", color = ac.accent, bgColor = ac.accentSoft)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun IaScreen(vm: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    val state by vm.persistedState.collectAsState()
    val insight by vm.aiInsight.collectAsState()
    var input by remember { mutableStateOf("") }
    var apiKeyInput by remember { mutableStateOf("") }
    var pendingOnlinePrompt by remember { mutableStateOf<String?>(null) }
    var voiceReady by remember { mutableStateOf(false) }
    var voiceMessage by remember { mutableStateOf("Preparando voz del dispositivo…") }
    val speechOutput = remember(context) {
        AtlasSpeechOutput(context) { ready, message ->
            voiceReady = ready
            voiceMessage = message
        }
    }
    DisposableEffect(speechOutput) {
        onDispose { speechOutput.shutdown() }
    }
    val speechInput = remember(context) {
        AtlasSpeechInput(context, { input = it }, { voiceMessage = it })
    }
    DisposableEffect(speechInput) {
        onDispose { speechInput.shutdown() }
    }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) speechInput.start() else voiceMessage = "Permiso de micrófono denegado; el chat escrito sigue disponible."
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(2.dp))
            AgentAutonomyCard(
                mode = state.aiAutonomyMode,
                onSelectMode = { mode -> vm.setAgentAutonomyMode(mode) }
            )
        }
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Lilith · núcleo local neuronal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                insight?.let {
                    Text("Índice local: ${it.score}/100 · Perfil sugerido: «${it.recommendedProfileId}»", fontWeight = FontWeight.Medium, color = ac.accent)
                    Text(it.reason, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("Tendencias: ${it.trendSummary}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = ac.ink)
                    if (!it.heavyInferenceAllowed) {
                        Text("Guarda térmica: inferencia local pesada en pausa (>38 °C).", style = MaterialTheme.typography.bodySmall, color = ac.danger)
                    }
                    if (it.anomalyDetected) {
                        Text("Anomalía detectada: revisa temperatura, RAM, drenaje o disco.", style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.recordAiHelpfulVote(true) }) { Text("Esto ayudó", color = ac.ink) }
                    OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.recordAiHelpfulVote(false) }) { Text("No ayudó", color = ac.ink) }
                    TextButton(onClick = { vm.resetAiWeights() }) { Text("Reiniciar aprendizaje", color = ac.inkMuted) }
                }
                Text(if (state.uxMode == UxMode.AVANZADO) "Pesos locales: ${state.aiWeights.samplesSeen} muestras · +${state.aiWeights.helpfulVotes} / -${state.aiWeights.unhelpfulVotes}" else "Lilith ha aprendido de ${state.aiWeights.samplesSeen} situaciones en tu equipo.", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ac.inkMuted)
            }
        }

        item {
            Text("Nivel de autonomía", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiAutonomyLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = state.aiAutonomy == lvl,
                        onClick = { vm.setAiAutonomy(lvl) },
                        label = { Text(lvl.label) },
                        colors = atlasChipColors()
                    )
                }
            }
            Text(state.aiAutonomy.description, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Habla con Lilith", fontWeight = FontWeight.SemiBold, color = ac.ink)
                if (state.aiChatHistory.isEmpty()) {
                    Text("Prueba escribir: «optimiza», «perfil jugar», «ahorro batería», «temperatura» o «shizuku».", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                } else {
                    state.aiChatHistory.takeLast(8).forEach { msg ->
                        Text(
                            "${if (msg.role == "user") "Tú" else "Lilith"}: ${msg.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.role == "user") ac.ink else ac.accent
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Mensaje") },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        onClick = {
                            vm.sendAiChat(input)
                            input = ""
                        }
                    ) { Text("Enviar") }
                }
                OutlinedButton(
                    enabled = isOnDeviceSpeechAvailable(context),
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            speechInput.start()
                        } else {
                            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                ) { Text("Dictar sin conexión", color = ac.ink) }
                if (!isOnDeviceSpeechAvailable(context)) {
                    Text("El dispositivo no ofrece reconocimiento de voz local; escribe tu mensaje.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                val latestAssistantMessage = state.aiChatHistory.lastOrNull { it.role == "assistant" }?.text
                OutlinedButton(
                    enabled = voiceReady && !latestAssistantMessage.isNullOrBlank(),
                    onClick = {
                        latestAssistantMessage?.let { speechOutput.speak(it) }
                    }
                ) {
                    Text("Leer respuesta en voz alta", color = ac.ink)
                }
                Text(
                    "$voiceMessage La síntesis usa el motor TTS configurado en Android; revisa su política de privacidad.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.inkMuted
                )
            }
        }

        item {
            Text("Runtimes locales opcionales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
        }
        items(AtlasDefaults.optionalAiRuntimes) { rt ->
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("${rt.name} (${if (rt.installed) "Integrado" else "Opcional"})", fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text("${rt.sizeLabel} · ${rt.ramRequiredLabel} · Licencia: ${rt.license}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text(rt.sha256, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
        }
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Gemini online opcional · HTTPS", fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text("La clave se cifra en Android Keystore. Solo se envía el texto que confirmes; no se adjuntan métricas ni identificadores del teléfono. No incluyas información personal.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("Clave API Gemini") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        enabled = apiKeyInput.isNotBlank(),
                        onClick = {
                            vm.saveOnlineAiApiKey(apiKeyInput)
                            apiKeyInput = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                    ) { Text("Guardar cifrada") }
                    TextButton(
                        enabled = state.onlineAiConfig.apiKeyEnvelope != null,
                        onClick = { vm.clearOnlineAiApiKey() }
                    ) { Text("Eliminar clave", color = ac.inkMuted) }
                }
                Text(
                    if (state.onlineAiConfig.apiKeyEnvelope != null) "Clave guardada en Keystore." else "IA online desactivada: falta clave.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.inkMuted
                )
                OutlinedButton(
                    enabled = state.onlineAiConfig.apiKeyEnvelope != null && input.isNotBlank(),
                    onClick = { pendingOnlinePrompt = input.trim() }
                ) { Text("Enviar este texto a Gemini…", color = ac.ink) }
                Text("Se pedirá confirmación para cada envío. La IA local sigue disponible sin Internet.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    pendingOnlinePrompt?.let { prompt ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingOnlinePrompt = null },
            title = { Text("Confirmar envío a Gemini") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Este texto saldrá del dispositivo por HTTPS. No se enviarán lecturas del teléfono.")
                    Text("Texto exacto:", fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text(prompt, color = ac.ink)
                    Text("No envíes nombres, contraseñas, datos personales ni información sensible.")
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.sendOnlineAiChat(prompt)
                        input = ""
                        pendingOnlinePrompt = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                ) { Text("Enviar texto") }
            },
            dismissButton = {
                TextButton(onClick = { pendingOnlinePrompt = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}

private fun isOnDeviceSpeechAvailable(context: Context): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

private class AtlasSpeechInput(
    context: Context,
    private val onRecognized: (String) -> Unit,
    private val onStatus: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    fun start() {
        if (!isOnDeviceSpeechAvailable(appContext)) {
            onStatus("El reconocimiento local no está disponible en este dispositivo.")
            return
        }
        val activeRecognizer = recognizer ?: SpeechRecognizer
            .createOnDeviceSpeechRecognizer(appContext)
            .also { recognizer = it }
        activeRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onStatus("Escuchando con reconocimiento local…")
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() {
                onStatus("Procesando voz localmente…")
            }
            override fun onError(error: Int) {
                onStatus("No se reconoció la voz local (código $error).")
            }
            override fun onResults(results: Bundle?) {
                val recognized = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (recognized.isBlank()) onStatus("No se obtuvo texto; puedes escribirlo.")
                else {
                    onRecognized(recognized)
                    onStatus("Dictado local listo; revísalo antes de enviarlo.")
                }
            }
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        activeRecognizer.startListening(intent)
    }

    fun shutdown() {
        recognizer?.destroy()
        recognizer = null
    }
}

private class AtlasSpeechOutput(
    context: Context,
    private val onReady: (Boolean, String) -> Unit
) {
    private lateinit var engine: TextToSpeech

    init {
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
                onReady(false, "Voz no disponible.")
            } else {
                val language = engine.setLanguage(Locale("es", "MX"))
                val ready = language != TextToSpeech.LANG_MISSING_DATA &&
                    language != TextToSpeech.LANG_NOT_SUPPORTED
                onReady(ready, if (ready) "Voz lista." else "El motor no tiene voz es-MX instalada.")
            }
        }
    }

    fun speak(text: String) {
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "atlas-lilith-response")
        if (result == TextToSpeech.ERROR) onReady(false, "El motor de voz rechazó la lectura.")
    }

    fun shutdown() {
        engine.stop()
        engine.shutdown()
    }
}

@Composable
private fun ModulosListasScreen(vm: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    val state by vm.persistedState.collectAsState()
    val advancedMode = state.uxMode == UxMode.AVANZADO
    var subTab by remember { mutableIntStateOf(0) }
    var pendingUnlock by remember { mutableStateOf<BlacklistEntry?>(null) }
    var confirmChecked by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (subTab == 0) {
                Button(onClick = { subTab = 0 }, colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text("Lista blanca") }
                OutlinedButton(onClick = { subTab = 1 }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text("Lista negra", color = ac.ink) }
            } else {
                OutlinedButton(onClick = { subTab = 0 }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text("Lista blanca", color = ac.ink) }
                Button(onClick = { subTab = 1 }, colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text("Lista negra") }
            }
        }

        if (subTab == 0) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Lista blanca: solo permite comandos conocidos con parámetros validados; no se ejecutan comandos personalizados.", color = ac.ink)
                        Text(
                            if (advancedMode) "En modo Avanzado puedes consultar los comandos y activar o desactivar reglas."
                            else "Cambia a modo Avanzado para consultar o cambiar reglas de comandos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                        if (advancedMode) {
                            OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.restoreFactoryAllowlist() }) {
                                Text("Restaurar reglas de fábrica", color = ac.ink)
                            }
                        }
                    }
                }
                items(state.allowlist, key = { it.id }) { rule ->
                    AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = rule.enabled) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rule.description, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text(
                                    if (advancedMode) "${rule.risk.label} · ${rule.prefix} ${rule.subcommand}".trim()
                                    else "${rule.risk.label} · ${if (rule.enabled) "Activa" else "Inactiva"}",
                                    fontFamily = if (advancedMode) FontFamily.Monospace else FontFamily.Default,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted
                                )
                            }
                            if (advancedMode) {
                                Switch(checked = rule.enabled, colors = atlasSwitchColors(), onCheckedChange = { vm.toggleAllowlistRule(rule.id, it) })
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        } else {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(state.blacklist, key = { it.id }) { entry ->
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.target, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text(entry.reason, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                            }
                            if (entry.protected) {
                                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = {
                                    confirmChecked = false
                                    pendingUnlock = entry
                                }) { Text("Desbloquear", color = ac.warn) }
                            } else {
                                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.protectBlacklistEntry(entry.id) }) { Text("Proteger", color = ac.accent) }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(20.dp)) }
            }
        }
    }

    pendingUnlock?.let { target ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingUnlock = null },
            title = { Text("Doble confirmación (Riesgo)") },
            text = {
                Column {
                    Text("Desbloquear «${target.target}» queda registrado en el estado local.", color = ac.ink)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmChecked, onCheckedChange = { confirmChecked = it })
                        Text("Entiendo el riesgo y deseo desbloquearlo.", color = ac.ink)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmChecked,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        vm.unlockBlacklistEntry(target)
                        pendingUnlock = null
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlock = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}

@Composable
private fun AuditoriaScreen(vm: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    val apps by vm.auditedApps.collectAsState()
    val snap by vm.snapshot.collectAsState()
    val dozeWl by vm.dozeWhitelist.collectAsState()
    var filter by remember { mutableStateOf("") }
    var appSourceFilter by remember { mutableStateOf("Todas") }
    var sensitivePermissionsOnly by remember { mutableStateOf(false) }
    var startupOnly by remember { mutableStateOf(false) }
    var visibleCount by remember { mutableIntStateOf(18) }
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
    val filtered = remember(apps, filter, appSourceFilter, sensitivePermissionsOnly, startupOnly) {
        apps.filter {
            (filter.isBlank() || it.label.contains(filter, ignoreCase = true) || it.packageName.contains(filter, ignoreCase = true)) &&
                (appSourceFilter == "Todas" || (appSourceFilter == "Sistema") == it.isSystem) &&
                (!sensitivePermissionsOnly || it.requestedDangerousCount > 0) &&
                (!startupOnly || it.hasBootCompleted)
        }
    }
    val pageItems = remember(filtered, visibleCount) { filtered.take(visibleCount) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "audit_header") {
            Spacer(Modifier.height(4.dp))
            Text("Apps y permisos reales", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = ac.ink)
            Text("Mostrando ${pageItems.size} de ${filtered.size} apps. Standby = limitar uso en reposo (se verifica antes y después); AppOps = fondo; Doze+ = excepción batería; Congelar = pausar app.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it; visibleCount = 18 },
                label = { Text("Filtrar app o paquete") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Todas", "Usuario", "Sistema").forEach { source ->
                    FilterChip(
                        selected = appSourceFilter == source,
                        onClick = { appSourceFilter = source; visibleCount = 18 },
                        label = { Text(source) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = sensitivePermissionsOnly,
                    onClick = { sensitivePermissionsOnly = !sensitivePermissionsOnly; visibleCount = 18 },
                    label = { Text("Permisos sensibles") }
                )
                FilterChip(
                    selected = startupOnly,
                    onClick = { startupOnly = !startupOnly; visibleCount = 18 },
                    label = { Text("Permiso de inicio") }
                )
            }
            Text("El permiso RECEIVE_BOOT_COMPLETED es declarativo; no prueba un inicio automático efectivo.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
        }
        items(pageItems, key = { it.packageName }) { app ->
            val canAct = canWrite && !app.criticalExcluded
            val isWhitelisted = app.packageName in dozeWl
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(app.label, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                    if (app.isLikelyGame) AtlasPillLabel("Juego", color = ac.accent, bgColor = ac.accentSoft)
                    if (isWhitelisted) AtlasPillLabel("Doze+", color = ac.warn, bgColor = ac.warnSoft)
                    if (app.criticalExcluded) AtlasPillLabel("Protegida", color = ac.ok, bgColor = ac.okSoft)
                }
                Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text(
                    "Permisos sensibles: ${app.requestedDangerousCount} · Declara RECEIVE_BOOT_COMPLETED: ${if (app.hasBootCompleted) "Sí" else "No"}" +
                        if (app.criticalExcluded) " · Excluida por seguridad" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                if (app.hasBootCompleted) {
                    Text(
                        "El permiso declarado no confirma que Android u otro servicio vaya a iniciar la app.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                if (!app.criticalExcluded) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.applyAppStandbyBucket(app.packageName, "rare") }
                        ) { Text("Standby", fontSize = 10.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.applyAppBgRestriction(app.packageName, allow = false) }
                        ) { Text("AppOps", fontSize = 10.sp, color = ac.warn, maxLines = 1) }
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.toggleDozeWhitelist(app.packageName, whitelist = !isWhitelisted) }
                        ) { Text(if (isWhitelisted) "-Doze" else "+Doze", fontSize = 10.sp, color = ac.accent, maxLines = 1) }
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.toggleAppFrozen(app.packageName, freeze = true) }
                        ) { Text("Congelar", fontSize = 10.sp, color = ac.danger, maxLines = 1) }
                    }
                }
            }
        }
        if (filtered.size > pageItems.size) {
            item(key = "audit_load_more") {
                OutlinedButton(
                    onClick = { visibleCount += 18 },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cargar más (${filtered.size - pageItems.size} restantes)", color = ac.accent)
                }
            }
        }
        item(key = "audit_spacer") { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun DiarioScreen(
    vm: AtlasViewModel,
    onOpenDiagnostics: () -> Unit
) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    val entries by vm.journal.collectAsState()
    var decryptedPreview by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var journalQuery by remember { mutableStateOf("") }
    var actorFilter by remember { mutableStateOf<JournalActor?>(null) }
    var statusFilter by remember { mutableStateOf("Todos") }
    val filteredEntries = remember(entries, journalQuery, actorFilter, statusFilter) {
        entries.filter { entry ->
            (journalQuery.isBlank() ||
                entry.action.contains(journalQuery, ignoreCase = true) ||
                entry.moduleId.contains(journalQuery, ignoreCase = true) ||
                entry.command.contains(journalQuery, ignoreCase = true)) &&
                (actorFilter == null || entry.actor == actorFilter) &&
                (statusFilter == "Todos" ||
                    (statusFilter == "Correctos") == entry.status.name.contains("OK"))
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Diario de cambios", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Historial cifrado AES-256-GCM para revisar o revertir ajustes.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.verifyJournalIntegrity() }) { Text("Verificar", color = ac.accent) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.undoLastChange() }, modifier = Modifier.weight(1f)) { Text("Deshacer último", color = ac.ink, maxLines = 1, fontSize = 12.sp) }
                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.undoAllChanges() }, modifier = Modifier.weight(1f)) { Text("Deshacer todo", color = ac.ink, maxLines = 1, fontSize = 12.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.55f)),
                    onClick = onOpenDiagnostics,
                    modifier = Modifier.weight(1f)
                ) { Text("Prueba / Diagnóstico", color = ac.accent, maxLines = 1, fontSize = 12.sp) }
                OutlinedButton(
                    enabled = entries.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (entries.isNotEmpty()) ac.danger.copy(alpha = 0.6f) else ac.border),
                    onClick = { showClearDialog = true },
                    modifier = Modifier.weight(1f)
                ) { Text("Limpiar diario", color = if (entries.isNotEmpty()) ac.danger else ac.inkMuted, maxLines = 1, fontSize = 12.sp) }
            }
            OutlinedTextField(
                value = journalQuery,
                onValueChange = { journalQuery = it },
                label = { Text("Buscar acción, módulo o comando") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = actorFilter == null, onClick = { actorFilter = null }, label = { Text("Todos") })
                FilterChip(selected = actorFilter == JournalActor.USER, onClick = { actorFilter = JournalActor.USER }, label = { Text("Usuario") })
                FilterChip(selected = actorFilter == JournalActor.SYSTEM, onClick = { actorFilter = JournalActor.SYSTEM }, label = { Text("Sistema") })
                FilterChip(selected = actorFilter == JournalActor.UNKNOWN, onClick = { actorFilter = JournalActor.UNKNOWN }, label = { Text("Sin origen") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Todos", "Correctos", "Fallidos").forEach { status ->
                    FilterChip(selected = statusFilter == status, onClick = { statusFilter = status }, label = { Text(status) })
                }
            }
            decryptedPreview?.let {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.accent)
                }
            }
        }

        if (entries.isEmpty()) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Sin registros en el diario. Cuando apliques un ajuste, aquí verás qué cambió antes y después.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ac.inkMuted
                    )
                }
            }
        } else if (filteredEntries.isEmpty()) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("No hay entradas que coincidan con los filtros.", color = ac.inkMuted)
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { entry ->
                var expanded by remember(entry.id) { mutableStateOf(false) }
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("#${entry.seq} · ${entry.risk.label} · ${entry.actor.label}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        val isOk = entry.status.name.contains("OK")
                        AtlasPillLabel(entry.status.name, color = if (isOk) ac.ok else ac.danger, bgColor = if (isOk) ac.okSoft else ac.dangerSoft)
                    }
                    Text(entry.action, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Antes: ${entry.beforeValue ?: "-"} · Después: ${entry.afterValue ?: "-"}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "Ocultar detalles" else "Ver detalles", color = ac.accent)
                    }
                    if (expanded) {
                        Text(entry.command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        if (entry.diagnosticDetail.isNotBlank()) {
                            Text(
                                "Resultado / causa: ${entry.diagnosticDetail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entry.status.name.contains("OK")) ac.accent else ac.danger
                            )
                        }
                        entry.steps.forEach { st ->
                            Text("• [${st.phase}:${st.status}] ${st.detail}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        }
                        Text("SHA-256: ${entry.hash.take(24)}…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { decryptedPreview = vm.decryptJournalPayload(entry) }) { Text("Descifrar", color = ac.accent) }
                        if (entry.reversible && !entry.rolledBack) {
                            TextButton(onClick = { vm.rollbackEntry(entry) }) { Text("Revertir", color = ac.warn) }
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showClearDialog) {
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { showClearDialog = false },
            title = { Text("Limpiar diario") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Se borrarán SOLO los ${entries.size} registros del historial. NO se borra tu snapshot de ajustes, perfiles, clave de cifrado (Keystore) ni una sesión de juego activa.",
                        color = ac.ink
                    )
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Diario redactado v${BuildConfig.VERSION_NAME}")
                                putExtra(Intent.EXTRA_TEXT, vm.exportJournalRedacted())
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Exportar diario antes de limpiar")) }
                        }
                    ) { Text("Exportar antes (redactado, opcional)", color = ac.accent) }
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        vm.clearAll()
                        decryptedPreview = null
                        showClearDialog = false
                    }
                ) { Text("Sí, limpiar registros") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}

@Composable
private fun DiagnosticSuiteDialog(
    vm: AtlasViewModel,
    onDismiss: () -> Unit
) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    val results by vm.diagnosticResults.collectAsState()
    val running by vm.diagnosticRunning.collectAsState()

    AlertDialog(
        containerColor = ac.surface,
        titleContentColor = ac.ink,
        textContentColor = ac.inkMuted,
        onDismissRequest = onDismiss,
        title = { Text("Prueba / Diagnóstico seguro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Valida funciones seguras en solo lectura (antes/después y causa exacta). No cambia tu DNS ni perfil, ni ejecuta acciones de Riesgo sin confirmar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                if (running) {
                    Text("Ejecutando comprobaciones seguras…", style = MaterialTheme.typography.bodyMedium, color = ac.accent)
                } else {
                    LazyColumn(
                        modifier = Modifier.height(290.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(results, key = { it.id }) { item ->
                            val (fg, bg) = when (item.status) {
                                DiagnosticCheckStatus.OK -> ac.ok to ac.okSoft
                                DiagnosticCheckStatus.WARN -> ac.warn to ac.warnSoft
                                DiagnosticCheckStatus.FAIL -> ac.danger to ac.dangerSoft
                                DiagnosticCheckStatus.READ_ONLY -> ac.accent to ac.accentSoft
                                DiagnosticCheckStatus.SKIPPED_RISK -> ac.warn to ac.warnSoft
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ac.surface2,
                                border = BorderStroke(1.dp, ac.border)
                            ) {
                                Column(
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(item.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall, color = ac.ink, modifier = Modifier.weight(1f))
                                        AtlasPillLabel(item.status.label, color = fg, bgColor = bg)
                                    }
                                    Text(item.plainDescription, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                    Text("Antes: ${item.beforeValue} · Después: ${item.afterValue}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.ink)
                                    Text(item.detail, style = MaterialTheme.typography.labelSmall, color = fg)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    enabled = !running,
                    onClick = {
                        val shareCsv = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Paridad Web/APK v${BuildConfig.VERSION_NAME}")
                            putExtra(Intent.EXTRA_TEXT, vm.exportParityMatrixCsv())
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareCsv, "Exportar paridad CSV")) }
                    }
                ) { Text("Paridad CSV", color = ac.ink, maxLines = 1) }
                Button(
                    enabled = !running && results.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Reporte de Diagnóstico + Paridad v${BuildConfig.VERSION_NAME}")
                            putExtra(Intent.EXTRA_TEXT, vm.exportDiagnosticSuiteReport())
                        }
                        runCatching { context.startActivity(Intent.createChooser(share, "Exportar reporte redactado")) }
                    }
                ) { Text("Exportar reporte", maxLines = 1) }
            }
        },
        dismissButton = {
            Row {
                TextButton(enabled = !running, onClick = { vm.runSafeDiagnosticSuite() }) { Text("Repetir", color = ac.accent) }
                TextButton(onClick = onDismiss) { Text("Cerrar", color = ac.inkMuted) }
            }
        }
    )
}

@Composable
private fun SistemaScreen(vm: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    val state by vm.persistedState.collectAsState()
    val updateResult by vm.updateCheckResult.collectAsState()
    val checkingUpdates by vm.checkingUpdates.collectAsState()
    val context = LocalContext.current
    val uiPrefs = remember(context) { context.getSharedPreferences("atlas_ui_prefs", Context.MODE_PRIVATE) }
    var parityExpanded by remember { mutableStateOf(uiPrefs.getBoolean("parity_expanded", false)) }
    var privacyExpanded by remember { mutableStateOf(uiPrefs.getBoolean("privacy_expanded", false)) }
    val allParity = remember { vm.allParityRows() }
    var themeName by remember { mutableStateOf("") }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            ThemeSelectorCard(
                selectedPalette = state.v4Palette,
                oledBlack = state.oledBlackEnabled,
                adaptiveAccent = state.adaptiveAccentEnabled,
                onSelectPalette = { palette -> vm.setV4Palette(palette) },
                onToggleOled = { enabled -> vm.setOledBlack(enabled) },
                onToggleAdaptive = { enabled -> vm.setAdaptiveAccent(enabled) }
            )
            Spacer(Modifier.height(6.dp))
            Text("Temas Material 3 Expressive (4 oscuros + 4 claros)", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = ac.ink)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = state.uxMode == UxMode.PRINCIPIANTE, onClick = { vm.setUxMode(UxMode.PRINCIPIANTE) }, label = { Text("Principiante") }, colors = atlasChipColors())
                FilterChip(selected = state.uxMode == UxMode.AVANZADO, onClick = { vm.setUxMode(UxMode.AVANZADO) }, label = { Text("Avanzado") }, colors = atlasChipColors())
                FilterChip(selected = state.languageCode == "es", onClick = { vm.setLanguage("es") }, label = { Text("Español latino") }, colors = atlasChipColors())
                FilterChip(selected = state.languageCode == "en", onClick = { vm.setLanguage("en") }, label = { Text("EN") }, colors = atlasChipColors())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = state.darkModeOverride == null, onClick = { vm.setDarkModeOverride(null) }, label = { Text("Auto tema") }, colors = atlasChipColors())
                FilterChip(selected = state.darkModeOverride == false, onClick = { vm.setDarkModeOverride(false) }, label = { Text("Día") }, colors = atlasChipColors())
                FilterChip(selected = state.darkModeOverride == true, onClick = { vm.setDarkModeOverride(true) }, label = { Text("Noche") }, colors = atlasChipColors())
            }
            Text("Radio de esquinas: ${state.cornerRadiusDp} dp", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            Slider(
                value = state.cornerRadiusDp.toFloat(),
                onValueChange = { vm.setCornerRadius(it.toInt()) },
                valueRange = 6f..28f,
                colors = SliderDefaults.colors(thumbColor = ac.accent, activeTrackColor = ac.accent)
            )
            Text("Escala de fuente: ${String.format(Locale.US, "%.2f", state.fontScale)}x", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            Slider(
                value = state.fontScale,
                onValueChange = { vm.setFontScale(it) },
                valueRange = 0.85f..1.3f,
                colors = SliderDefaults.colors(thumbColor = ac.accent, activeTrackColor = ac.accent)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = themeName, onValueChange = { themeName = it }, label = { Text("Guardar tema propio") }, modifier = Modifier.weight(1f), singleLine = true)
                Button(
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = { vm.saveCustomTheme(themeName); themeName = "" }
                ) { Text("Guardar") }
            }
        }

        items(ThemePreset.entries) { preset ->
            val selected = state.themePreset == preset
            AtlasCard(
                modifier = Modifier.fillMaxWidth(),
                highlighted = selected,
                onClick = { vm.setTheme(preset) }
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(preset.displayName, fontWeight = FontWeight.Medium, color = ac.ink)
                    AtlasPillLabel(
                        text = if (selected) "Activo" else if (preset.isDark) "Oscuro" else "Claro",
                        color = if (selected) ac.accent else ac.inkMuted,
                        bgColor = if (selected) ac.accentSoft else ac.surface2
                    )
                }
            }
        }
        if (state.customThemes.isNotEmpty()) {
            item { Text("Temas propios guardados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink) }
            items(state.customThemes, key = { it.id }) { custom ->
                AtlasCard(modifier = Modifier.fillMaxWidth(), onClick = { vm.applyCustomTheme(custom) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(custom.name, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("${custom.basePreset.displayName} · ${custom.cornerRadiusDp}dp", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            Text("Canales, respaldo y modo seguro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UpdateChannel.entries.forEach { ch ->
                    FilterChip(selected = state.updateChannel == ch, onClick = { vm.setUpdateChannel(ch) }, label = { Text(ch.label) }, colors = atlasChipColors())
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Modo seguro (oculta y bloquea módulos experimentales)", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted, modifier = Modifier.weight(1f))
                Switch(checked = state.safeModeEnabled, colors = atlasSwitchColors(), onCheckedChange = { vm.setSafeMode(it) })
            }
            var backupPwd by remember { mutableStateOf("") }
            var importRaw by remember { mutableStateOf("") }
            var previewSummary by remember { mutableStateOf<String?>(null) }
            var verifiedRestoreJson by remember { mutableStateOf<String?>(null) }
            var backupShareMessage by remember { mutableStateOf<String?>(null) }
            var qrPayloadText by remember { mutableStateOf("") }
            var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var qrShareMessage by remember { mutableStateOf<String?>(null) }
            val qrScannerLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
                result.contents?.let { contents ->
                    qrPayloadText = contents
                    if (vm.importThemeQrPayload(contents)) qrPayloadText = ""
                }
            }

            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Presupuesto de rendimiento en vivo", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text(vm.getMemoryBudgetSummary(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            }
            Text("No se crean copias automáticas: exporta el respaldo manualmente y guárdalo en un lugar seguro.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            OutlinedTextField(
                value = backupPwd,
                onValueChange = {
                    backupPwd = it
                    verifiedRestoreJson = null
                    previewSummary = null
                },
                label = { Text("Contraseña respaldo AES-GCM (opcional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedButton(
                shape = RoundedCornerShape(10.dp),
                onClick = {
                    try {
                        val backup = vm.exportEncryptedBackup(backupPwd)
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "application/json"
                            putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Respaldo v${BuildConfig.VERSION_NAME}")
                            putExtra(Intent.EXTRA_TEXT, backup)
                        }
                        context.startActivity(Intent.createChooser(share, "Exportar respaldo"))
                        backupShareMessage = "Respaldo preparado para compartir."
                    } catch (error: Exception) {
                        backupShareMessage = "No se pudo crear el respaldo: ${error.message ?: error.javaClass.simpleName}"
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (backupPwd.isBlank()) "Exportar respaldo JSON" else "Exportar respaldo cifrado AES-256-GCM", color = ac.accent)
            }
            backupShareMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted) }
            OutlinedTextField(
                value = importRaw,
                onValueChange = {
                    importRaw = it
                    verifiedRestoreJson = null
                    previewSummary = null
                },
                label = { Text("Pegar respaldo para vista previa") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 3
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = {
                    val p = vm.previewBackup(importRaw, backupPwd)
                    previewSummary = p.summary
                    verifiedRestoreJson = if (p.valid) p.payloadJson else null
                }) { Text("Vista previa", color = ac.ink) }
                Button(
                    enabled = verifiedRestoreJson != null,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        verifiedRestoreJson?.let { vm.restoreFromBackupJson(it) }
                        previewSummary = null; verifiedRestoreJson = null; importRaw = ""
                    }
                ) { Text("Restaurar") }
            }
            previewSummary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = ac.accent) }

            HorizontalDivider(Modifier.padding(vertical = 4.dp), color = ac.border)
            Text("Tema propio por código QR", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
            OutlinedTextField(value = qrPayloadText, onValueChange = { qrPayloadText = it }, label = { Text("atlascore-theme://v1/…") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        qrPayloadText = vm.exportActiveThemeQrPayload()
                        qrBitmap = createThemeQrBitmap(qrPayloadText)
                        qrShareMessage = null
                    }
                ) { Text("Generar QR", color = ac.ink) }
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    onClick = {
                        qrScannerLauncher.launch(
                            ScanOptions()
                                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                .setPrompt("Escanea un tema Atlas Core")
                                .setBeepEnabled(false)
                                .setOrientationLocked(true)
                        )
                    }
                ) { Text("Escanear cámara", color = ac.ink) }
                Button(
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = { if (vm.importThemeQrPayload(qrPayloadText)) qrPayloadText = "" }
                ) { Text("Importar QR") }
            }
            qrBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Código QR del tema para compartir",
                    modifier = Modifier.size(220.dp)
                )
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        try {
                            val directory = File(context.cacheDir, "atlas_qr")
                            if (!directory.exists() && !directory.mkdirs()) {
                                throw java.io.IOException("No se pudo crear el directorio QR temporal.")
                            }
                            if (!directory.isDirectory) {
                                throw java.io.IOException("La ruta temporal del QR no es un directorio.")
                            }
                            val legacyFiles = directory.listFiles()
                                ?: throw java.io.IOException("No se pudo inspeccionar la caché temporal de QR.")
                            legacyFiles.filter { it.isFile && Regex("""theme-\d+\.png""").matches(it.name) }
                                .forEach { oldFile ->
                                    if (!oldFile.delete()) {
                                        throw java.io.IOException("No se pudo retirar un QR temporal anterior.")
                                    }
                                }
                            val file = File(directory, "theme.png")
                            FileOutputStream(file).use { output ->
                                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                                    throw java.io.IOException("No se pudo codificar la imagen QR.")
                                }
                            }
                            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "image/png"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                clipData = ClipData.newUri(context.contentResolver, "Atlas Core theme QR", uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(share, "Compartir tema QR"))
                            qrShareMessage = "Imagen QR preparada para compartir."
                        } catch (error: Exception) {
                            qrShareMessage = "No se pudo compartir el QR: ${error.message ?: error.javaClass.simpleName}"
                        }
                    }
                ) { Text("Compartir imagen QR", color = ac.accent) }
            }
            qrShareMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted) }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            val hw = vm.hardwareCompat
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Compatibilidad universal (API 29–36 / ABI / OEM)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text("Este equipo: Android ${hw.androidRelease} (API ${hw.apiLevel}) · ABI ${hw.primaryAbi} · ${hw.cpuCores} núcleos", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                Text("SoC: ${hw.socHint} · GPU: ${hw.gpuFamily} (${hw.gpuRendererHint})", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text("ABIs soportadas (APK universal): ${hw.supportedAbis.joinToString(", ").ifEmpty { "arm64-v8a / armeabi-v7a / x86_64" }}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                Text("${hw.vulkanVersionHint} · OEM: ${hw.oem.vendor} (${hw.oem.skin})", style = MaterialTheme.typography.labelSmall, color = ac.accent)
                HorizontalDivider(color = ac.border)
                OemCompatibility.knownCompatMatrix.forEach { (oemName, note) ->
                    Text("• $oemName: $note", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            val snap by vm.snapshot.collectAsState()
            val sz by vm.shizukuStatus.collectAsState()
            val adbCmd = remember(context) { vm.getAdbWriteSecureCommand() }
            var copiedAdb by remember { mutableStateOf(false) }

            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Permisos avanzados y AxManager",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasPillLabel(
                        text = if (snap.hasWriteSecureSettings) "WSS OK" else "WSS pendiente",
                        color = if (snap.hasWriteSecureSettings) ac.ok else ac.warn,
                        bgColor = if (snap.hasWriteSecureSettings) ac.okSoft else ac.warnSoft
                    )
                }
                Text(
                    "WRITE_SECURE_SETTINGS: ${if (snap.hasWriteSecureSettings) "Concedido (fallback sin binder para escalas/ajustes)." else "Pendiente. Concédelo en 1 toque vía Shizuku o con ADB."}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Button(
                    enabled = sz.binderAlive && sz.permissionGranted && !snap.hasWriteSecureSettings,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = { vm.grantWriteSecureSettingsViaShizuku() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (snap.hasWriteSecureSettings) "WRITE_SECURE_SETTINGS ya concedido"
                        else "Conceder vía Shizuku (1 toque)",
                        maxLines = 1
                    )
                }
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ac.surface2,
                    border = BorderStroke(1.dp, ac.border)
                ) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Comando ADB manual:", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        Text(adbCmd, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.ink)
                        TextButton(onClick = {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("ADB WRITE_SECURE_SETTINGS", adbCmd))
                                copiedAdb = true
                            }
                        }) {
                            Text(if (copiedAdb) "Copiado al portapapeles" else "Copiar comando ADB", color = ac.accent)
                        }
                    }
                }
                HorizontalDivider(color = ac.border)
                Text(
                    "AxManager (frb.axeron.manager): ${if (snap.axManagerInstalled) "Instalado" else "No instalado"} · Estado honesto: requiere su propio enlace binder; Atlas Core usa Shizuku API 13.x como puente UID 2000 verificado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Accesibilidad", color = ac.ink, maxLines = 1) }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Ajustes pantalla", color = ac.ink, maxLines = 1) }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Actualizaciones (GitHub Releases)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text(
                    "Consulta explícitamente Price627-SAS/atlas-core-android sin descargar ni instalar APKs en silencio. Versión actual: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Button(
                    enabled = !checkingUpdates,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = { vm.checkForUpdates() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (checkingUpdates) "Consultando GitHub…" else "Comprobar actualizaciones", maxLines = 1)
                }
                when (val res = updateResult) {
                    is UpdateCheckResult.UpToDate -> Text(
                        "Al día: estás en v${res.currentVersion} (última publicada: v${res.latestVersion}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ok
                    )
                    is UpdateCheckResult.UpdateAvailable -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Nueva versión disponible: v${res.latestVersion} (${res.releaseName})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.accent
                        )
                        if (res.notesPreview.isNotBlank()) {
                            Text(res.notesPreview, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted, maxLines = 3, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(res.releaseUrl))) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Abrir release en GitHub", color = ac.accent, maxLines = 1) }
                    }
                    is UpdateCheckResult.NoReleasesPublished -> Text(
                        "Aún no hay GitHub Releases publicadas en el repositorio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    is UpdateCheckResult.Error -> Text(
                        res.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.warn
                    )
                    null -> Unit
                }
            }
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Privacidad y Riesgos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    TextButton(onClick = {
                        privacyExpanded = !privacyExpanded
                        uiPrefs.edit().putBoolean("privacy_expanded", privacyExpanded).apply()
                    }) { Text(if (privacyExpanded) "Ocultar" else "Detalles", color = ac.accent) }
                }
                if (privacyExpanded) {
                    Text(
                        "Política de privacidad (PRIVACY.md): cero telemetría, cero analítica y cero publicidad. Datos cifrados localmente con AndroidKeyStore (AES-256-GCM). Accesibilidad usa canRetrieveWindowContent=false y el Firewall VPN (10.0.0.2/32) opera localmente sin servidores externos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Text(
                        "Shizuku/ADB (UID 2000) modifica ajustes reales del sistema. Las acciones pasan por Allowlist, P-S-E-V-J y guardas térmicas; acciones avanzadas requieren confirmación. Software provisto «tal cual».",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/Price627-SAS/atlas-core-android/blob/main/PRIVACY.md"))
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Ver PRIVACY.md en GitHub", color = ac.ink, maxLines = 1) }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            AtlasCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        val next = !parityExpanded
                        parityExpanded = next
                        uiPrefs.edit().putBoolean("parity_expanded", next).apply()
                    }
                    .semantics {
                        contentDescription = "Tabla de paridad Web y APK"
                        stateDescription = if (parityExpanded) "Expandida" else "Contraída"
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Tabla de paridad Web / APK (v${BuildConfig.VERSION_NAME})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text(
                            "${allParity.size} funciones · ${if (parityExpanded) "Toca para ocultar" else "Oculta por defecto — toca para expandir"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                    }
                    Icon(
                        imageVector = if (parityExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (parityExpanded) "Ocultar tabla" else "Expandir tabla",
                        tint = ac.inkMuted
                    )
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        val shareCsv = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Paridad Web/APK v${BuildConfig.VERSION_NAME}")
                            putExtra(Intent.EXTRA_TEXT, vm.exportParityMatrixCsv())
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareCsv, "Exportar tabla de paridad (CSV)")) }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Exportar paridad (CSV sin datos sensibles)", color = ac.ink, maxLines = 1) }
            }
        }
        if (parityExpanded) {
            items(allParity, key = { "${it.phase}_${it.feature}" }) { row ->
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("${row.phase} · ${row.feature}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                    Text("Dónde: ${row.location} · Web: ${row.webStatus} · APK: ${row.apkStatus} · Teléfono: ${row.realPhoneStatus}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Créditos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text("Desarrollado por John · Price627-SAS", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Co-creado con Lilith — arquitectura, IA y diseño.", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("«Tu equipo, en su mejor punto.»", style = MaterialTheme.typography.bodySmall, color = ac.accent)
                Text("com.atlascore.android · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text("Licencia OSS: Kotlin, Jetpack Compose, Material 3, DataStore, Shizuku API (Apache-2.0).", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun isDhizukuInstalled(context: Context): Boolean {
    return try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                "com.rosan.dhizuku",
                android.content.pm.PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo("com.rosan.dhizuku", 0)
        }
        true
    } catch (_: android.content.pm.PackageManager.NameNotFoundException) {
        false
    }
}

private fun createThemeQrBitmap(payload: String): Bitmap {
    val matrix = QRCodeWriter().encode(
        payload,
        BarcodeFormat.QR_CODE,
        720,
        720,
        mapOf(EncodeHintType.MARGIN to 2)
    )
    return Bitmap.createBitmap(matrix.width, matrix.height, Bitmap.Config.ARGB_8888).apply {
        for (x in 0 until matrix.width) {
            for (y in 0 until matrix.height) {
                setPixel(x, y, if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
    }
}
