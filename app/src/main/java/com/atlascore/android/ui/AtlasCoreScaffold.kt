package com.atlascore.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.system.AtlasRamCleanerGuard
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.DhizukuStateKind
import com.atlascore.android.core.system.DnsProfileSpec
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.NetworkDnsProbe
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.core.system.OemPermissionGuides
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.RealPermissionState
import com.atlascore.android.core.system.UpdateCheckResult
import com.atlascore.android.core.ui.AntiJargon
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
import java.util.Locale

private enum class AtlasTab(val label: String, val icon: ImageVector) {
    INICIO("Panel", Icons.Rounded.Home),
    JUEGOS("Juegos", Icons.Rounded.SportsEsports),
    LIMPIAR("Limpiar", Icons.Rounded.CleaningServices),
    IA("Lilith", Icons.Rounded.AutoAwesome),
    MODULOS("Complementos", Icons.Rounded.Extension),
    AUDITORIA("Permisos por app", Icons.Rounded.VerifiedUser),
    DIARIO("Diario", Icons.Rounded.Lock),
    SISTEMA("Mi teléfono", Icons.Rounded.Settings),
    HERRAMIENTAS("Categorías", Icons.Rounded.Build),
    OPTIMIZAR("Fluidez", Icons.Rounded.Tune),
    LISTAS("Acciones permitidas", Icons.Rounded.Shield)
}

private enum class HerramientasCategory(val label: String) {
    PANTALLA("Pantalla"),
    RENDIMIENTO("Rendimiento"),
    APPS_Y_PERMISOS("Apps y permisos"),
    AVANZADO("Avanzado")
}

private data class AtlasRoute(
    val tab: AtlasTab,
    val category: HerramientasCategory = HerramientasCategory.PANTALLA,
    val limpiarTab: Int = 0
)

private val LILITH_HUB_TABS = setOf(
    AtlasTab.IA,
    AtlasTab.MODULOS,
    AtlasTab.SISTEMA,
    AtlasTab.DIARIO,
    AtlasTab.AUDITORIA,
    AtlasTab.LISTAS
)

private data class SearchableFeatureItem(
    val title: String,
    val description: String,
    val risk: RiskLevel,
    val targetRoute: AtlasRoute
)

private val GLOBAL_SEARCH_CATALOG = listOf(
    SearchableFeatureItem("Escalas de animación y fluidez", "Ajusta rapidez visual con restauración automática", RiskLevel.SEGURO, AtlasRoute(AtlasTab.OPTIMIZAR)),
    SearchableFeatureItem("Todo listo autónomo", "Revisa batería, memoria y temperatura en un toque", RiskLevel.SEGURO, AtlasRoute(AtlasTab.INICIO)),
    SearchableFeatureItem("Perfiles de uso", "Elige fluidez, ahorro, lectura o privacidad", RiskLevel.SEGURO, AtlasRoute(AtlasTab.INICIO)),
    SearchableFeatureItem("Liberar memoria RAM", "Cierra apps en espera cuidando banca y mensajería", RiskLevel.NORMAL, AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0)),
    SearchableFeatureItem("Limpiar archivos y cachés", "Temporales, archivos grandes y repetidos en papelera", RiskLevel.SEGURO, AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1)),
    SearchableFeatureItem("Restos de apps quitadas", "Detecta residuos tras desinstalar apps", RiskLevel.SEGURO, AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 2)),
    SearchableFeatureItem("Modo Banco seguro", "Pausa flotantes sin tocar pantalla ni letras", RiskLevel.SEGURO, AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.APPS_Y_PERMISOS)),
    SearchableFeatureItem("Resolución y letras independientes", "Cambia uno sin alterar el otro", RiskLevel.NORMAL, AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA)),
    SearchableFeatureItem("Complementos comprobados", "Packs verificados antes de activar", RiskLevel.SEGURO, AtlasRoute(AtlasTab.MODULOS)),
    SearchableFeatureItem("Juegos y modo partida", "Configura cada juego instalado", RiskLevel.NORMAL, AtlasRoute(AtlasTab.JUEGOS)),
    SearchableFeatureItem("Benchmark real de equipo", "Mide cálculo, memoria y espacio libre", RiskLevel.SEGURO, AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.RENDIMIENTO)),
    SearchableFeatureItem("Lilith IA local", "Asistente privada en el teléfono", RiskLevel.SEGURO, AtlasRoute(AtlasTab.IA)),
    SearchableFeatureItem("Permisos por app y congelar", "Control de segundo plano, batería y pausa", RiskLevel.NORMAL, AtlasRoute(AtlasTab.AUDITORIA)),
    SearchableFeatureItem("Diario y deshacer cambios", "Historial completo para revertir", RiskLevel.SEGURO, AtlasRoute(AtlasTab.DIARIO)),
    SearchableFeatureItem("Temas Claro/Oscuro y respaldos", "Apariencia, copias y créditos", RiskLevel.SEGURO, AtlasRoute(AtlasTab.SISTEMA))
)

private fun breadcrumbForRoute(route: AtlasRoute): String {
    return when (route.tab) {
        AtlasTab.INICIO -> "Panel"
        AtlasTab.JUEGOS -> "Juegos"
        AtlasTab.LIMPIAR -> when (route.limpiarTab) {
            0 -> "Limpiar › Memoria RAM"
            1 -> "Limpiar › Archivos y cachés"
            else -> "Limpiar › Restos de apps"
        }
        AtlasTab.IA -> "Lilith"
        AtlasTab.MODULOS -> "Lilith › Complementos"
        AtlasTab.SISTEMA -> "Lilith › Mi teléfono"
        AtlasTab.DIARIO -> "Lilith › Diario"
        AtlasTab.AUDITORIA -> "Panel › Permisos por app"
        AtlasTab.LISTAS -> "Lilith › Acciones permitidas"
        AtlasTab.HERRAMIENTAS -> "Panel › ${route.category.label}"
        AtlasTab.OPTIMIZAR -> "Panel › Fluidez y reglas"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtlasCoreScaffold(viewModel: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    val persisted by viewModel.persistedState.collectAsState()
    val lastReversible by viewModel.lastReversibleAction.collectAsState()
    val isBeginner = persisted.uxMode == UxMode.PRINCIPIANTE

    var navHistory by remember { mutableStateOf(listOf(AtlasRoute(AtlasTab.INICIO))) }
    var navIndex by remember { mutableIntStateOf(0) }
    val currentRoute = navHistory[navIndex]
    val currentTab = currentRoute.tab
    val canGoBack = navIndex > 0
    val canGoForward = navIndex < navHistory.lastIndex
    val isPrimaryRoot = currentTab in setOf(AtlasTab.INICIO, AtlasTab.JUEGOS, AtlasTab.LIMPIAR, AtlasTab.IA)

    fun navigateTo(route: AtlasRoute) {
        val current = navHistory[navIndex]
        if (current == route) return
        val nextList = (navHistory.subList(0, navIndex + 1) + route).takeLast(24)
        navHistory = nextList
        navIndex = nextList.lastIndex
    }

    fun goBack() {
        if (navIndex > 0) navIndex -= 1 else if (!isPrimaryRoot) navigateTo(AtlasRoute(AtlasTab.INICIO))
    }

    fun goForward() {
        if (navIndex < navHistory.lastIndex) navIndex += 1
    }

    BackHandler(enabled = canGoBack || !isPrimaryRoot) {
        goBack()
    }

    var showSearch by remember { mutableStateOf(false) }
    var showDiagnosticDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMsg by viewModel.statusMessage.collectAsState()

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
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
                currentTab == AtlasTab.LIMPIAR -> "limpiar"
                currentTab in LILITH_HUB_TABS -> "core"
                else -> "panel"
            }
            FloatingNavBar(
                items = listOf(
                    FloatingNavItem("panel", "Panel", Icons.Rounded.Home),
                    FloatingNavItem("juegos", "Juegos", Icons.Rounded.SportsEsports),
                    FloatingNavItem("limpiar", "Limpiar", Icons.Rounded.CleaningServices),
                    FloatingNavItem("core", "Lilith", Icons.Rounded.AutoAwesome)
                ),
                selectedId = selectedNavId,
                onSelect = { id ->
                    val targetRoute = when (id) {
                        "panel" -> AtlasRoute(AtlasTab.INICIO)
                        "juegos" -> AtlasRoute(AtlasTab.JUEGOS)
                        "limpiar" -> AtlasRoute(AtlasTab.LIMPIAR)
                        else -> AtlasRoute(AtlasTab.IA)
                    }
                    navigateTo(targetRoute)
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
            if (!isPrimaryRoot || canGoBack || canGoForward) {
                Surface(
                    color = ac.surface2,
                    border = BorderStroke(1.dp, ac.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            if (canGoBack || !isPrimaryRoot) {
                                Surface(
                                    onClick = { goBack() },
                                    shape = RoundedCornerShape(10.dp),
                                    color = ac.surface,
                                    border = BorderStroke(1.dp, ac.borderStrong)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Volver", tint = ac.accent, modifier = Modifier.size(14.dp))
                                        Text("Volver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1)
                                    }
                                }
                            }
                            Text(
                                text = breadcrumbForRoute(currentRoute),
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                        if (canGoForward) {
                            Surface(
                                onClick = { goForward() },
                                shape = RoundedCornerShape(10.dp),
                                color = ac.surface,
                                border = BorderStroke(1.dp, ac.borderStrong)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("Adelante", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ac.accent, maxLines = 1)
                                    Icon(Icons.Rounded.ArrowForward, contentDescription = "Adelante", tint = ac.accent, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                }
            }

            lastReversible?.takeIf { it.reversible && !it.rolledBack }?.let { reversibleEntry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = ac.accentSoft,
                    border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                AntiJargon.humanizeForBeginners(reversibleEntry.action, isBeginner),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "Cambio reversible guardado",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted,
                                maxLines = 1
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(
                                onClick = { viewModel.rollbackEntry(reversibleEntry) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text("Revertir", fontSize = 11.sp, color = ac.accent, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(
                                onClick = { viewModel.dismissLastReversibleAction() },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text("Ocultar", fontSize = 11.sp, color = ac.inkMuted)
                            }
                        }
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (currentTab) {
                    AtlasTab.INICIO -> InicioScreen(
                        vm = viewModel,
                        onNavigate = { navigateTo(AtlasRoute(it)) },
                        onNavigateRoute = { navigateTo(it) },
                        onOpenDiagnostics = {
                            showDiagnosticDialog = true
                            viewModel.runSafeDiagnosticSuite()
                        }
                    )
                    AtlasTab.OPTIMIZAR -> OptimizarScreen(viewModel, onOpenJournal = { navigateTo(AtlasRoute(AtlasTab.DIARIO)) })
                    AtlasTab.JUEGOS -> JuegosScreen(viewModel, onOpenJournal = { navigateTo(AtlasRoute(AtlasTab.DIARIO)) })
                    AtlasTab.LIMPIAR -> LimpiarScreen(
                        vm = viewModel,
                        initialTab = currentRoute.limpiarTab,
                        onTabChanged = { tabIdx ->
                            if (currentRoute.limpiarTab != tabIdx) {
                                navigateTo(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = tabIdx))
                            }
                        }
                    )
                    AtlasTab.HERRAMIENTAS -> HerramientasScreen(
                        vm = viewModel,
                        selectedCategory = currentRoute.category,
                        onSelectCategory = { cat -> navigateTo(AtlasRoute(AtlasTab.HERRAMIENTAS, category = cat)) },
                        onNavigateRoute = { navigateTo(it) },
                        onOpenJournal = { navigateTo(AtlasRoute(AtlasTab.DIARIO)) },
                        onOpenModules = { navigateTo(AtlasRoute(AtlasTab.MODULOS)) }
                    )
                    AtlasTab.MODULOS -> ModulosCatalogScreen(viewModel)
                    AtlasTab.IA -> IaScreen(viewModel, onNavigateRoute = { navigateTo(it) })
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

    if (showSearch) {
        GlobalSearchDialog(
            onDismiss = { showSearch = false },
            onSelectRoute = { route ->
                navigateTo(route)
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
    onSelectRoute: (AtlasRoute) -> Unit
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
                    label = { Text("Ej. limpiar, pantalla, banco, memoria…") },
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
                            onClick = { onSelectRoute(item.targetRoute) },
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
                                    "${item.targetRoute.tab.label} · ${item.risk.label} · ${item.description}",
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
    onNavigateRoute: (AtlasRoute) -> Unit,
    onOpenDiagnostics: () -> Unit
) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val sz by vm.shizukuStatus.collectAsState()
    val warnings by vm.startupWarnings.collectAsState()
    val journal by vm.journal.collectAsState()
    val checkItems by vm.panelCheckItems.collectAsState()
    val checkRunning by vm.panelCheckRunning.collectAsState()
    val checkProgress by vm.panelCheckProgress.collectAsState()
    val lastRealBench by vm.lastRealBenchmark.collectAsState()
    val benchRunning by vm.realBenchmarkRunning.collectAsState()
    val context = LocalContext.current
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

    val quickShortcuts = remember {
        listOf(
            "Limpiar" to AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1),
            "Pantalla" to AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA),
            "Modo Banco" to AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.APPS_Y_PERMISOS),
            "Memoria" to AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0),
            "Diario" to AtlasRoute(AtlasTab.DIARIO),
            "Comprobar todo" to AtlasRoute(AtlasTab.INICIO)
        )
    }

    val novedades = remember {
        listOf(
            Triple("Pantalla y letras", "Resolución, tamaño y modo descanso", AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA)),
            Triple("Apps y permisos", "Modo Banco, permisos por app y pausar", AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.APPS_Y_PERMISOS)),
            Triple("Limpiar espacio y RAM", "Temporales, restos y memoria protegida", AtlasRoute(AtlasTab.LIMPIAR)),
            Triple("Juegos y modo partida", "Fluidez y perfil por juego", AtlasRoute(AtlasTab.JUEGOS)),
            Triple("Complementos", "Packs comprobados antes de activar", AtlasRoute(AtlasTab.MODULOS)),
            Triple("Mi teléfono", "Temas, copias y permisos reales", AtlasRoute(AtlasTab.SISTEMA))
        )
    }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
    val cyanMintBrush = remember { Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF34D399))) }
    var showTechDetails by remember { mutableStateOf(false) }

    val activeV4Palette: V4ThemePalette? =
        if (state.useV4ExpressiveTheme && state.activeCustomThemeId == null) state.v4Palette else null

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { Spacer(Modifier.height(2.dp)) }

        // 1. Hero Lilith IA (Canvas avatar propio, cero imágenes externas)
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = ac.surface,
                border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0x2800E5FF), Color(0x00101722)),
                                center = Offset(120f, 100f),
                                radius = 480f
                            )
                        )
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xFF0B1C28)),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val w = size.width
                            val h = size.height
                            drawCircle(
                                brush = Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF34D399))),
                                radius = w * 0.36f,
                                center = Offset(w * 0.5f, h * 0.5f),
                                style = Stroke(width = 3f)
                            )
                            val headPath = Path().apply {
                                moveTo(w * 0.5f, h * 0.24f)
                                cubicTo(w * 0.34f, h * 0.24f, w * 0.28f, h * 0.35f, w * 0.28f, h * 0.48f)
                                cubicTo(w * 0.28f, h * 0.61f, w * 0.36f, h * 0.70f, w * 0.5f, h * 0.70f)
                                cubicTo(w * 0.64f, h * 0.70f, w * 0.72f, h * 0.61f, w * 0.72f, h * 0.48f)
                                cubicTo(w * 0.72f, h * 0.35f, w * 0.66f, h * 0.24f, w * 0.5f, h * 0.24f)
                            }
                            drawPath(headPath, color = Color(0xFF081620))
                            drawPath(headPath, brush = Brush.linearGradient(listOf(Color(0xFF00E5FF), Color(0xFF34D399))), style = Stroke(width = 2.5f))
                            drawLine(Color(0xFF00E5FF), Offset(w * 0.38f, h * 0.48f), Offset(w * 0.44f, h * 0.46f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                            drawLine(Color(0xFF34D399), Offset(w * 0.56f, h * 0.46f), Offset(w * 0.62f, h * 0.48f), strokeWidth = 3.5f, cap = StrokeCap.Round)
                            drawArc(
                                color = Color(0xFF34D399),
                                startAngle = 15f,
                                sweepAngle = 150f,
                                useCenter = false,
                                topLeft = Offset(w * 0.41f, h * 0.53f),
                                size = Size(w * 0.18f, h * 0.10f),
                                style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Lilith IA · Atlas Core v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelMedium,
                            color = ac.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Hola, soy Lilith. Tu equipo está listo.",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ac.ink
                        )
                        Text(
                            text = if (isBeginner) {
                                "Cuido tu batería, temperatura y fluidez en lenguaje claro."
                            } else {
                                "Asistente local privada con verificación honesta."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onNavigate(AtlasTab.IA) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Hablar", fontSize = 12.sp, color = ac.ink, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onNavigate(AtlasTab.IA) },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = "Voz Código 12", tint = ac.accent, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Código 12", fontSize = 12.sp, color = ac.accent, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // 2. Tarjeta Todo listo con CPU / RAM / Batería + Botón degradado cian→menta
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Todo listo",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = ac.ink
                    )
                    Text(
                        "Puntaje: ${report.score}/100",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AtlasMetricTile(
                        label = "CPU",
                        value = "$cpuCores núcleos",
                        subtext = "Real",
                        icon = Icons.Rounded.Speed,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "RAM",
                        value = "$ramPct%",
                        subtext = "${snap.ramUsedMb}/${snap.ramTotalMb} MB",
                        icon = Icons.Rounded.Memory,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "Batería",
                        value = "${snap.batteryPct}%",
                        subtext = if (snap.charging) "Cargando" else "En uso",
                        icon = if (snap.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        subtextColor = if (snap.batteryPct <= 20 && !snap.charging) ac.warn else ac.ok,
                        modifier = Modifier.weight(1f)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(cyanMintBrush)
                        .clickable { vm.runTodoListo() },
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF041A21), modifier = Modifier.size(18.dp))
                        Text(
                            if (checkRunning) "Comprobando…" else "Comprobar todo",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color(0xFF041A21)
                        )
                    }
                }
                checkProgress?.let { (done, total) ->
                    LinearProgressIndicator(
                        progress = { if (total > 0) done.toFloat() / total.toFloat() else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                        color = ac.accent,
                        trackColor = ac.surface2
                    )
                    Text("Revisando $done/$total…", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                state.lastTodoListoMessage?.let {
                    Text(
                        AntiJargon.humanizeForBeginners(it, isBeginner),
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.accent
                    )
                }
                if (checkItems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        checkItems.forEach { chk ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ac.surface2,
                                border = BorderStroke(1.dp, ac.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("${chk.label}: ${chk.valueText}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                        Text(
                                            text = if (isBeginner) chk.status.beginnerLabel else chk.status.advancedLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ac.accent
                                        )
                                    }
                                    Text(
                                        text = if (isBeginner) AntiJargon.humanizeForBeginners(chk.plainSummary, true) else chk.plainSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ac.inkMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Accesos rápidos directos
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Accesos rápidos",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickShortcuts.chunked(3).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            row.forEach { (label, target) ->
                                OutlinedButton(
                                    onClick = {
                                        if (label == "Comprobar todo") vm.runTodoListo()
                                        else onNavigateRoute(target)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(label, fontSize = 11.sp, color = ac.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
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
                        text = if (isBeginner) {
                            "Velocidad visual y pantalla actual"
                        } else {
                            "Animaciones reales · ${snap.densityDpi} dpi · ${snap.refreshRateHz.toInt()} Hz"
                        },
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
                    text = if (isBeginner) {
                        if (snap.windowAnimationScale <= 0.5f) "Transiciones rápidas activas" else "Transiciones normales activas"
                    } else {
                        "w=${snap.windowAnimationScale}x · t=${snap.transitionAnimationScale}x · a=${snap.animatorDurationScale}x"
                    },
                    fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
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
                    warnings.forEach { w -> Text("• ${AntiJargon.humanizeForBeginners(w, isBeginner)}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted) }
                }
            }
        }

        // 4. Privilegios y conexión
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (isBeginner) "Permisos de control del teléfono" else "Privilegios y conexión",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val modes = if (isBeginner) {
                        listOf(
                            Triple("Asistente principal", snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000, ac.accent),
                            Triple("Auxiliar", snap.privilegeMode == PrivilegeMode.AXMANAGER_UID2000, ac.accent),
                            Triple("Solo lectura", snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU, ac.warn)
                        )
                    } else {
                        listOf(
                            Triple("Shizuku", snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000, ac.accent),
                            Triple("AxManager", snap.privilegeMode == PrivilegeMode.AXMANAGER_UID2000, ac.accent),
                            Triple("Sin Shizuku", snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU, ac.warn)
                        )
                    }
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
                    if (isBeginner) {
                        if (sz.binderAlive && sz.permissionGranted) "Listo: el asistente de permisos está activo y autorizado."
                        else if (sz.binderAlive) "El servicio está encendido, pero falta tu autorización."
                        else "Modo seguro solo lectura: activa el asistente cuando quieras aplicar cambios avanzados."
                    } else {
                        "Binder: ${if (sz.binderAlive) "Activo" else "Detenido"} · API_V23: ${if (sz.permissionGranted) "UID ${sz.uid}" else "Pendiente"} · UserService: ${if (sz.userServiceBound) "AIDL OK" else "Standby"} · Shizuku: ${if (snap.shizukuInstalled) "Sí" else "No"}"
                    },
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
                OutlinedButton(
                    onClick = { vm.toggleThermalPause() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (state.heavyTasksPausedByThermal) "Reanudar tareas pesadas" else "Pausar tareas pesadas",
                        color = if (state.heavyTasksPausedByThermal) ac.ok else ac.warn,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 5b. Benchmark real y repetible
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Benchmark real", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("Mediciones reales sin puntuaciones inventadas.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                    Button(
                        onClick = { vm.runRealDeviceBenchmark() },
                        enabled = !benchRunning && !state.heavyTasksPausedByThermal,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (benchRunning) "Midiendo…" else "Medir ahora")
                    }
                }
                lastRealBench?.let { b ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = ac.surface2) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Cálculo", fontSize = 10.sp, color = ac.inkMuted)
                                Text("${b.cpuMs} ms", fontWeight = FontWeight.SemiBold, color = ac.ink)
                            }
                        }
                        Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = ac.surface2) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Memoria", fontSize = 10.sp, color = ac.inkMuted)
                                Text(b.memoryMbPerSec?.let { "$it MB/s" } ?: "N/D", fontWeight = FontWeight.SemiBold, color = ac.ink)
                            }
                        }
                        Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp), color = ac.surface2) {
                            Column(Modifier.padding(10.dp)) {
                                Text("Espacio", fontSize = 10.sp, color = ac.inkMuted)
                                Text(b.freeStorageGb?.let { "${it.toInt()} GB" } ?: "N/D", fontWeight = FontWeight.SemiBold, color = ac.ink)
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
                                text = if (active) "Activo" else AntiJargon.humanizeProfileBadge(profile.id, profile.animationScale.value, profile.targetHzLabel, isBeginner),
                                color = if (active) ac.accent else ac.inkMuted,
                                bgColor = if (active) ac.accentSoft else ac.surface2
                            )
                        }
                        Text(
                            text = AntiJargon.humanizeProfileDescription(profile.id, profile.description, isBeginner),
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
                    Text(
                        if (isBeginner) "Salir del perfil y volver al ajuste anterior"
                        else "Salir de perfil y restaurar (${state.savedExitAnimationScale}x)",
                        color = ac.accent
                    )
                }
            }
        }
        item {
            OutlinedButton(
                onClick = { vm.applyProfile("equilibrado") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Restaurar perfil de fábrica (Equilibrado)", color = ac.inkMuted)
            }
        }

        // 7. Temas Claro / Oscuro con mini vista previa y UN SOLO Activo
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Temas Claro y Oscuro",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { vm.restoreThemeFactory() }) {
                            Text("Fábrica", color = ac.inkMuted, fontSize = 11.sp)
                        }
                        TextButton(onClick = { onNavigate(AtlasTab.SISTEMA) }) {
                            Text("Ver más", color = ac.accent, fontSize = 12.sp)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("Oscuro", true, state.darkModeOverride == true),
                        Triple("Claro", false, state.darkModeOverride == false),
                        Triple("Auto", null, state.darkModeOverride == null)
                    ).forEach { (label, value, selected) ->
                        FilterChip(
                            selected = selected,
                            onClick = { vm.setDarkModeOverride(value) },
                            label = { Text(label, maxLines = 1) },
                            colors = atlasChipColors(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    V4ThemePalette.entries.take(2).forEach { pal ->
                        val active = activeV4Palette == pal
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clickable { vm.setV4Palette(pal) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) ac.accentSoft else ac.surface2,
                            border = BorderStroke(1.dp, if (active) ac.accent else ac.border)
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(28.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color(if (state.darkModeOverride == false) 0xFFF3F7F9 else 0xFF0A1018))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(pal.displayName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1)
                                    if (active) AtlasPillLabel("Activo", color = ac.accent, bgColor = ac.accentSoft)
                                }
                            }
                        }
                    }
                }
            }
        }

        // 8. Compatibilidad OEM honesta y detalle técnico (solo en Avanzado colapsable)
        if (!isBeginner) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showTechDetails = !showTechDetails },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ver detalle técnico", fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Icon(
                            if (showTechDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = ac.accent
                        )
                    }
                    if (showTechDetails) {
                        HorizontalDivider(color = ac.border)
                        Text("Compatibilidad OEM: ${vm.oemProfile.vendor} (${vm.oemProfile.skin})", fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("Shizuku: ${vm.oemProfile.shizukuStability}", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                        Text("Límites honestos: ${vm.oemProfile.readOnlyCaveats}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        Text(vm.oemProfile.recommendedNote, style = MaterialTheme.typography.labelSmall, color = ac.accent)
                    }
                }
            }
        }

        // 9. Herramientas principales por categoría
        item {
            Text(
                "Herramientas principales",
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
                        onClick = { onNavigateRoute(target) }
                    ) {
                        Text(AntiJargon.humanizeForBeginners(title, isBeginner), fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1)
                        Text(AntiJargon.humanizeForBeginners(desc, isBeginner), style = MaterialTheme.typography.labelSmall, color = ac.inkMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }

        // Créditos John / Lilith
        item {
            Text(
                text = "Créditos: John (Arquitecto) · Lilith (IA local) · Atlas Core v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = ac.inkMuted,
                modifier = Modifier.padding(top = 6.dp, bottom = 20.dp)
            )
        }
    }
}

@Composable
private fun OptimizarScreen(vm: AtlasViewModel, onOpenJournal: () -> Unit) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE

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
                        Text(
                            if (isBeginner) {
                                AntiJargon.humanizeProfileDescription(profile.id, profile.description, true)
                            } else {
                                "${profile.description} · Hz: ${profile.targetHzLabel}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                    }
                    AtlasPillLabel(
                        text = if (active) "Activo" else AntiJargon.humanizeProfileBadge(profile.id, profile.animationScale.value, profile.targetHzLabel, isBeginner),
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
private fun LimpiarScreen(
    vm: AtlasViewModel,
    initialTab: Int = 0,
    onTabChanged: (Int) -> Unit = {}
) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val cleanerItems by vm.cleanerItems.collectAsState()
    val cleanerDupes by vm.cleanerDuplicates.collectAsState()
    val cleanerLeftovers by vm.cleanerLeftovers.collectAsState()
    val trashCount by vm.trashFilesCount.collectAsState()
    val ramSummary by vm.ramCleanSummary.collectAsState()

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedRamLevel by remember { mutableStateOf(RamCleanLevel.SUAVE) }
    var confirmMaximaDialog by remember { mutableStateOf(false) }
    var confirmMaximaCheck by remember { mutableStateOf(false) }

    var confirmTrashMoveDialog by remember { mutableStateOf(false) }
    var confirmEmptyTrashDialog by remember { mutableStateOf(false) }
    var confirmEmptyTrashCheck by remember { mutableStateOf(false) }
    var pendingLeftoverPaths by remember { mutableStateOf<List<String>?>(null) }

    val candidates = remember(cleanerItems) { cleanerItems.filter { it.category == "cache" || it.category == "temp" } }
    val largeFiles = remember(cleanerItems) { cleanerItems.filter { it.sizeBytes >= 10L * 1024L * 1024L } }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Limpiar y liberar memoria",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
            Text(
                "Todo muestra qué se revisará y pide tu confirmación. Nada se elimina sin aviso.",
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Memoria RAM", "Archivos y cachés", "Restos de apps").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = activeTab == idx,
                        onClick = {
                            activeTab = idx
                            onTabChanged(idx)
                        },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        modifier = Modifier.weight(1f),
                        colors = atlasChipColors()
                    )
                }
            }
        }

        if (activeTab == 0) {
            item {
                val ramPct = if (snap.ramTotalMb > 0) ((snap.ramUsedMb * 100) / snap.ramTotalMb).toInt() else 0
                val thermalOk = snap.tempCelsius < 42f
                val batteryOk = snap.charging || snap.batteryPct > 15

                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Liberar memoria RAM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        AtlasPillLabel("$ramPct% en uso", color = ac.accent, bgColor = ac.accentSoft)
                    }
                    Text(
                        "Uso actual: ${snap.ramUsedMb} de ${snap.ramTotalMb} MB · Temp: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat: ${snap.batteryPct}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AtlasPillLabel(
                            text = if (thermalOk) "Temperatura segura" else "Caliente (≥42 °C)",
                            color = if (thermalOk) ac.ok else ac.danger,
                            bgColor = if (thermalOk) ac.okSoft else ac.dangerSoft
                        )
                        AtlasPillLabel(
                            text = if (batteryOk) "Batería segura" else "Batería baja",
                            color = if (batteryOk) ac.ok else ac.warn,
                            bgColor = if (batteryOk) ac.okSoft else ac.warnSoft
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Apps protegidas siempre: bancos, WhatsApp, Telegram, teléfono, sistema y Lilith nunca se cierran.",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.ok
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        RamCleanLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = selectedRamLevel == lvl,
                                onClick = { selectedRamLevel = lvl },
                                label = {
                                    Text(
                                        if (lvl == RamCleanLevel.MAXIMA) "Máxima (!)" else lvl.label,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.weight(1f),
                                colors = atlasChipColors()
                            )
                        }
                    }
                    if (selectedRamLevel == RamCleanLevel.MAXIMA) {
                        Text(
                            "Aviso: «Máxima» cierra apps en espera para liberar más RAM. No se puede deshacer y pide doble confirmación.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.warn
                        )
                    }
                    Button(
                        enabled = canWrite && thermalOk && batteryOk,
                        onClick = {
                            if (selectedRamLevel == RamCleanLevel.MAXIMA) {
                                confirmMaximaCheck = false
                                confirmMaximaDialog = true
                            } else {
                                vm.cleanRamWithGuards(selectedRamLevel, doubleConfirmed = true)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Liberar RAM (${selectedRamLevel.label})", fontWeight = FontWeight.SemiBold)
                    }
                    ramSummary?.let { summary ->
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = ac.accent)
                    }
                }
            }
        } else if (activeTab == 1) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isBeginner) "Archivos y cachés seguros" else "Scoped Storage + Duplicados SHA-256",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink,
                            modifier = Modifier.weight(1f)
                        )
                        AtlasPillLabel(
                            text = if (cleanerItems.isEmpty()) "Sin revisar" else "${cleanerItems.size} ítem(s)",
                            color = ac.accent,
                            bgColor = ac.accentSoft
                        )
                    }
                    Text(
                        "Primero analizamos temporales, archivos grandes (≥10 MB) y copias repetidas. Al limpiar se mueven a la papelera reversible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    if (cleanerItems.isNotEmpty()) {
                        Text(
                            "Temporales/caché: ${candidates.size} · Grandes: ${largeFiles.size} · Grupos repetidos: ${cleanerDupes.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.ink
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            onClick = { vm.scanCleanerDirectories() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Revisar ahora", color = ac.ink, maxLines = 1) }
                        Button(
                            enabled = candidates.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            onClick = { confirmTrashMoveDialog = true },
                            modifier = Modifier.weight(1f)
                        ) { Text("Papelera (${candidates.size})", maxLines = 1) }
                    }
                    HorizontalDivider(color = ac.border)
                    Text(
                        "Papelera reversible actual: $trashCount archivo(s).",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ink
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = trashCount > 0,
                            shape = RoundedCornerShape(10.dp),
                            onClick = { vm.restoreLastTrashBatch() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(15.dp), tint = ac.ok)
                            Spacer(Modifier.width(4.dp))
                            Text("Restaurar lote", color = ac.ok, fontSize = 11.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            enabled = trashCount > 0,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (trashCount > 0) ac.danger.copy(alpha = 0.6f) else ac.border),
                            onClick = {
                                confirmEmptyTrashCheck = false
                                confirmEmptyTrashDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp), tint = if (trashCount > 0) ac.danger else ac.inkMuted)
                            Spacer(Modifier.width(4.dp))
                            Text("Vaciar", color = if (trashCount > 0) ac.danger else ac.inkMuted, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
            if (cleanerDupes.isNotEmpty()) {
                item {
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Archivos repetidos (${cleanerDupes.size} grupos)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        cleanerDupes.take(5).forEach { grp ->
                            Text(
                                "• ${grp.files.firstOrNull()?.name ?: "Grupo"} × ${grp.files.size} (${grp.reclaimableBytes / 1024L} KB recuperables)",
                                style = MaterialTheme.typography.bodySmall,
                                color = ac.inkMuted
                            )
                        }
                    }
                }
            }
        } else {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Restos de apps quitadas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        AtlasPillLabel("${cleanerLeftovers.size} detectados", color = ac.accent, bgColor = ac.accentSoft)
                    }
                    Text(
                        "Busca registros residuales de aplicaciones que ya desinstalaste y permite moverlos a la papelera reversible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Button(
                        onClick = { vm.scanCleanerDirectories() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Buscar restos de apps") }
                }
            }
            if (cleanerLeftovers.isEmpty()) {
                item {
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No se encontraron restos huérfanos en este análisis.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                }
            } else {
                items(cleanerLeftovers, key = { it.id }) { item ->
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text("${item.sizeBytes / 1024L} KB", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                onClick = { pendingLeftoverPaths = listOf(item.path) }
                            ) { Text("Mover a papelera", color = ac.accent, fontSize = 11.sp) }
                        }
                    }
                }
            }
        }
    }

    if (confirmMaximaDialog) {
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { confirmMaximaDialog = false },
            title = { Text("Liberación máxima (No se puede deshacer)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Cerrará apps secundarias en espera (protegiendo bancos, mensajería, sistema y Lilith) y limpiará cachés internas. Las apps cerradas no se reabren solas.",
                        color = ac.ink
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmMaximaCheck, onCheckedChange = { confirmMaximaCheck = it })
                        Text("Entiendo que no se puede deshacer y deseo continuar.", color = ac.ink)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmMaximaCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        confirmMaximaDialog = false
                        vm.cleanRamWithGuards(RamCleanLevel.MAXIMA, doubleConfirmed = true)
                    }
                ) { Text("Confirmar liberación") }
            },
            dismissButton = {
                TextButton(onClick = { confirmMaximaDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    if (confirmTrashMoveDialog) {
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { confirmTrashMoveDialog = false },
            title = { Text("Confirmar limpieza") },
            text = { Text("Se moverán ${candidates.size} archivo(s) temporal(es) a la papelera reversible (puedes restaurar el lote después).") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        confirmTrashMoveDialog = false
                        vm.cleanSelectedFilesToTrash(candidates.map { it.path }, confirmed = true)
                    }
                ) { Text("Mover a papelera") }
            },
            dismissButton = {
                TextButton(onClick = { confirmTrashMoveDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    pendingLeftoverPaths?.let { paths ->
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { pendingLeftoverPaths = null },
            title = { Text("Mover resto a papelera") },
            text = { Text("Se moverá ${paths.size} registro(s) residual(es) a la papelera reversible.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        vm.cleanSelectedFilesToTrash(paths, confirmed = true)
                        pendingLeftoverPaths = null
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingLeftoverPaths = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    if (confirmEmptyTrashDialog) {
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { confirmEmptyTrashDialog = false },
            title = { Text("Vaciar papelera (No se puede deshacer)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Se eliminarán permanentemente los $trashCount archivo(s) de la papelera interna. Esta acción es definitiva.", color = ac.ink)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmEmptyTrashCheck, onCheckedChange = { confirmEmptyTrashCheck = it })
                        Text("Sí, eliminar permanentemente sin posibilidad de restaurar.", color = ac.ink)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmEmptyTrashCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        confirmEmptyTrashDialog = false
                        vm.emptyCleanerTrashForever(doubleConfirmed = true)
                    }
                ) { Text("Vaciar definitivamente") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmptyTrashDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}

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
    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    val (installedGames, catalogNotInstalled) = remember(state.games, installedPkgs, query) {
        val filtered = state.games.filter {
            query.isBlank() || it.name.contains(query, ignoreCase = true) || (!isBeginner && it.packageName.contains(query, ignoreCase = true))
        }
        filtered.partition { it.packageName in installedPkgs }
    }
    val detectedGames = remember(apps, state.games, query, isBeginner) {
        val existingPkgs = state.games.map { it.packageName }.toSet()
        apps.filter {
            it.isLikelyGame &&
                it.packageName !in existingPkgs &&
                (query.isBlank() || it.label.contains(query, ignoreCase = true) || (!isBeginner && it.packageName.contains(query, ignoreCase = true)))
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
                    Text(
                        if (isBeginner) "Juegos y modo partida" else "Biblioteca y GameManager",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(
                        if (isBeginner) "Solo los juegos instalados aquí se pueden configurar y revertir."
                        else "Visibilidad Android 11+: ${installedPkgs.size} paquetes leídos. Solo juegos instalados son accionables.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                }
                IconButton(onClick = { vm.refreshDevice() }) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Reescanear juegos", tint = ac.accent)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(if (isBeginner) "Buscar juego" else "Buscar juego o paquete") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        item(key = "games_zero_touch_master") {
            val szStatus by vm.shizukuStatus.collectAsState()
            ZeroTouchMasterCard(
                config = state.apexConfig,
                userServiceBound = szStatus.userServiceBound,
                onToggleZeroTouch = { vm.toggleZeroTouchAutomation(it) },
                onOpenAccessibilitySettings = { vm.openAccessibilitySettings() },
                isBeginner = isBeginner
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
                        Text(
                            "Sesión activa: ${session.gameName ?: if (isBeginner) "Juego actual" else session.packageName}",
                            fontWeight = FontWeight.SemiBold,
                            color = ac.accent,
                            modifier = Modifier.weight(1f)
                        )
                        AtlasPillLabel("Copia previa guardada", color = ac.ok, bgColor = ac.okSoft)
                    }
                    antiConflict?.let { warn ->
                        Text(AntiJargon.humanizeForBeginners(warn, isBeginner), style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    }
                    Button(
                        enabled = canWrite,
                        onClick = { vm.endApexGameSessionRollback() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (isBeginner) "Terminar partida y volver todo como estaba"
                            else "Terminar sesión y restaurar (DND + escalas + Apex)"
                        )
                    }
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
                    Text(
                        if (isBeginner) "Panel de partida en vivo" else "HUD real de sesión",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = ac.ink
                    )
                    AtlasPillLabel("${hudSeconds / 60}:${"%02d".format(hudSeconds % 60)}", color = ac.accent, bgColor = ac.accentSoft)
                }
                Text(
                    if (isBeginner) {
                        "Temperatura: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Batería: ${snap.batteryPct}% · Memoria libre: ${(snap.ramTotalMb - snap.ramUsedMb).coerceAtLeast(0)} MB"
                    } else {
                        "Temp: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat: ${snap.batteryPct}% · RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB"
                    },
                    fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.ink
                )
                gfxReport?.let { gfx ->
                    Text(
                        if (isBeginner) "Fluidez medida: ${AntiJargon.humanizeForBeginners(gfx.summary, true)}"
                        else "Jank/Frametime (${gfx.packageName}): ${gfx.summary}",
                        fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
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
                        "Ningún juego del catálogo está instalado actualmente. No se aplicará ningún cambio sobre juegos ausentes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                }
            }
        }
        items(installedGames, key = { "inst_${it.packageName}" }) { game ->
            val modeLabel = when (game.gameMode) {
                GameMode.PERFORMANCE -> if (isBeginner) "Fluidez alta" else "performance"
                GameMode.BATTERY -> if (isBeginner) "Ahorro de batería" else "battery"
                else -> if (isBeginner) "Estándar (de fábrica)" else "standard"
            }
            FeatureCard(
                id = "feat.game_${game.packageName}",
                title = "${game.name} (${game.region})",
                description = if (isBeginner) {
                    "Instalado en tu teléfono. Puedes activar Fluidez alta, Ahorro o restaurarlo a su ajuste normal en cualquier momento."
                } else {
                    "Paquete instalado: ${game.packageName}. GameManager (${game.mode}) · Intervention (${game.targetFps} FPS / ${game.renderScale}x) · ART speed-profile."
                },
                currentValue = if (isBeginner) "Modo actual: $modeLabel" else "Modo: ${game.mode} · ${game.targetHzLabel} · ${game.targetFps} FPS",
                normalParam = if (isBeginner) "Estándar" else "standard",
                optimalParam = if (isBeginner) "Fluidez alta" else "performance",
                risk = RiskLevel.NORMAL,
                requirement = if (isBeginner) "Permiso del asistente" else "Shizuku UID 2000",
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
                            if (isBeginner) "Opciones de este juego" else "Perfil individual Apex Engine",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.accent
                        )
                        if (!isBeginner) {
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
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf(100 to "Nitidez total", 85 to "Equilibrada", 75 to "Ligera").forEach { (pct, label) ->
                                    FilterChip(
                                        selected = game.resolutionPercent == pct,
                                        onClick = { vm.updateGameApexProfile(game.packageName, resolutionPercent = pct) },
                                        label = { Text(label, fontSize = 10.sp) }
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = game.autoOverlay,
                                onClick = { vm.updateGameApexProfile(game.packageName, autoOverlay = !game.autoOverlay) },
                                label = { Text(if (isBeginner) "Panel flotante" else "HUD Flotante", fontSize = 10.sp) }
                            )
                            FilterChip(
                                selected = game.autoFirewall,
                                onClick = { vm.updateGameApexProfile(game.packageName, autoFirewall = !game.autoFirewall) },
                                label = { Text(if (isBeginner) "Ahorro de red" else "Firewall VPN", fontSize = 10.sp) }
                            )
                            if (!isBeginner) {
                                FilterChip(
                                    selected = game.useGameOverlay,
                                    onClick = { vm.updateGameApexProfile(game.packageName, useGameOverlay = !game.useGameOverlay) },
                                    label = { Text("Overlay 3D", fontSize = 10.sp) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                onClick = { vm.applyGameMode(game, GameMode.BATTERY) }
                            ) { Text(if (isBeginner) "Ahorro" else "Ahorro (3)", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            OutlinedButton(
                                enabled = canWrite && aotCompilingPkg != game.packageName,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1.3f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                onClick = { vm.compileGameAot(game, "speed-profile") }
                            ) {
                                Text(
                                    if (aotCompilingPkg == game.packageName) "Optimizando..." else if (isBeginner) "Optimizar juego" else "Optimizar Código AOT",
                                    fontSize = 10.sp,
                                    color = ac.ink,
                                    maxLines = 1
                                )
                            }
                            OutlinedButton(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(0.9f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                onClick = { vm.inspectGameFrametime(game) }
                            ) { Text(if (isBeginner) "Fluidez" else "Jank", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        }
                        if (aotCompilingPkg == game.packageName) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ac.accent)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            if (!isBeginner) {
                                OutlinedButton(
                                    enabled = canWrite && aotCompilingPkg != game.packageName,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = { vm.compileGameAot(game, "everything") }
                                ) { Text("AOT Full", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                                OutlinedButton(
                                    enabled = canWrite,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = { vm.applyGameIntervention(game, 90, "0.85") }
                                ) { Text("90 FPS · 0.85x", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            } else {
                                OutlinedButton(
                                    enabled = canWrite,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    onClick = { vm.applyGameMode(game, GameMode.STANDARD) }
                                ) { Text("Restaurar juego", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            }
                            Button(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ac.accentSoft, contentColor = ac.accent),
                                onClick = { vm.startApexGameSession(game) }
                            ) { Text(if (isBeginner) "Iniciar partida" else "Sesión Apex", fontSize = 11.sp, maxLines = 1) }
                        }
                        Text(
                            if (isBeginner) {
                                "Cada ajuste se guarda antes de aplicarse para que puedas restaurar el juego en un toque."
                            } else {
                                "Game Overlay nativo (device_config) sin deformar UI + respaldo proporcional wm size/density." +
                                    (game.aotCompiledMode?.let { " · AOT: $it" } ?: "")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                    }
                }
            )
        }
        if (detectedGames.isNotEmpty()) {
            item(key = "games_detected_title") {
                Text(
                    if (isBeginner) "Otros juegos detectados en el equipo" else "Detectados en este dispositivo (CATEGORY_GAME)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
            }
            items(detectedGames, key = { "det_${it.packageName}" }) { app ->
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.SemiBold, color = ac.ink)
                            if (!isBeginner) {
                                Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                            }
                        }
                        OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.addCustomGame(app.label, app.packageName) }) {
                            Text("Añadir", color = ac.accent)
                        }
                    }
                }
            }
        }
        if (!isBeginner) {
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
                            if (!isBeginner) {
                                Text(game.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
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
    selectedCategory: HerramientasCategory,
    onSelectCategory: (HerramientasCategory) -> Unit,
    onNavigateRoute: (AtlasRoute) -> Unit,
    onOpenJournal: () -> Unit,
    onOpenModules: () -> Unit
) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val bench by vm.benchmarkReport.collectAsState()
    val sensors by vm.sensors.collectAsState()
    val auditedApps by vm.auditedApps.collectAsState()
    val bankSession by vm.bankSession.collectAsState()
    val displayState by vm.displayState.collectAsState()
    val wmSummary by vm.wmSizeSummary.collectAsState()
    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
    val activeCategory = if (isBeginner && selectedCategory == HerramientasCategory.AVANZADO) {
        HerramientasCategory.PANTALLA
    } else {
        selectedCategory
    }

    var bankDurationMin by remember { mutableIntStateOf(30) }
    var resInput by remember { mutableStateOf("720x1600") }
    var dpiInput by remember { mutableStateOf("320") }
    var hidePin by remember { mutableStateOf("") }

    fun probeLabel(p: StorageProbeStatus): String = when (p) {
        StorageProbeStatus.VERIFIED_WITH_PROBE -> "Verificado con sonda"
        StorageProbeStatus.APPLIED_NO_PROBE -> "Aplicado sin sonda"
        StorageProbeStatus.PROBE_FAILED -> "Falló la sonda"
        StorageProbeStatus.NOT_APPLICABLE -> "Sin cambios"
    }

    val categoriesToShow = if (isBeginner) {
        listOf(HerramientasCategory.PANTALLA, HerramientasCategory.RENDIMIENTO, HerramientasCategory.APPS_Y_PERMISOS)
    } else {
        HerramientasCategory.entries
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                if (isBeginner) "Herramientas por categoría" else "Categorías del sistema",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
            Text(
                "Cada ajuste guarda estado anterior y ofrece restauración rápida.",
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categoriesToShow.forEach { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { onSelectCategory(cat) },
                        label = { Text(cat.label) },
                        colors = atlasChipColors()
                    )
                }
            }
        }

        if (activeCategory == HerramientasCategory.PANTALLA) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isBeginner) "Tamaño de pantalla y tamaño de letras (independientes)"
                        else "Resolución (wm size) y DPI (wm density) independientes",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(
                        "Cambiar la resolución jamás altera el tamaño de letras ni el Modo Banco, y viceversa. Cada cambio guarda el valor anterior para volver en un toque.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border)
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (isBeginner) "Resolución actual: ${displayState.resolutionOverride ?: wmSummary ?: "De fábrica"}"
                                    else "wm size: ${displayState.resolutionOverride ?: wmSummary ?: "nativa"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ink
                                )
                                Text(probeLabel(displayState.resolutionProbe), style = MaterialTheme.typography.labelSmall, color = ac.accent)
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BankModeAndDisplayManager.RESOLUTION_PRESETS.forEach { preset ->
                                    val selected = (displayState.resolutionOverride ?: "reset") == preset.resolutionValue
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            resInput = preset.resolutionValue
                                            if (canWrite) vm.applyResolutionIndependent(preset.resolutionValue)
                                        },
                                        label = { Text(if (isBeginner) preset.beginnerLabel else preset.label, fontSize = 11.sp) },
                                        colors = atlasChipColors()
                                    )
                                }
                            }
                            if (!isBeginner) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = resInput,
                                        onValueChange = { resInput = it },
                                        label = { Text("Ej. 720x1600") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        enabled = canWrite,
                                        onClick = { vm.applyResolutionIndependent(resInput) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                                    ) { Text("Aplicar", maxLines = 1) }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    enabled = canWrite,
                                    onClick = { vm.restorePreviousResolution() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Restaurar anterior", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                                OutlinedButton(
                                    enabled = canWrite,
                                    onClick = { vm.restoreResolutionFactory() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("De fábrica", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border)
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    if (isBeginner) "Tamaño de letras y botones: ${displayState.dpiOverride ?: "De fábrica"}"
                                    else "wm density: ${displayState.dpiOverride ?: "nativo"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ink
                                )
                                Text(probeLabel(displayState.dpiProbe), style = MaterialTheme.typography.labelSmall, color = ac.accent)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                listOf("320" to if (isBeginner) "Más contenido" else "320 DPI", "400" to if (isBeginner) "Equilibrado" else "400 DPI", "480" to if (isBeginner) "Letras grandes" else "480 DPI").forEach { (dpiVal, label) ->
                                    FilterChip(
                                        selected = displayState.dpiOverride?.toString() == dpiVal,
                                        onClick = {
                                            dpiInput = dpiVal
                                            if (canWrite) vm.applyDensityIndependent(dpiVal)
                                        },
                                        label = { Text(label, fontSize = 11.sp) },
                                        colors = atlasChipColors()
                                    )
                                }
                            }
                            if (!isBeginner) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = dpiInput,
                                        onValueChange = { dpiInput = it },
                                        label = { Text("Ej. 320") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        enabled = canWrite,
                                        onClick = { vm.applyDensityIndependent(dpiInput) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                                    ) { Text("Aplicar", maxLines = 1) }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    enabled = canWrite,
                                    onClick = { vm.restorePreviousDpi() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Restaurar anterior", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                                OutlinedButton(
                                    enabled = canWrite,
                                    onClick = { vm.restoreDpiFactory() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("De fábrica", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            }
                        }
                    }
                }
            }

            item {
                ApexOverlayAndCrosshairCard(
                    config = state.apexConfig,
                    onToggleOverlayDefault = { vm.setOverlayDefaultEnabled(it) },
                    onLaunchTestOverlay = { vm.launchTestOverlay() },
                    onStopOverlay = { vm.stopOverlayService() },
                    onOpenOverlayPermission = { vm.openOverlayPermissionSettings() },
                    onUpdateCrosshair = { enabled, style, colorHex, sizeDp ->
                        vm.updateCrosshairConfig(enabled, style, colorHex, sizeDp)
                    },
                    onToggleOledPixelShift = { vm.updateApexUltraFlags(oledPixelShiftEnabled = it) },
                    isBeginner = isBeginner
                )
            }

            item {
                FeatureCard(
                    id = "feat.night_display",
                    title = "Luz cálida / descanso visual",
                    description = if (isBeginner) "Suaviza los colores de la pantalla por la noche." else "Activa night_display_activated en pantallas compatibles.",
                    currentValue = snap.nightDisplayEnabled?.let { if (it) "Activa" else "Inactiva" } ?: "No expuesto",
                    normalParam = "Inactiva",
                    optimalParam = "Activa en noche",
                    risk = RiskLevel.SEGURO,
                    requirement = if (isBeginner) "Asistente activo" else "Shizuku UID 2000",
                    verifiedLabel = "Depende del teléfono",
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
                    id = "feat.show_touches",
                    title = "Mostrar toques",
                    description = "Útil para grabar pruebas o revisar dónde pulsas en la pantalla.",
                    currentValue = snap.showTouchesEnabled?.let { if (it) "Activado" else "Desactivado" } ?: "No expuesto",
                    normalParam = "Desactivado",
                    optimalParam = "Desactivado (uso normal)",
                    risk = RiskLevel.SEGURO,
                    requirement = if (isBeginner) "Asistente activo" else "Shizuku UID 2000",
                    verifiedLabel = if (isBeginner) "Reversible" else "Reversible P-S-E-V-J",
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
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (isBeginner) "Fluidez de pantalla y efectos" else "Frecuencia (Hz) y transparencias (Blur)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(
                        if (isBeginner) "Algunos fabricantes controlan estos efectos desde su propio menú si el cambio no surte efecto."
                        else "Panel activo: ${String.format(Locale.US, "%.1f", snap.refreshRateHz)} Hz · Blur: ${snap.crossWindowBlurEnabled ?: "no expuesto"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            onClick = { vm.applyWindowBlur(disable = true) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isBeginner) "Menos efectos" else "Sin blur", color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            enabled = canWrite,
                            shape = RoundedCornerShape(10.dp),
                            onClick = { vm.applyWindowBlur(disable = false) },
                            modifier = Modifier.weight(1f)
                        ) { Text(if (isBeginner) "Efectos normales" else "Restaurar blur", color = ac.inkMuted, maxLines = 1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(60 to if (isBeginner) "Ahorro" else "60 Hz", 90 to if (isBeginner) "Equilibrada" else "90 Hz", 120 to if (isBeginner) "Máxima" else "120 Hz").forEach { (hz, label) ->
                            val isCurrent = kotlin.math.abs(snap.refreshRateHz - hz.toFloat()) <= 4f
                            OutlinedButton(
                                enabled = canWrite,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f),
                                border = BorderStroke(1.dp, if (isCurrent) ac.accent else ac.border),
                                onClick = { vm.applyRefreshRate(hz) }
                            ) {
                                Text(label, fontSize = 11.sp, color = if (isCurrent) ac.accent else ac.ink, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (activeCategory == HerramientasCategory.RENDIMIENTO) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth(), onClick = { onNavigateRoute(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0)) }) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Liberar memoria RAM y archivos", fontWeight = FontWeight.SemiBold, color = ac.ink)
                            Text("Abre Limpiar para liberar memoria segura, cachés, duplicados y restos de apps.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        }
                        AtlasPillLabel("Ir a Limpiar", color = ac.accent, bgColor = ac.accentSoft)
                    }
                }
            }
            item {
                val antiConflict by vm.antiConflictWarning.collectAsState()
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (isBeginner) "Optimización segura del equipo" else "Optimización extrema sin root (verificable)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink,
                            modifier = Modifier.weight(1f)
                        )
                        AtlasPillLabel("Reversible", color = ac.accent, bgColor = ac.accentSoft)
                    }
                    antiConflict?.let { warn ->
                        Text(AntiJargon.humanizeForBeginners(warn, isBeginner), style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyCachedAppsFreezer("enabled") }) { Text(if (isBeginner) "Pausar fondo" else "Freezer ON", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyCachedAppsFreezer("device_default") }) { Text(if (isBeginner) "Fondo normal" else "Freezer Auto", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyFixedPerformanceMode(true) }) { Text(if (isBeginner) "Potencia fija" else "Perf Fijo", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.runTrimCaches() }) { Text("Temporales", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.runBgDexoptJob() }) { Text(if (isBeginner) "Optimizar apps" else "ART (90 s)", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp), onClick = { vm.applyLowPowerMode(snap.lowPowerEnabled != true) }) { Text("Ahorro", fontSize = 11.sp, color = ac.inkMuted, maxLines = 1) }
                    }
                }
            }
            item {
                FeatureCard(
                    id = "feat.fstrim",
                    title = if (isBeginner) "Ordenar memoria flash" else "Mantenimiento TRIM (sm fstrim)",
                    description = if (isBeginner) "Ordena bloques libres del almacenamiento cuando el teléfono está fresco (≤38 °C) y con batería suficiente." else "Optimiza bloques libres de almacenamiento flash. Exige temp ≤38 °C y batería ≥30% o cargando.",
                    currentValue = "Temp ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat ${snap.batteryPct}%",
                    normalParam = "No ejecutado",
                    optimalParam = "Periódico con guardas",
                    risk = RiskLevel.AVANZADO,
                    requirement = if (isBeginner) "Guarda térmica" else "Shizuku UID 2000 + guardas",
                    verifiedLabel = "Protegido por guarda térmica",
                    checked = false,
                    isFavorite = "feat.fstrim" in state.favoriteFeatureIds,
                    onToggleFavorite = { vm.toggleFavorite("feat.fstrim") },
                    onToggle = {},
                    onApply = { vm.runFstrimWithRetry(autoScheduleOnHot = true) },
                    extraContent = {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (state.fstrimRetryWhenCool) "Reintento pendiente al enfriar (≤38 °C)" else "Reintentar automático al enfriar",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (state.fstrimRetryWhenCool) ac.warn else ac.inkMuted,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(checked = state.fstrimRetryWhenCool, colors = atlasSwitchColors(), onCheckedChange = { vm.setFstrimRetryWhenCool(it) })
                        }
                    },
                    onOpenJournal = onOpenJournal,
                    enabled = canWrite
                )
            }
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(if (isBeginner) "Prueba rápida del teléfono (Benchmark)" else "Laboratorio CPU / IO (medición real)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text(
                        bench?.summary?.let { AntiJargon.humanizeForBeginners(it, isBeginner) } ?: "Pulsa Ejecutar para medir rapidez de cálculo y espacio disponible.",
                        fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Button(
                        onClick = { vm.runMicroBenchmark() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                    ) { Text("Ejecutar prueba") }
                }
            }
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Sensores hardware reales (${sensors.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    if (sensors.isEmpty()) {
                        Text("No expuestos por el dispositivo.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    } else {
                        sensors.take(if (isBeginner) 8 else sensors.size).forEach { s ->
                            Text("• $s", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        }
                    }
                }
            }
        }

        if (activeCategory == HerramientasCategory.APPS_Y_PERMISOS) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Modo Banco temporal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                        AtlasPillLabel(
                            text = if (bankSession?.active == true) "Activo" else "Listo",
                            color = if (bankSession?.active == true) ac.ok else ac.accent,
                            bgColor = if (bankSession?.active == true) ac.okSoft else ac.accentSoft
                        )
                    }
                    Text(
                        if (isBeginner) "Pausa ventanas flotantes y ajustes de juego mientras usas tus apps de banco. Al salir vuelve todo como estaba y jamás cambia tamaño de pantalla ni letras."
                        else "Suspende overlay/HUD, mira, automatización zero-touch, DND y fixed-perf con snapshot reversible. JAMÁS modifica wm size ni wm density.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    if (bankSession?.active == true) {
                        val remainingMin = ((bankSession!!.expiresAtMs - System.currentTimeMillis()).coerceAtLeast(0L) / 60_000L)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ac.okSoft,
                            border = BorderStroke(1.dp, ac.ok.copy(alpha = 0.4f))
                        ) {
                            Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Modo Banco activo (~${remainingMin} min restantes). Pantalla y letras intactas.", style = MaterialTheme.typography.bodySmall, color = ac.ok, modifier = Modifier.weight(1f))
                                TextButton(onClick = { vm.exitBankMode() }) { Text("Salir y restaurar", color = ac.ink, fontWeight = FontWeight.SemiBold) }
                            }
                        }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(15, 30, 60).forEach { mins ->
                                FilterChip(selected = bankDurationMin == mins, onClick = { bankDurationMin = mins }, label = { Text("$mins min") }, colors = atlasChipColors())
                            }
                        }
                        Button(
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            onClick = { vm.activateEmergencyBankMode(bankDurationMin) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Activar Modo Banco ($bankDurationMin min)", fontWeight = FontWeight.SemiBold) }
                    }
                }
            }
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Control de aplicaciones instaladas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onNavigateRoute(AtlasRoute(AtlasTab.AUDITORIA)) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            modifier = Modifier.weight(1f)
                        ) { Text("Permisos por app", fontSize = 12.sp, maxLines = 1) }
                        OutlinedButton(
                            onClick = { onNavigateRoute(AtlasRoute(AtlasTab.LISTAS)) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Acciones permitidas", fontSize = 12.sp, color = ac.ink, maxLines = 1) }
                    }
                }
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
                    onFreeHibernationNow = { vm.freeHibernationAppsNow() },
                    isBeginner = isBeginner
                )
            }
            item {
                ApexUltraSessionControlsCard(
                    config = state.apexConfig,
                    hasDndPolicyAccess = vm.hasNotificationPolicyAccess(),
                    onToggleWifiLowLatency = { vm.updateApexUltraFlags(wifiLowLatencyEnabled = it) },
                    onToggleDndPolicyInGame = { vm.updateApexUltraFlags(dndPolicyInGameEnabled = it) },
                    onTogglePreferGameOverlay = { vm.updateApexUltraFlags(preferNativeGameOverlay = it) },
                    onOpenDndPolicySettings = { vm.openNotificationPolicySettings() },
                    isBeginner = isBeginner
                )
            }
            item {
                ContextualAutomationCard(
                    rules = state.contextualRules,
                    onToggleRule = { id, enabled -> vm.toggleContextualRule(id, enabled) }
                )
            }
            item {
                FeatureCard(
                    id = "feat.wifi_throttle",
                    title = "Limitación escaneo Wi-Fi",
                    description = "Reduce el escaneo continuo en segundo plano para ahorrar batería.",
                    currentValue = snap.wifiScanThrottleEnabled?.let { if (it) "Activado" else "Desactivado" } ?: "No expuesto",
                    normalParam = "Activado",
                    optimalParam = "Activado",
                    risk = RiskLevel.SEGURO,
                    requirement = if (isBeginner) "Asistente activo" else "Shizuku UID 2000",
                    verifiedLabel = if (isBeginner) "Reversible" else "Reversible P-S-E-V-J",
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
                            listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "1"), RiskLevel.SEGURO,
                            verifyArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"), expectedOutput = "1",
                            rollbackArgv = listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "0")
                        )
                    },
                    onRestore = {
                        vm.executeValidatedFeatureCommand(
                            "feat.wifi_throttle", "Restaurar escaneo Wi-Fi → 0", "atlas.wifi_scan_throttle",
                            listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "0"), RiskLevel.SEGURO,
                            verifyArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"), expectedOutput = "0",
                            rollbackArgv = listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "1")
                        )
                    },
                    onOpenJournal = onOpenJournal,
                    enabled = canWrite
                )
            }
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Ocultar ajustes delicados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                        AtlasPillLabel(
                            text = if (state.sensitiveSettingsHidden) "Ocultos" else "Visibles",
                            color = if (state.sensitiveSettingsHidden) ac.warn else ac.ok,
                            bgColor = if (state.sensitiveSettingsHidden) ac.warnSoft else ac.okSoft
                        )
                    }
                    Text(
                        "Protege con PIN los controles de reinicio de red e interfaz para evitar toques accidentales.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = hidePin,
                            onValueChange = { hidePin = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("PIN (mín. 4 dígitos)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            onClick = {
                                vm.toggleSensitiveSettingsHidden(!state.sensitiveSettingsHidden, hidePin)
                                hidePin = ""
                            }
                        ) { Text(if (state.sensitiveSettingsHidden) "Mostrar" else "Ocultar") }
                    }
                }
            }
        }

        if (!isBeginner && activeCategory == HerramientasCategory.AVANZADO) {
            item {
                val netProto by vm.networkProtocols.collectAsState()
                val lowLevel by vm.lowLevelReport.collectAsState()
                val dnsLat by vm.dnsLatenciesMs.collectAsState()
                val oemEntries by vm.oemSettings.collectAsState()
                val oemScanning by vm.oemScanning.collectAsState()
                var confirmWifiRestart by remember { mutableStateOf(false) }
                var confirmDataRestart by remember { mutableStateOf(false) }
                var confirmSystemUi by remember { mutableStateOf(false) }
                var pendingDns by remember { mutableStateOf<DnsProfileSpec?>(null) }

                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OemScannerCard(entries = oemEntries, scanning = oemScanning, onScan = { q -> vm.scanOemSettings(q) })

                    if (!state.sensitiveSettingsHidden) {
                        AtlasCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Reinicios de red e interfaz (UID 2000)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), onClick = { confirmWifiRestart = true }, modifier = Modifier.weight(1f)) { Text("Reiniciar Wi-Fi", color = ac.warn, maxLines = 1) }
                                OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), onClick = { confirmDataRestart = true }, modifier = Modifier.weight(1f)) { Text("Reiniciar datos", color = ac.warn, maxLines = 1) }
                            }
                            OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), onClick = { confirmSystemUi = true }, modifier = Modifier.fillMaxWidth()) {
                                Text("Restablecer SystemUI (Requiere root en OEM)", color = ac.ink, maxLines = 1)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(enabled = canWrite, shape = RoundedCornerShape(10.dp), onClick = { vm.collapseStatusBarShade() }, modifier = Modifier.weight(1f)) { Text("Contraer cortina", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) } }, modifier = Modifier.weight(1f)) { Text("Pantalla", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            }
                        }
                    } else {
                        AtlasCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Controles delicados ocultos por PIN. Desbloquéalos desde Apps y permisos.", style = MaterialTheme.typography.bodySmall, color = ac.warn)
                        }
                    }

                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("DNS por situación (10 perfiles)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text("Solo lectura si no hay Shizuku. Hostname redactado por defecto.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.measureAllDnsLatencies() }) { Text("Medir", color = ac.accent) }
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
                                Row(modifier = Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(profile.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                                        Text("${profile.situation}${if (lat != null) " · ${lat} ms" else ""} — ${profile.plainDescription}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                    }
                                    TextButton(enabled = canWrite, onClick = { pendingDns = profile }) { Text(if (active) "Activo" else "Aplicar", color = ac.accent) }
                                }
                            }
                        }
                    }

                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Protocolos de red y CPU/zRAM (solo lectura)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text("Transporte: ${netProto.transport} · VPN: ${if (netProto.vpnActive) "Activa" else "No"} · DoT: ${netProto.privateDnsMode}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        Text("CPU governor: ${lowLevel.cpuGovernor} · ${lowLevel.cpuFreqRangeMhz}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        Text("zRAM: ${lowLevel.zramStatus} · HWUI: ${lowLevel.hwuiBackend}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }

                    AtlasCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenModules) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Complementos declarativos", fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text("Consulta los contratos SHA-256 verificados.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                            }
                            AtlasPillLabel("Abrir", color = ac.accent, bgColor = ac.accentSoft)
                        }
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
                        text = { Text("Alternativa segura sin root: «Contraer cortina» o Accesibilidad. ${vm.oemProfile.systemUiRestartNote}") },
                        confirmButton = { Button(colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), onClick = { confirmSystemUi = false; vm.resetSystemUiAndNavigation() }) { Text("Intentar pkill") } },
                        dismissButton = { TextButton(onClick = { confirmSystemUi = false }) { Text("Cancelar", color = ac.inkMuted) } }
                    )
                }
                pendingDns?.let { target ->
                    val replacesPrivate = EffectVerifier.shouldConfirmPrivateDnsOverride(null, snap.privateDnsHost, target.mode)
                    AlertDialog(
                        containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
                        onDismissRequest = { pendingDns = null },
                        title = { Text(if (replacesPrivate) "Atención: tienes DNS privado activo" else "Cambiar DNS privado") },
                        text = { Text("¿Aplicar el perfil «${target.name}»? Se guardará tu DNS anterior en el Diario.") },
                        confirmButton = {
                            Button(
                                colors = ButtonDefaults.buttonColors(containerColor = if (replacesPrivate) ac.warn else ac.accent, contentColor = ac.accentInk),
                                onClick = {
                                    vm.applyDnsProfile(target, confirmDisablePrivateDns = replacesPrivate)
                                    pendingDns = null
                                }
                            ) { Text("Aplicar DNS") }
                        },
                        dismissButton = { TextButton(onClick = { pendingDns = null }) { Text("Cancelar", color = ac.inkMuted) } }
                    )
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun IaScreen(vm: AtlasViewModel, onNavigateRoute: (AtlasRoute) -> Unit) {
    val ac = LocalAtlasColors.current
    val state by vm.persistedState.collectAsState()
    val insight by vm.aiInsight.collectAsState()
    var input by remember { mutableStateOf("") }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "Centro Lilith",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
            Text(
                "Desde aquí accedes a complementos, tu teléfono, diario de cambios y permisos.",
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AtlasCard(modifier = Modifier.weight(1f), onClick = { onNavigateRoute(AtlasRoute(AtlasTab.MODULOS)) }) {
                    Text("Complementos", fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Packs comprobados", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                AtlasCard(modifier = Modifier.weight(1f), onClick = { onNavigateRoute(AtlasRoute(AtlasTab.SISTEMA)) }) {
                    Text("Mi teléfono", fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Temas, copias y guía", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                AtlasCard(modifier = Modifier.weight(1f), onClick = { onNavigateRoute(AtlasRoute(AtlasTab.DIARIO)) }) {
                    Text("Diario", fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Deshacer cambios", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                AtlasCard(modifier = Modifier.weight(1f), onClick = { onNavigateRoute(AtlasRoute(AtlasTab.AUDITORIA)) }) {
                    Text("Comprobaciones", fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("Permisos por app", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
            }
        }
        item {
            AgentAutonomyCard(
                mode = state.aiAutonomyMode,
                onSelectMode = { mode -> vm.setAgentAutonomyMode(mode) }
            )
        }
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (isBeginner) "Lilith IA local (sin claves ni internet)" else "IA neuronal local (sin API key)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                insight?.let {
                    Text("Estado actual: ${it.score}/100 · Perfil sugerido: «${it.recommendedProfileId}»", fontWeight = FontWeight.Medium, color = ac.accent)
                    Text(AntiJargon.humanizeForBeginners(it.reason, isBeginner), style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    if (!isBeginner) {
                        Text("Tendencias: ${it.trendSummary}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, color = ac.ink)
                    }
                    if (!it.heavyInferenceAllowed) {
                        Text("Guarda térmica: análisis pesado en pausa (>38 °C).", style = MaterialTheme.typography.bodySmall, color = ac.danger)
                    }
                    if (it.anomalyDetected) {
                        Text("Aviso detectado: revisa temperatura, memoria o espacio libre.", style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.recordAiHelpfulVote(true) }) { Text("Esto ayudó", color = ac.ink) }
                    OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.recordAiHelpfulVote(false) }) { Text("No ayudó", color = ac.ink) }
                    TextButton(onClick = { vm.resetAiWeights() }) { Text("Restaurar aprendizaje", color = ac.inkMuted) }
                }
                if (!isBeginner) {
                    Text("Pesos locales: ${state.aiWeights.samplesSeen} muestras · +${state.aiWeights.helpfulVotes} / -${state.aiWeights.unhelpfulVotes}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ac.inkMuted)
                }
            }
        }

        item {
            Text("Nivel de ayuda", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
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
                Text("Chat local con Lilith", fontWeight = FontWeight.SemiBold, color = ac.ink)
                if (state.aiChatHistory.isEmpty()) {
                    Text("Prueba escribir: «optimiza», «perfil jugar», «ahorro batería», «temperatura» o «ayuda».", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                } else {
                    state.aiChatHistory.takeLast(8).forEach { msg ->
                        Text(
                            "${if (msg.role == "user") "Tú" else "Lilith"}: ${AntiJargon.humanizeForBeginners(msg.text, isBeginner)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.role == "user") ac.ink else ac.accent
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Escribe a Lilith") },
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
            }
        }

        if (!isBeginner) {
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
                    Text("IA online opcional (3 pasos)", fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text("1. Elegir proveedor: Gemini / Groq / OpenAI / compatible.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("2. Guardar clave cifrada en Android Keystore (nunca en texto plano ni enviada sin confirmar).", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("3. Confirmación explícita antes de cada envío, sin datos personales.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("Actual: ${state.onlineAiConfig.provider} · Confirmar siempre: ${if (state.onlineAiConfig.confirmBeforeEverySend) "Sí" else "No"}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace, color = ac.accent)
                }
                Spacer(Modifier.height(20.dp))
            }
        } else {
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun ModulosListasScreen(vm: AtlasViewModel) {
    val ac = LocalAtlasColors.current
    val state by vm.persistedState.collectAsState()
    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    var subTab by remember { mutableIntStateOf(0) }
    var newPrefix by remember { mutableStateOf("settings put global") }
    var newSub by remember { mutableStateOf("") }
    var pendingUnlock by remember { mutableStateOf<BlacklistEntry?>(null) }
    var confirmChecked by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val allowLabel = if (isBeginner) "Permitidas" else "Lista blanca"
            val blockLabel = if (isBeginner) "Protegidas" else "Lista negra"
            if (subTab == 0) {
                Button(onClick = { subTab = 0 }, colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text(allowLabel) }
                OutlinedButton(onClick = { subTab = 1 }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text(blockLabel, color = ac.ink) }
            } else {
                OutlinedButton(onClick = { subTab = 0 }, shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text(allowLabel, color = ac.ink) }
                Button(onClick = { subTab = 1 }, colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), shape = RoundedCornerShape(10.dp), modifier = Modifier.weight(1f)) { Text(blockLabel) }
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
                        if (!isBeginner) {
                            OutlinedTextField(value = newPrefix, onValueChange = { newPrefix = it }, label = { Text("Prefijo exacto") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            OutlinedTextField(value = newSub, onValueChange = { newSub = it }, label = { Text("Subcomando") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        } else {
                            Text("Acciones seguras que Atlas Core tiene permitidas en tu teléfono.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!isBeginner) {
                                Button(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                                    onClick = {
                                        if (newSub.isNotBlank()) {
                                            vm.addAllowlistRule(newPrefix, newSub, "validado")
                                            newSub = ""
                                        }
                                    }
                                ) { Text("Añadir regla") }
                            }
                            OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.restoreFactoryAllowlist() }) { Text("Restaurar de fábrica", color = ac.ink) }
                        }
                    }
                }
                items(state.allowlist, key = { it.id }) { rule ->
                    AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = rule.enabled) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(AntiJargon.humanizeForBeginners(rule.description, isBeginner), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text(
                                    if (isBeginner) "Nivel: ${rule.risk.label}" else "${rule.risk.label} · ${rule.prefix} ${rule.subcommand}".trim(),
                                    fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted
                                )
                            }
                            Switch(checked = rule.enabled, colors = atlasSwitchColors(), onCheckedChange = { vm.toggleAllowlistRule(rule.id, it) })
                        }
                    }
                }
                item {
                    Text(
                        "Créditos: John (Arquitecto) · Lilith (IA local) · Atlas Core v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted,
                        modifier = Modifier.padding(top = 6.dp)
                    )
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
                                Text(entry.target, fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text(AntiJargon.humanizeForBeginners(entry.reason, isBeginner), style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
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
    val state by vm.persistedState.collectAsState()
    val apps by vm.auditedApps.collectAsState()
    val snap by vm.snapshot.collectAsState()
    val dozeWl by vm.dozeWhitelist.collectAsState()
    var filter by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(18) }
    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU
    val filtered = remember(apps, filter, isBeginner) {
        apps.filter {
            filter.isBlank() || it.label.contains(filter, ignoreCase = true) || (!isBeginner && it.packageName.contains(filter, ignoreCase = true))
        }
    }
    val pageItems = remember(filtered, visibleCount) { filtered.take(visibleCount) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "audit_header") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isBeginner) "Permisos por aplicación" else "Apps y permisos reales",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    enabled = canWrite,
                    onClick = { vm.restoreAppsToFactory() },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text("Restaurar de fábrica", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                }
            }
            Text(
                if (isBeginner) {
                    "Mostrando ${pageItems.size} de ${filtered.size} apps. Puedes limitar el fondo, ajustar ahorro en reposo o pausar apps secundarias sin dañar el teléfono."
                } else {
                    "Mostrando ${pageItems.size} de ${filtered.size} apps. Standby = limitar uso en reposo; AppOps = fondo; Doze+ = excepción batería; Congelar = pausar app."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it; visibleCount = 18 },
                label = { Text(if (isBeginner) "Filtrar aplicación" else "Filtrar app o paquete") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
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
                    if (isWhitelisted) AtlasPillLabel(if (isBeginner) "Batería libre" else "Doze+", color = ac.warn, bgColor = ac.warnSoft)
                    if (app.criticalExcluded) AtlasPillLabel("Protegida", color = ac.ok, bgColor = ac.okSoft)
                }
                if (!isBeginner) {
                    Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }
                Text(
                    if (isBeginner) {
                        "Permisos sensibles: ${app.requestedDangerousCount} · Inicio automático: ${if (app.hasBootCompleted) "Sí" else "No"}" +
                            if (app.criticalExcluded) " · Protegida por seguridad" else ""
                    } else {
                        "Permisos sensibles: ${app.requestedDangerousCount} · BOOT_COMPLETED: ${if (app.hasBootCompleted) "Sí" else "No"}" +
                            if (app.criticalExcluded) " · Excluida por seguridad" else ""
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                if (!app.criticalExcluded) {
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.applyAppStandbyBucket(app.packageName, "rare") }
                        ) { Text(if (isBeginner) "Reposo" else "Standby", fontSize = 10.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.applyAppBgRestriction(app.packageName, allow = false) }
                        ) { Text(if (isBeginner) "Fondo" else "AppOps", fontSize = 10.sp, color = ac.warn, maxLines = 1) }
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.toggleDozeWhitelist(app.packageName, whitelist = !isWhitelisted) }
                        ) {
                            Text(
                                if (isBeginner) {
                                    if (isWhitelisted) "Ahorro sí" else "Batería+"
                                } else {
                                    if (isWhitelisted) "-Doze" else "+Doze"
                                },
                                fontSize = 10.sp,
                                color = ac.accent,
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            enabled = canAct,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.toggleAppFrozen(app.packageName, freeze = true) }
                        ) { Text(if (isBeginner) "Pausar" else "Congelar", fontSize = 10.sp, color = ac.danger, maxLines = 1) }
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
    val state by vm.persistedState.collectAsState()
    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    var decryptedPreview by remember { mutableStateOf<String?>(null) }
    var expandedEntryId by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(bottom = 32.dp),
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
                    Text(
                        if (isBeginner) "Resumen simple de cada cambio para poder deshacerlo cuando quieras."
                        else "Historial cifrado AES-256-GCM con sondas reales y rollback.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                if (!isBeginner) {
                    OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { vm.verifyJournalIntegrity() }) { Text("Verificar", color = ac.accent) }
                }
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
                ) { Text("Comprobar estado", color = ac.accent, maxLines = 1, fontSize = 12.sp) }
                OutlinedButton(
                    enabled = entries.isNotEmpty(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (entries.isNotEmpty()) ac.danger.copy(alpha = 0.6f) else ac.border),
                    onClick = { showClearDialog = true },
                    modifier = Modifier.weight(1f)
                ) { Text("Limpiar diario", color = if (entries.isNotEmpty()) ac.danger else ac.inkMuted, maxLines = 1, fontSize = 12.sp) }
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
                        "Sin registros en el diario. Cuando apliques un ajuste, aquí verás qué cambió en lenguaje claro.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ac.inkMuted
                    )
                }
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                val isTrimLike = entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE ||
                    entry.probeStatus == StorageProbeStatus.PROBE_FAILED ||
                    entry.command.contains("fstrim", ignoreCase = true)
                val trimInfo = if (isTrimLike) AntiJargon.formatStorageTrimStatus(entry.probeStatus, isBeginner) else null
                val badgeLabel = if (isBeginner) {
                    AntiJargon.beginnerJournalStatusLabel(entry.status, entry.probeStatus)
                } else {
                    when (entry.probeStatus) {
                        StorageProbeStatus.APPLIED_NO_PROBE -> "APPLIED_NO_PROBE"
                        StorageProbeStatus.PROBE_FAILED -> "PROBE_FAILED"
                        else -> entry.status.name
                    }
                }
                val isOk = entry.status.name.contains("OK") && entry.probeStatus != StorageProbeStatus.APPLIED_NO_PROBE
                val badgeColor = when {
                    entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE -> ac.warn
                    isOk -> ac.ok
                    else -> ac.danger
                }
                val badgeBg = when {
                    entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE -> ac.warnSoft
                    isOk -> ac.okSoft
                    else -> ac.dangerSoft
                }
                val expanded = expandedEntryId == entry.id

                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("#${entry.seq} · ${entry.risk.label}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        AtlasPillLabel(badgeLabel, color = badgeColor, bgColor = badgeBg)
                    }
                    Text(AntiJargon.humanizeForBeginners(entry.action, isBeginner), fontWeight = FontWeight.SemiBold, color = ac.ink)
                    val summaryText = trimInfo?.summary ?: AntiJargon.humanizeForBeginners(entry.diagnosticDetail, isBeginner)
                    if (summaryText.isNotBlank()) {
                        Text(summaryText, style = MaterialTheme.typography.bodySmall, color = if (entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE) ac.warn else ac.inkMuted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (entry.reversible && !entry.rolledBack) {
                            TextButton(onClick = { vm.rollbackEntry(entry) }) { Text("Deshacer", color = ac.warn) }
                        }
                        if (!isBeginner) {
                            TextButton(onClick = { expandedEntryId = if (expanded) null else entry.id }) {
                                Text(if (expanded) "Ocultar detalle técnico" else "Ver detalle técnico", color = ac.accent)
                            }
                        }
                    }
                    if (!isBeginner && expanded) {
                        HorizontalDivider(color = ac.border)
                        Text("cmd: ${entry.command}${entry.exitCode?.let { " · exit=$it" } ?: ""} · probe=${entry.probeStatus.name}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        entry.steps.forEach { st ->
                            Text("• [${st.phase}:${st.status}] ${st.detail}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        }
                        Text("SHA-256: ${entry.hash.take(24)}…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        TextButton(onClick = { decryptedPreview = vm.decryptJournalPayload(entry) }) { Text("Descifrar AES-256", color = ac.accent) }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    if (showClearDialog) {
        var confirmClearJournalCheck by remember { mutableStateOf(false) }
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { showClearDialog = false },
            title = { Text("Limpiar diario (No se puede deshacer)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Se borrarán permanentemente los ${entries.size} registros del historial. NO se borra tu copia de ajustes, perfiles ni una partida activa.",
                        color = ac.ink
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmClearJournalCheck, onCheckedChange = { confirmClearJournalCheck = it })
                        Text("Entiendo que borrar el historial no se puede deshacer.", color = ac.ink, style = MaterialTheme.typography.bodySmall)
                    }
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
                    ) { Text("Exportar antes (opcional)", color = ac.accent) }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmClearJournalCheck,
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
    val allParity = remember { vm.allParityRows() }
    var themeName by remember { mutableStateOf("") }
    var showFullResetDialog by remember { mutableStateOf(false) }
    var confirmFullResetCheck by remember { mutableStateOf(false) }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            ThemeSelectorCard(
                selectedPalette = if (state.useV4ExpressiveTheme && state.activeCustomThemeId == null) state.v4Palette else null,
                oledBlack = state.oledBlackEnabled,
                adaptiveAccent = state.adaptiveAccentEnabled,
                onSelectPalette = { palette -> vm.setV4Palette(palette) },
                onToggleOled = { enabled -> vm.setOledBlack(enabled) },
                onToggleAdaptive = { enabled -> vm.setAdaptiveAccent(enabled) }
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Temas y apariencia", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = { vm.restoreThemeFactory() }, shape = RoundedCornerShape(10.dp)) {
                    Text("Tema de fábrica", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = state.uxMode == UxMode.PRINCIPIANTE, onClick = { vm.setUxMode(UxMode.PRINCIPIANTE) }, label = { Text("Principiante") }, colors = atlasChipColors())
                FilterChip(selected = state.uxMode == UxMode.AVANZADO, onClick = { vm.setUxMode(UxMode.AVANZADO) }, label = { Text("Avanzado") }, colors = atlasChipColors())
                FilterChip(selected = state.languageCode == "es", onClick = { vm.setLanguage("es") }, label = { Text("ES") }, colors = atlasChipColors())
                FilterChip(selected = state.languageCode == "en", onClick = { vm.setLanguage("en") }, label = { Text("EN") }, colors = atlasChipColors())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = state.darkModeOverride == null, onClick = { vm.setDarkModeOverride(null) }, label = { Text("Auto tema") }, colors = atlasChipColors())
                FilterChip(selected = state.darkModeOverride == false, onClick = { vm.setDarkModeOverride(false) }, label = { Text("Claro") }, colors = atlasChipColors())
                FilterChip(selected = state.darkModeOverride == true, onClick = { vm.setDarkModeOverride(true) }, label = { Text("Oscuro") }, colors = atlasChipColors())
            }
            Text("Bordes redondeados: ${state.cornerRadiusDp} dp", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            Slider(
                value = state.cornerRadiusDp.toFloat(),
                onValueChange = { vm.setCornerRadius(it.toInt()) },
                valueRange = 6f..28f,
                colors = SliderDefaults.colors(thumbColor = ac.accent, activeTrackColor = ac.accent)
            )
            Text("Tamaño de texto en la app: ${String.format(Locale.US, "%.2f", state.fontScale)}x", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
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
            val selected = !state.useV4ExpressiveTheme && state.activeCustomThemeId == null && state.themePreset == preset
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
                val selected = !state.useV4ExpressiveTheme && state.activeCustomThemeId == custom.id
                AtlasCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = selected,
                    onClick = { vm.applyCustomTheme(custom) }
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(custom.name, fontWeight = FontWeight.SemiBold, color = ac.ink)
                            Text("${custom.basePreset.displayName} · ${custom.cornerRadiusDp}dp", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        }
                        if (selected) {
                            AtlasPillLabel(text = "Activo", color = ac.accent, bgColor = ac.accentSoft)
                        }
                    }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            Text("Respaldo y modo seguro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
            if (!isBeginner) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UpdateChannel.entries.forEach { ch ->
                        FilterChip(selected = state.updateChannel == ch, onClick = { vm.setUpdateChannel(ch) }, label = { Text(ch.label) }, colors = atlasChipColors())
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Modo seguro (desactiva complementos experimentales)", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted, modifier = Modifier.weight(1f))
                Switch(checked = state.safeModeEnabled, colors = atlasSwitchColors(), onCheckedChange = { vm.setSafeMode(it) })
            }
            var backupPwd by remember { mutableStateOf("") }
            var importRaw by remember { mutableStateOf("") }
            var previewSummary by remember { mutableStateOf<String?>(null) }
            var verifiedRestoreJson by remember { mutableStateOf<String?>(null) }
            var qrPayloadText by remember { mutableStateOf("") }

            if (!isBeginner) {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Presupuesto de rendimiento en vivo", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                    Text(vm.getMemoryBudgetSummary(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Copia de seguridad automática", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted, modifier = Modifier.weight(1f))
                Switch(checked = state.autoBackupEnabled, colors = atlasSwitchColors(), onCheckedChange = { vm.setAutoBackup(it) })
            }
            OutlinedTextField(
                value = backupPwd,
                onValueChange = { backupPwd = it },
                label = { Text(if (isBeginner) "Contraseña para proteger copia (opcional)" else "Contraseña respaldo AES-GCM (opcional)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedButton(
                shape = RoundedCornerShape(10.dp),
                onClick = {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = if (isBeginner) "text/plain" else "application/json"
                        putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Respaldo v${BuildConfig.VERSION_NAME}")
                        putExtra(Intent.EXTRA_TEXT, vm.exportEncryptedBackup(backupPwd))
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, "Exportar respaldo")) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isBeginner) {
                        if (backupPwd.isBlank()) "Guardar copia de seguridad" else "Guardar copia protegida"
                    } else {
                        if (backupPwd.isBlank()) "Exportar respaldo JSON" else "Exportar respaldo cifrado AES-256-GCM"
                    },
                    color = ac.accent
                )
            }
            OutlinedTextField(value = importRaw, onValueChange = { importRaw = it }, label = { Text("Pegar copia para revisar antes de restaurar") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = {
                    val p = vm.previewBackup(importRaw, backupPwd)
                    previewSummary = p.summary
                    verifiedRestoreJson = if (p.valid) p.payloadJson else null
                }) { Text("Revisar", color = ac.ink) }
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

            if (!isBeginner) {
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = ac.border)
                Text("Tema propio por código QR (payload)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                OutlinedTextField(value = qrPayloadText, onValueChange = { qrPayloadText = it }, label = { Text("atlascore-theme://v1/…") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(shape = RoundedCornerShape(10.dp), onClick = { qrPayloadText = vm.exportActiveThemeQrPayload() }) { Text("Generar QR", color = ac.ink) }
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        onClick = { if (vm.importThemeQrPayload(qrPayloadText)) qrPayloadText = "" }
                    ) { Text("Importar QR") }
                }
            }
        }

        if (!isBeginner) {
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
                        if (isBeginner) "Permiso para que los ajustes permanezcan" else "Permisos avanzados y AxManager",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasPillLabel(
                        text = if (snap.hasWriteSecureSettings) "Listo" else "Pendiente",
                        color = if (snap.hasWriteSecureSettings) ac.ok else ac.warn,
                        bgColor = if (snap.hasWriteSecureSettings) ac.okSoft else ac.warnSoft
                    )
                }
                Text(
                    if (isBeginner) {
                        if (snap.hasWriteSecureSettings) "Concedido: el teléfono recuerda tus cambios seguros."
                        else "Si el asistente está activo, puedes conceder este permiso en un toque para evitar repetir pasos."
                    } else {
                        "WRITE_SECURE_SETTINGS: ${if (snap.hasWriteSecureSettings) "Concedido (fallback sin binder para escalas/ajustes)." else "Pendiente. Concédelo en 1 toque vía Shizuku o con ADB."}"
                    },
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
                        if (snap.hasWriteSecureSettings) "Permiso permanente concedido"
                        else if (isBeginner) "Conceder permiso en 1 toque"
                        else "Conceder vía Shizuku (1 toque)",
                        maxLines = 1
                    )
                }
                if (!isBeginner) {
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
                }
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

        // ---- Module G: Actionable OEM permissions ----
        item {
            val oemPerms by vm.oemPermissions.collectAsState()
            val brandLabel = remember { OemPermissionGuides.detectManufacturerLabel() }
            LaunchedEffect(Unit) {
                if (oemPerms.isEmpty()) vm.refreshOemPermissions()
            }
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (isBeginner) "Permisos para tu teléfono" else "Guía OEM accionable",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink
                        )
                        Text(brandLabel, style = MaterialTheme.typography.labelSmall, color = ac.accent)
                    }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { vm.refreshOemPermissions() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Actualizar", color = ac.ink, maxLines = 1) }
                }
                Text(
                    if (isBeginner) "Comprobamos los permisos reales de tu equipo para que nada se cierre por sorpresa."
                    else "Sondas reales: PowerManager, Settings.canDrawOverlays, ENABLED_ACCESSIBILITY_SERVICES. Inicio automático marcado honestamente como no verificable por API.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                oemPerms.forEach { perm ->
                    val badgeColor = when (perm.state) {
                        RealPermissionState.GRANTED -> ac.ok
                        RealPermissionState.DENIED -> ac.warn
                        RealPermissionState.NOT_VERIFIABLE -> ac.inkMuted
                    }
                    val badgeBg = when (perm.state) {
                        RealPermissionState.GRANTED -> ac.okSoft
                        RealPermissionState.DENIED -> ac.warnSoft
                        RealPermissionState.NOT_VERIFIABLE -> ac.surface2
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border)
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (isBeginner) perm.titleBeginner else perm.titleAdvanced,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ink,
                                    modifier = Modifier.weight(1f)
                                )
                                AtlasPillLabel(
                                    text = if (isBeginner) perm.state.beginnerLabel else perm.state.advancedLabel,
                                    color = badgeColor,
                                    bgColor = badgeBg
                                )
                            }
                            Text(perm.plainReason, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            if (perm.state != RealPermissionState.GRANTED) {
                                Text("Manual: ${perm.manualFallback}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            if (!isBeginner) {
                                Text(perm.techHint, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.accent)
                            }
                            TextButton(onClick = { vm.openOemPermission(perm.id) }) {
                                Text("Abrir ajuste", color = ac.accent, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }

        // ---- Module H: Real Dhizuku detection (separate from Shizuku) ----
        item {
            val sz by vm.shizukuStatus.collectAsState()
            val dz by vm.dhizukuStatus.collectAsState()
            LaunchedEffect(Unit) { vm.refreshDhizukuStatus() }
            val dzColor = when (dz.kind) {
                DhizukuStateKind.ACTIVE_READY -> ac.ok
                DhizukuStateKind.ACTIVE_NO_PERMISSION, DhizukuStateKind.INSTALLED_INACTIVE -> ac.warn
                else -> ac.inkMuted
            }
            val dzBg = when (dz.kind) {
                DhizukuStateKind.ACTIVE_READY -> ac.okSoft
                DhizukuStateKind.ACTIVE_NO_PERMISSION, DhizukuStateKind.INSTALLED_INACTIVE -> ac.warnSoft
                else -> ac.surface2
            }
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isBeginner) "Asistente opcional (Dhizuku)" else "Dhizuku IPC (separado de Shizuku)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasPillLabel(
                        text = if (isBeginner) dz.kind.beginnerLabel else dz.kind.advancedLabel,
                        color = dzColor,
                        bgColor = dzBg
                    )
                }
                Text(AntiJargon.humanizeForBeginners(dz.detail, isBeginner), style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = ac.surface2,
                    border = BorderStroke(1.dp, ac.border)
                ) {
                    Text(
                        DhizukuBridge.explainActiveBridge(
                            shizukuActive = sz.binderAlive && sz.permissionGranted,
                            dhizukuReady = dz.kind == DhizukuStateKind.ACTIVE_READY,
                            isBeginner = isBeginner
                        ),
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ink
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        onClick = { vm.refreshDhizukuStatus() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Comprobar", maxLines = 1) }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { vm.openDhizukuApp() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Abrir Dhizuku", color = ac.ink, maxLines = 1) }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Actualizaciones (GitHub Releases)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text(
                    "Consulta explícitamente sin descargar ni instalar en silencio. Versión actual: v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}).",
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
                    Text(if (checkingUpdates) "Consultando…" else "Comprobar actualizaciones", maxLines = 1)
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
                        ) { Text("Abrir versión en GitHub", color = ac.accent, maxLines = 1) }
                    }
                    is UpdateCheckResult.NoReleasesPublished -> Text(
                        "Aún no hay versiones publicadas en el repositorio.",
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
                Text(
                    if (isBeginner) "Privacidad y cuidados" else "Privacidad y Riesgos (UID 2000)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Text(
                    if (isBeginner)
                        "Sin anuncios ni seguimiento. Todo se guarda protegido dentro de tu teléfono. La detección de juegos nunca lee tus mensajes y el bloqueo de red funciona sin servidores externos."
                    else
                        "Política de privacidad (PRIVACY.md): cero telemetría, cero analítica y cero publicidad. Datos cifrados localmente con AndroidKeyStore (AES-256-GCM). Accesibilidad usa canRetrieveWindowContent=false y el Firewall VPN (10.0.0.2/32) opera localmente sin servidores externos.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Text(
                    if (isBeginner)
                        "Avisos de cuidado: algunos ajustes cambian opciones reales de Android. Antes de aplicar cambios se revisa la temperatura y se guarda una copia para poder deshacer. Las acciones delicadas piden tu confirmación."
                    else
                        "Avisos de riesgo: Shizuku/ADB (UID 2000) modifica ajustes reales del sistema. Todas las acciones pasan por Allowlist, P-S-E-V-J (snapshot + verificación + rollback) y guardas térmicas. Las acciones Avanzadas/Experto requieren confirmación explícita. Software provisto «tal cual».",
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
                ) { Text("Ver política de privacidad", color = ac.ink, maxLines = 1) }
            }
        }

        if (!isBeginner) {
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
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Restablecimiento total", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.danger)
                Text(
                    "Borra toda la configuración guardada de Atlas Core (temas, perfiles, reglas y listas) y deja la app como recién instalada. Esta acción no se puede deshacer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                OutlinedButton(
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ac.danger.copy(alpha = 0.65f)),
                    onClick = {
                        confirmFullResetCheck = false
                        showFullResetDialog = true
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Restablecer todo Atlas Core (No se puede deshacer)", color = ac.danger, fontWeight = FontWeight.SemiBold) }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text("Créditos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                Text("Desarrollado por John · Price627-SAS", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("Co-creado con Lilith — arquitectura, IA y diseño.", style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                Text("«Tu equipo, en su mejor punto.»", style = MaterialTheme.typography.bodySmall, color = ac.accent)
                Text("Atlas Core · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showFullResetDialog) {
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { showFullResetDialog = false },
            title = { Text("Restablecer todo Atlas Core (No se puede deshacer)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Se perderán tus temas personalizados, reglas de automatización, listas editables y preferencias guardadas de la app.",
                        color = ac.ink
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmFullResetCheck, onCheckedChange = { confirmFullResetCheck = it })
                        Text("Entiendo qué se perderá y que no se puede deshacer.", color = ac.ink, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmFullResetCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        vm.resetAllLocalState(confirmed = true)
                        showFullResetDialog = false
                    }
                ) { Text("Sí, restablecer todo") }
            },
            dismissButton = {
                TextButton(onClick = { showFullResetDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}
