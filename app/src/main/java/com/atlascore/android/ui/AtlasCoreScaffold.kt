package com.atlascore.android.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.BuildConfig
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.DiagnosticCheckResult
import com.atlascore.android.core.model.DiagnosticCheckStatus
import com.atlascore.android.core.model.FrozenAppRecord
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.model.V4ThemePalette
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.core.system.AndroidDataAccessStatus
import com.atlascore.android.core.system.AtlasRamBooster
import com.atlascore.android.core.system.AtlasRamCleanerGuard
import com.atlascore.android.core.system.AtlasStorageCleaner
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.CleanerModule
import com.atlascore.android.core.system.CriticalPermissionId
import com.atlascore.android.core.system.DevOptionCategory
import com.atlascore.android.core.system.DevOptionRequirement
import com.atlascore.android.core.system.DeveloperOptionSpec
import com.atlascore.android.core.system.DeveloperOptionsRegistry
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.DhizukuStateKind
import com.atlascore.android.core.system.DnsProfileSpec
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.GpuInspector
import com.atlascore.android.core.system.HwuiRendererMode
import com.atlascore.android.core.system.NetworkDnsProbe
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.core.system.OemPermissionGuides
import com.atlascore.android.core.system.PanelCheckStatus
import com.atlascore.android.core.system.RamCleanLevel
import com.atlascore.android.core.system.RealPermissionState
import com.atlascore.android.core.system.RunningServicesSnapshot
import com.atlascore.android.core.system.StorageAccessLevel
import com.atlascore.android.core.system.StorageSafetyClass
import com.atlascore.android.core.system.StorageScanStatus
import com.atlascore.android.core.system.UpdateCheckResult
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.ui.components.ApexFirewallAndHibernationCard
import com.atlascore.android.ui.components.ApexOverlayAndCrosshairCard
import com.atlascore.android.ui.components.ApexUltraSessionControlsCard
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.system.LauncherIconManager
import com.atlascore.android.ui.components.AtlasCard
import com.atlascore.android.ui.components.AtlasExpressiveIcon
import com.atlascore.android.ui.components.AtlasIconKind
import com.atlascore.android.ui.components.AtlasLivingBackdrop
import com.atlascore.android.ui.components.AtlasMark
import com.atlascore.android.ui.components.AtlasMetricTile
import com.atlascore.android.ui.components.AtlasOrbitalHeroGauge
import com.atlascore.android.ui.components.AtlasPillLabel
import com.atlascore.android.ui.components.AtlasSculptedButtonShape
import com.atlascore.android.ui.components.AtlasSculptedCardShape
import com.atlascore.android.ui.components.AtlasSculptedHeroShape
import com.atlascore.android.ui.components.AtlasSkeletonBlock
import com.atlascore.android.ui.components.AtlasSwitch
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
import com.atlascore.android.ui.theme.ThemeEngine
import com.atlascore.android.ui.theme.UnifiedThemeCatalog
import java.util.Locale

private enum class AtlasTab(val label: String, val icon: ImageVector) {
    INICIO("Panel", Icons.Rounded.Home),
    JUEGOS("Juegos", Icons.Rounded.SportsEsports),
    LIMPIAR("Limpiar", Icons.Rounded.CleaningServices),
    DESARROLLADOR("Desarrollador", Icons.Rounded.Tune),
    MODULOS("Catálogo", Icons.Rounded.Extension),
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
    val limpiarTab: Int = 0,
    val searchQuery: String = "",
    val devCategory: String? = null
)

private data class FunctionDirectoryCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val route: AtlasRoute
)

private val FUNCTION_DIRECTORY_CATEGORIES = listOf(
    FunctionDirectoryCategory("rendimiento", "Rendimiento y fluidez", "Perfiles, animaciones, frecuencia Hz y reglas", AtlasRoute(AtlasTab.OPTIMIZAR)),
    FunctionDirectoryCategory("juegos", "Juegos", "Modo partida, overlay, resolución y perfiles", AtlasRoute(AtlasTab.JUEGOS)),
    FunctionDirectoryCategory("limpieza", "Limpiar y memoria", "RAM, archivos reales, cachés y restos de apps", AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1)),
    FunctionDirectoryCategory("pantalla", "Pantalla y gráficos", "Ancho mínimo (sw dp), DPI, brillo y renderizado GPU", AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA)),
    FunctionDirectoryCategory("catalogo", "Catálogo único", "Todos los módulos integrados por categoría y riesgo", AtlasRoute(AtlasTab.MODULOS)),
    FunctionDirectoryCategory("desarrollador", "Opciones de desarrollador", "9 áreas reales con estado verificado y reversión", AtlasRoute(AtlasTab.DESARROLLADOR)),
    FunctionDirectoryCategory("privacidad", "Permisos y diario", "Audita apps, permisos reales y deshaz cambios", AtlasRoute(AtlasTab.AUDITORIA)),
    FunctionDirectoryCategory("apariencia", "Apariencia y ajustes", "Temas unificados, icono, escala, respaldo y permisos", AtlasRoute(AtlasTab.SISTEMA))
)

private val CATALOG_HUB_TABS = setOf(
    AtlasTab.DESARROLLADOR,
    AtlasTab.MODULOS,
    AtlasTab.DIARIO,
    AtlasTab.AUDITORIA,
    AtlasTab.LISTAS
)

private data class SearchableFeatureItem(
    val title: String,
    val description: String,
    val categoryLabel: String,
    val risk: RiskLevel,
    val targetRoute: AtlasRoute
)

private data class BreadcrumbSegment(
    val label: String,
    val route: AtlasRoute
)

private val GLOBAL_SEARCH_CATALOG = listOf(
    SearchableFeatureItem("Comprobar todo el teléfono (12 puntos)", "Revisa memoria, batería, espacio, permisos, red y pantalla", "Inicio", RiskLevel.SEGURO, AtlasRoute(AtlasTab.INICIO)),
    SearchableFeatureItem("Test de rendimiento e historial", "Mide rapidez actual y compárala contra tus pruebas anteriores", "Rendimiento", RiskLevel.SEGURO, AtlasRoute(AtlasTab.INICIO)),
    SearchableFeatureItem("Congelar y descongelar aplicaciones", "Pausa apps secundarias y reactiva cualquier app pausada", "Permisos", RiskLevel.NORMAL, AtlasRoute(AtlasTab.AUDITORIA)),
    SearchableFeatureItem("Limpiar espacio, cachés y papelera", "Escaneo real seguro en Android con ruta completa y papelera reversible", "Limpieza", RiskLevel.SEGURO, AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1)),
    SearchableFeatureItem("Liberar memoria RAM", "Recorta cachés y procesos secundarios cuidando bancos y mensajería", "Limpieza", RiskLevel.NORMAL, AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0)),
    SearchableFeatureItem("Restos de apps desinstaladas", "Detecta residuos tras desinstalar aplicaciones", "Limpieza", RiskLevel.SEGURO, AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 2)),
    SearchableFeatureItem("Catálogo único de módulos", "Todos los módulos integrados por categoría y estado real", "Catálogo", RiskLevel.SEGURO, AtlasRoute(AtlasTab.MODULOS)),
    SearchableFeatureItem("Opciones de desarrollador (9 áreas)", "Animaciones, depuración, red, renderizado, entrada, audio, energía y diagnóstico", "Desarrollador", RiskLevel.AVANZADO, AtlasRoute(AtlasTab.DESARROLLADOR)),
    SearchableFeatureItem("Ancho mínimo (sw dp) y renderizado GPU", "Resolución, DPI, sw dp, Servicios en ejecución y motor HWUI", "Pantalla", RiskLevel.NORMAL, AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA)),
    SearchableFeatureItem("Permisos, Shizuku y Dhizuku", "Batería sin restricciones, enlaces oficiales y estado en tiempo real", "Ajustes", RiskLevel.SEGURO, AtlasRoute(AtlasTab.SISTEMA)),
    SearchableFeatureItem("Juegos y modo partida", "Configura fluidez y perfil por cada juego instalado", "Juegos", RiskLevel.NORMAL, AtlasRoute(AtlasTab.JUEGOS)),
    SearchableFeatureItem("Modo Banco seguro", "Pausa ventanas flotantes mientras usas apps bancarias", "Privacidad", RiskLevel.SEGURO, AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.APPS_Y_PERMISOS)),
    SearchableFeatureItem("Escalas de animación y reglas", "Ajusta rapidez visual con restauración automática", "Rendimiento", RiskLevel.SEGURO, AtlasRoute(AtlasTab.OPTIMIZAR)),
    SearchableFeatureItem("Diario y deshacer cambios", "Historial completo para revertir cualquier cambio", "Privacidad", RiskLevel.SEGURO, AtlasRoute(AtlasTab.DIARIO)),
    SearchableFeatureItem("Acciones permitidas y lista negra", "Reglas seguras, protección de paquetes y permisos", "Privacidad", RiskLevel.NORMAL, AtlasRoute(AtlasTab.LISTAS)),
    SearchableFeatureItem("Apariencia, temas, icono y escala", "Material You, Clásico plano, Monocromático, Adaptativo, AMOLED y variantes de icono", "Apariencia", RiskLevel.SEGURO, AtlasRoute(AtlasTab.SISTEMA))
)

private fun breadcrumbSegmentsForRoute(route: AtlasRoute): List<BreadcrumbSegment> {
    val home = BreadcrumbSegment("Panel", AtlasRoute(AtlasTab.INICIO))
    return when (route.tab) {
        AtlasTab.INICIO -> listOf(home)
        AtlasTab.JUEGOS -> listOf(home, BreadcrumbSegment("Juegos", AtlasRoute(AtlasTab.JUEGOS)))
        AtlasTab.LIMPIAR -> listOf(
            home,
            BreadcrumbSegment("Limpiar", AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0)),
            BreadcrumbSegment(
                when (route.limpiarTab) {
                    0 -> "Memoria RAM"
                    1 -> "Archivos y cachés"
                    else -> "Restos de apps"
                },
                route
            )
        )
        AtlasTab.DESARROLLADOR -> buildList {
            add(home)
            add(BreadcrumbSegment("Catálogo", AtlasRoute(AtlasTab.MODULOS)))
            add(BreadcrumbSegment("Desarrollador", AtlasRoute(AtlasTab.DESARROLLADOR)))
            if (!route.devCategory.isNullOrBlank()) {
                val catLabel = DevOptionCategory.entries.firstOrNull { it.name == route.devCategory }?.label ?: route.devCategory
                add(BreadcrumbSegment(catLabel, route))
            }
        }
        AtlasTab.MODULOS -> listOf(home, BreadcrumbSegment("Catálogo único", route))
        AtlasTab.SISTEMA -> listOf(home, BreadcrumbSegment("Ajustes", route))
        AtlasTab.DIARIO -> listOf(home, BreadcrumbSegment("Ajustes", AtlasRoute(AtlasTab.SISTEMA)), BreadcrumbSegment("Diario", route))
        AtlasTab.AUDITORIA -> listOf(home, BreadcrumbSegment("Permisos por app", route))
        AtlasTab.LISTAS -> listOf(home, BreadcrumbSegment("Ajustes", AtlasRoute(AtlasTab.SISTEMA)), BreadcrumbSegment("Acciones permitidas", route))
        AtlasTab.HERRAMIENTAS -> listOf(
            home,
            BreadcrumbSegment("Categorías", AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA)),
            BreadcrumbSegment(route.category.label, route)
        )
        AtlasTab.OPTIMIZAR -> listOf(home, BreadcrumbSegment("Fluidez y reglas", route))
    }
}

private fun breadcrumbForRoute(route: AtlasRoute): String =
    breadcrumbSegmentsForRoute(route).joinToString(" › ") { it.label }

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
    val isPrimaryRoot = currentTab in setOf(AtlasTab.INICIO, AtlasTab.JUEGOS, AtlasTab.LIMPIAR, AtlasTab.SISTEMA)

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

    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    PredictiveBackHandler(enabled = canGoBack || !isPrimaryRoot) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
            }
            predictiveBackProgress = 0f
            goBack()
        } catch (_: CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    var showSearch by remember { mutableStateOf(false) }
    var showDiagnosticDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMsg by viewModel.statusMessage.collectAsState()
    val bootSafeGuardPending by viewModel.bootSafeGuardPending.collectAsState()

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    if (bootSafeGuardPending) {
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { /* Keep explicit choice to avoid accidental confirm */ },
            title = { Text("¿Mantener el ajuste de pantalla?") },
            text = {
                Text(
                    "Se reaplicó tu resolución o tamaño de pantalla tras reiniciar. " +
                        "Si no confirmas en 20 segundos, se restaurará la pantalla original automáticamente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmBootDisplaySafeGuard() }) {
                    Text("Mantener ajuste")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.revertBootDisplaySafeGuard() }) {
                    Text("Restaurar original", color = ac.danger)
                }
            }
        )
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
                            val activeIcon = LauncherIconManager.resolveVariant(persisted.launcherIconId)
                            AtlasMark(
                                sizeDp = 28.dp,
                                bgColor = ThemeEngine.parseHexColor(activeIcon.bgHex),
                                fgColor = ThemeEngine.parseHexColor(activeIcon.fgHex),
                                ringColor = ThemeEngine.parseHexColor(activeIcon.accentHex)
                            )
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
                            shape = AtlasSculptedButtonShape,
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.borderStrong),
                            modifier = Modifier.padding(end = if (currentTab == AtlasTab.INICIO) 8.dp else 0.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AtlasExpressiveIcon(
                                    kind = AtlasIconKind.SEARCH,
                                    sizeDp = 16.dp,
                                    tint = ac.ink
                                )
                                Text(
                                    text = "Buscar",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ink,
                                    maxLines = 1
                                )
                            }
                        }
                        if (currentTab != AtlasTab.INICIO) {
                            Spacer(Modifier.width(6.dp))
                            Button(
                                onClick = { viewModel.runTodoListo() },
                                shape = AtlasSculptedButtonShape,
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
                currentTab == AtlasTab.SISTEMA -> "settings"
                currentTab in CATALOG_HUB_TABS -> "catalog"
                else -> "panel"
            }
            FloatingNavBar(
                items = listOf(
                    FloatingNavItem("panel", "Inicio", Icons.Rounded.Home, AtlasIconKind.HOME),
                    FloatingNavItem("juegos", "Juegos", Icons.Rounded.SportsEsports, AtlasIconKind.GAMES),
                    FloatingNavItem("limpiar", "Limpiar", Icons.Rounded.CleaningServices, AtlasIconKind.CLEAN),
                    FloatingNavItem("catalog", "Catálogo", Icons.Rounded.Extension, AtlasIconKind.CATALOG),
                    FloatingNavItem("settings", "Ajustes", Icons.Rounded.Settings, AtlasIconKind.SYSTEM)
                ),
                selectedId = selectedNavId,
                onSelect = { id ->
                    val targetRoute = when (id) {
                        "panel" -> AtlasRoute(AtlasTab.INICIO)
                        "juegos" -> AtlasRoute(AtlasTab.JUEGOS)
                        "limpiar" -> AtlasRoute(AtlasTab.LIMPIAR)
                        "settings" -> AtlasRoute(AtlasTab.SISTEMA)
                        else -> AtlasRoute(AtlasTab.MODULOS)
                    }
                    navigateTo(targetRoute)
                }
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AtlasLivingBackdrop(
                oledBlack = persisted.oledBlackEnabled,
                highContrast = persisted.highContrastEnabled
            )
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
            if (!isPrimaryRoot) {
                Surface(
                    color = ac.surface2,
                    border = BorderStroke(1.dp, ac.border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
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
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = ac.accent, modifier = Modifier.size(14.dp))
                                    Text("Volver", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1)
                                }
                            }
                        } else {
                            Spacer(Modifier.width(1.dp))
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
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Adelante", tint = ac.accent, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                    }
                    val segments = breadcrumbSegmentsForRoute(currentRoute)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        segments.forEachIndexed { idx, seg ->
                            if (idx > 0) {
                                Text("›", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            val isCurrent = idx == segments.lastIndex
                            Text(
                                text = seg.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isCurrent) ac.accent else ac.ink.copy(alpha = 0.88f),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable(enabled = !isCurrent) { navigateTo(seg.route) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                    }
                }
            }

            if (persisted.dailyPhrasesEnabled && currentTab != AtlasTab.INICIO) {
                var phraseSeed by remember { mutableIntStateOf((System.currentTimeMillis() / 1000L).toInt()) }
                val todaySeed = remember {
                    val cal = java.util.Calendar.getInstance()
                    cal.get(java.util.Calendar.YEAR) * 10000 +
                        (cal.get(java.util.Calendar.MONTH) + 1) * 100 +
                        cal.get(java.util.Calendar.DAY_OF_MONTH)
                }
                val routeKey = currentRoute.toString()
                var activePhrase by remember(routeKey) {
                    mutableStateOf(com.atlascore.android.core.content.DailyPhrases.pickForContext(todaySeed, routeKey))
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = ac.surface,
                    border = BorderStroke(1.dp, ac.border)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(
                                text = "${activePhrase.kind.label}: ${activePhrase.text}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.ink,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = {
                                phraseSeed += 17
                                activePhrase = com.atlascore.android.core.content.DailyPhrases.pickNextRandom(activePhrase.id, phraseSeed)
                            },
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.border)
                        ) {
                            Text(
                                "Otra",
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.accent,
                                maxLines = 1
                            )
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

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .graphicsLayer {
                        val p = predictiveBackProgress
                        if (p > 0f) {
                            val scale = 1f - (p * 0.045f)
                            scaleX = scale
                            scaleY = scale
                            translationX = p * 28f
                            alpha = 1f - (p * 0.14f)
                        }
                    }
            ) {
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
                    AtlasTab.MODULOS -> ModulosCatalogScreen(
                        vm = viewModel,
                        initialQuery = currentRoute.searchQuery,
                        onNavigateCatalogAction = { routeKey ->
                            when (routeKey) {
                                "ROUTE_PANTALLA" -> navigateTo(AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA))
                                "ROUTE_DEVELOPER" -> navigateTo(AtlasRoute(AtlasTab.DESARROLLADOR))
                                "ACTION_RUNNING_SERVICES" -> viewModel.openRunningServicesInspector()
                                "ACTION_BATTERY_UNRESTRICTED" -> viewModel.openOemPermission(CriticalPermissionId.BATTERY)
                                "ROUTE_LIMPIAR_STORAGE" -> navigateTo(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1))
                                "ROUTE_INICIO" -> navigateTo(AtlasRoute(AtlasTab.INICIO))
                                "ROUTE_AVANZADO" -> navigateTo(AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.AVANZADO))
                                "ROUTE_JUEGOS" -> navigateTo(AtlasRoute(AtlasTab.JUEGOS))
                                "ACTION_TODO_LISTO" -> viewModel.runTodoListo()
                            }
                        }
                    )
                    AtlasTab.DESARROLLADOR -> DesarrolladorScreen(
                        vm = viewModel,
                        initialCategoryName = currentRoute.devCategory,
                        initialQuery = currentRoute.searchQuery
                    )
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
    }

    if (showSearch) {
        GlobalSearchDialog(
            vm = viewModel,
            isBeginner = isBeginner,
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
    vm: AtlasViewModel,
    isBeginner: Boolean,
    onDismiss: () -> Unit,
    onSelectRoute: (AtlasRoute) -> Unit
) {
    val ac = LocalAtlasColors.current
    val persisted by vm.persistedState.collectAsState()
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todas") }

    val fullCatalog = remember(persisted.games) {
        buildList {
            addAll(GLOBAL_SEARCH_CATALOG)
            // Profiles
            AtlasDefaults.builtInProfiles.forEach { p ->
                add(
                    SearchableFeatureItem(
                        title = "Perfil: ${p.name}",
                        description = p.description,
                        categoryLabel = "Perfiles",
                        risk = RiskLevel.SEGURO,
                        targetRoute = AtlasRoute(AtlasTab.OPTIMIZAR)
                    )
                )
            }
            // Unified themes
            UnifiedThemeCatalog.allThemes.forEach { t ->
                add(
                    SearchableFeatureItem(
                        title = "Tema: ${t.name}",
                        description = "${t.category.label} · ${t.subtitle}",
                        categoryLabel = "Apariencia",
                        risk = RiskLevel.SEGURO,
                        targetRoute = AtlasRoute(AtlasTab.SISTEMA)
                    )
                )
            }
            // Launcher icon variants
            LauncherIconManager.variants.forEach { v ->
                add(
                    SearchableFeatureItem(
                        title = "Icono: ${v.label}",
                        description = v.subtitle,
                        categoryLabel = "Apariencia",
                        risk = RiskLevel.SEGURO,
                        targetRoute = AtlasRoute(AtlasTab.SISTEMA)
                    )
                )
            }
            // Curated catalog modules (48)
            DefaultModuleCatalog.curatedModules.forEach { m ->
                add(
                    SearchableFeatureItem(
                        title = m.title,
                        description = "${m.category} · ${m.description}",
                        categoryLabel = "Catálogo",
                        risk = when (m.riskLevel.lowercase()) {
                            "seguro" -> RiskLevel.SEGURO
                            "normal" -> RiskLevel.NORMAL
                            "riesgo" -> RiskLevel.RIESGO
                            else -> RiskLevel.AVANZADO
                        },
                        targetRoute = AtlasRoute(AtlasTab.MODULOS, searchQuery = m.title)
                    )
                )
            }
            // Declarative core modules (10)
            AtlasDefaults.declarativeModules.forEach { m ->
                add(
                    SearchableFeatureItem(
                        title = m.title,
                        description = "${m.category.label} · ${m.note.ifBlank { m.rollbackStrategy }}",
                        categoryLabel = "Catálogo",
                        risk = if (m.experimental) RiskLevel.AVANZADO else RiskLevel.SEGURO,
                        targetRoute = AtlasRoute(AtlasTab.MODULOS, searchQuery = m.title)
                    )
                )
            }
            // Developer options categories & individual options
            DevOptionCategory.entries.forEach { cat ->
                add(
                    SearchableFeatureItem(
                        title = "Área desarrollador: ${cat.label}",
                        description = "Ver todas las opciones de ${cat.label}",
                        categoryLabel = "Desarrollador",
                        risk = RiskLevel.AVANZADO,
                        targetRoute = AtlasRoute(AtlasTab.DESARROLLADOR, devCategory = cat.name)
                    )
                )
            }
            DeveloperOptionsRegistry.allOptions.forEach { opt ->
                add(
                    SearchableFeatureItem(
                        title = opt.title,
                        description = "${opt.category.label} · ${opt.plainDescription}",
                        categoryLabel = "Desarrollador",
                        risk = opt.risk,
                        targetRoute = AtlasRoute(AtlasTab.DESARROLLADOR, devCategory = opt.category.name, searchQuery = opt.title)
                    )
                )
            }
            // Games
            persisted.games.forEach { g ->
                add(
                    SearchableFeatureItem(
                        title = "Juego: ${g.name}",
                        description = "${g.region} · ${g.targetHzLabel} · ${g.gameMode.label}",
                        categoryLabel = "Juegos",
                        risk = RiskLevel.NORMAL,
                        targetRoute = AtlasRoute(AtlasTab.JUEGOS)
                    )
                )
            }
        }
    }

    val categories = remember(fullCatalog) {
        listOf("Todas") + fullCatalog.map { it.categoryLabel }.distinct()
    }

    val filtered = remember(fullCatalog, query, selectedCategory) {
        val q = query.trim()
        fullCatalog.filter { item ->
            val catOk = selectedCategory == "Todas" || item.categoryLabel == selectedCategory
            val qOk = q.isEmpty() ||
                item.title.contains(q, ignoreCase = true) ||
                item.description.contains(q, ignoreCase = true) ||
                item.categoryLabel.contains(q, ignoreCase = true) ||
                item.targetRoute.tab.label.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    AlertDialog(
        containerColor = ac.surface,
        titleContentColor = ac.ink,
        textContentColor = ac.inkMuted,
        onDismissRequest = onDismiss,
        title = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Buscar en Atlas Core")
                AtlasPillLabel("${filtered.size}/${fullCatalog.size}", color = ac.accent, bgColor = ac.accentSoft)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Busca funciones, módulos, temas, ajustes…") },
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
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat, fontSize = 11.sp, maxLines = 1) },
                            colors = atlasChipColors()
                        )
                    }
                }
                if (filtered.isEmpty()) {
                    Text(
                        "No hay resultados para «$query».",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.height(300.dp),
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
                                    Row(
                                        Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            AntiJargon.humanizeForBeginners(item.title, isBeginner),
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = ac.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        AtlasPillLabel(item.categoryLabel, color = ac.accent, bgColor = ac.accentSoft)
                                    }
                                    Text(
                                        AntiJargon.humanizeForBeginners(item.description, isBeginner),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ac.inkMuted,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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
    val context = LocalContext.current
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val sz by vm.shizukuStatus.collectAsState()
    val dz by vm.dhizukuStatus.collectAsState()
    val warnings by vm.startupWarnings.collectAsState()
    val journal by vm.journal.collectAsState()
    val checkItems by vm.panelCheckItems.collectAsState()
    val checkRunning by vm.panelCheckRunning.collectAsState()
    val checkProgress by vm.panelCheckProgress.collectAsState()
    val lastRealBench by vm.lastRealBenchmark.collectAsState()
    val benchRunning by vm.realBenchmarkRunning.collectAsState()
    val benchComparison by vm.benchmarkComparison.collectAsState()
    var revealDns by remember { mutableStateOf(false) }
    var showAdbGuide by remember { mutableStateOf(false) }
    var showLilithProfileAuthDialog by remember { mutableStateOf(false) }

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

    val quickShortcuts = remember(ac) {
        listOf(
            Triple("Limpiar", AtlasIconKind.CLEAN, ac.ok to AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1)),
            Triple("Pantalla", AtlasIconKind.DISPLAY, ac.warn to AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA)),
            Triple("Memoria", AtlasIconKind.RAM, ac.accent to AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0)),
            Triple("Modo Banco", AtlasIconKind.SHIELD, ac.ok to AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.APPS_Y_PERMISOS)),
            Triple("Diario", AtlasIconKind.JOURNAL, ac.accent to AtlasRoute(AtlasTab.DIARIO)),
            Triple("Juegos", AtlasIconKind.GAMES, ac.warn to AtlasRoute(AtlasTab.JUEGOS)),
            Triple("Catálogo", AtlasIconKind.CATALOG, ac.accent to AtlasRoute(AtlasTab.MODULOS)),
            Triple("Desarrollador", AtlasIconKind.TUNE, ac.inkMuted to AtlasRoute(AtlasTab.DESARROLLADOR)),
            Triple("Sistema", AtlasIconKind.SYSTEM, ac.accent to AtlasRoute(AtlasTab.SISTEMA))
        )
    }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val cpuCores = remember { Runtime.getRuntime().availableProcessors() }
    val cyanMintBrush = remember(ac) { Brush.linearGradient(listOf(ac.accent, ac.ok)) }
    var showTechDetails by remember { mutableStateOf(false) }

    var heroPhraseSeed by remember { mutableIntStateOf((System.currentTimeMillis() / 1000L).toInt()) }
    val heroTodaySeed = remember {
        val cal = java.util.Calendar.getInstance()
        cal.get(java.util.Calendar.YEAR) * 10000 +
            (cal.get(java.util.Calendar.MONTH) + 1) * 100 +
            cal.get(java.util.Calendar.DAY_OF_MONTH)
    }
    var heroPhrase by remember {
        mutableStateOf(com.atlascore.android.core.content.DailyPhrases.pickForContext(heroTodaySeed, "INICIO"))
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 72.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Accesos rápidos compactos arriba del Panel (visible sin scroll, sin repetir Comprobar todo)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Accesos rápidos",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = ac.ink
                    )
                    Text(
                        "Desliza →",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    quickShortcuts.forEach { (label, iconKind, tintAndTarget) ->
                        val (tintColor, target) = tintAndTarget
                        Surface(
                            modifier = Modifier
                                .widthIn(min = 82.dp)
                                .heightIn(min = 58.dp)
                                .clickable { onNavigateRoute(target) },
                            shape = AtlasSculptedButtonShape,
                            color = ac.surface,
                            border = BorderStroke(1.dp, ac.border)
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                AtlasExpressiveIcon(
                                    kind = iconKind,
                                    sizeDp = 19.dp,
                                    tint = tintColor
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ink,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Resumen del panel
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = AtlasSculptedHeroShape,
                color = ac.surface,
                border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.42f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(ac.accent.copy(alpha = 0.16f), Color.Transparent),
                                center = Offset(520f, 90f),
                                radius = 560f
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ÓRBITA ATLAS · v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.accent,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = "Tu teléfono, de un vistazo",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ac.ink
                            )
                            Text(
                                text = if (isBeginner) {
                                    "Lectura real del equipo y cambios reversibles en un toque."
                                } else {
                                    "Comprobaciones locales, read-back verificable y perfiles."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ac.inkMuted
                            )
                        }
                        AtlasOrbitalHeroGauge(
                            score = report.score,
                            tempCelsius = snap.tempCelsius,
                            sizeDp = 104.dp
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            onClick = { if (!checkRunning) vm.runTodoListo() },
                            shape = AtlasSculptedButtonShape,
                            color = Color.Transparent,
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .clip(AtlasSculptedButtonShape)
                                .background(cyanMintBrush)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                AtlasExpressiveIcon(
                                    kind = AtlasIconKind.DIAGNOSTIC,
                                    sizeDp = 18.dp,
                                    tint = ac.accentInk
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (checkRunning) "Comprobando…" else "Comprobar todo",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = ac.accentInk,
                                    maxLines = 1
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onNavigateRoute(AtlasRoute(AtlasTab.MODULOS)) },
                            shape = AtlasSculptedButtonShape,
                            border = BorderStroke(1.dp, ac.borderStrong),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp)
                        ) {
                            AtlasExpressiveIcon(
                                kind = AtlasIconKind.CATALOG,
                                sizeDp = 16.dp,
                                tint = ac.ink
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Catálogo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1)
                        }
                    }

                    if (state.dailyPhrasesEnabled) {
                        HorizontalDivider(color = ac.border)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "“${heroPhrase.text}”",
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = ac.inkMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                            )
                            Surface(
                                onClick = {
                                    heroPhraseSeed += 17
                                    heroPhrase = com.atlascore.android.core.content.DailyPhrases.pickNextRandom(heroPhrase.id, heroPhraseSeed)
                                },
                                shape = AtlasSculptedButtonShape,
                                color = ac.surface2,
                                border = BorderStroke(1.dp, ac.border)
                            ) {
                                Text(
                                    "Otra",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.accent
                                )
                            }
                        }
                    }
                }
            }
        }

        if (checkRunning && checkItems.isEmpty()) {
            item { AtlasSkeletonBlock(rows = 3) }
        }

        // 2. Tarjeta Todo listo / Comprobar todo completo (12 elementos con acción)
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth(), sculpted = true) {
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
                    AtlasPillLabel(
                        text = "Puntaje: ${report.score}/100",
                        color = ac.accent,
                        bgColor = ac.accentSoft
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
                        expressiveKind = AtlasIconKind.TUNE,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "RAM",
                        value = "$ramPct%",
                        subtext = "${snap.ramUsedMb}/${snap.ramTotalMb} MB",
                        icon = Icons.Rounded.Memory,
                        expressiveKind = AtlasIconKind.RAM,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "Batería",
                        value = "${snap.batteryPct}%",
                        subtext = com.atlascore.android.core.system.TruthEngine.deriveBatteryTruth(snap.batteryPct, snap.charging).statusLabel,
                        icon = if (snap.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        subtextColor = if (snap.batteryPct <= 20 && !snap.charging) ac.warn else ac.ok,
                        expressiveKind = AtlasIconKind.BATTERY,
                        modifier = Modifier.weight(1f)
                    )
                }
                checkProgress?.let { (done, total) ->
                    LinearProgressIndicator(
                        progress = { if (total > 0) done.toFloat() / total.toFloat() else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(999.dp)),
                        color = ac.accent,
                        trackColor = ac.surface2
                    )
                    val stepHint = checkItems.lastOrNull()?.label?.let { "Comprobando $it ($done/$total)…" } ?: "Revisando $done/$total…"
                    Text(stepHint, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
                state.lastTodoListoMessage?.let {
                    Text(
                        AntiJargon.humanizeForBeginners(it, isBeginner),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (checkItems.any { c -> c.status == PanelCheckStatus.FAILED }) ac.warn else ac.accent
                    )
                }
                if (checkItems.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        checkItems.forEach { chk ->
                            val statusColor = when (chk.status) {
                                PanelCheckStatus.VERIFIED_WITH_PROBE, PanelCheckStatus.APPLIED -> ac.ok
                                PanelCheckStatus.APPLIED_NO_PROBE -> ac.warn
                                PanelCheckStatus.FAILED -> ac.danger
                                PanelCheckStatus.UNAVAILABLE -> ac.inkMuted
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ac.surface2,
                                border = BorderStroke(1.dp, ac.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${chk.label}: ${chk.valueText}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ac.ink,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AtlasPillLabel(
                                            text = if (isBeginner) chk.status.beginnerLabel else chk.status.advancedLabel,
                                            color = statusColor,
                                            bgColor = ac.surface
                                        )
                                    }
                                    if (chk.checkedWhat.isNotBlank()) {
                                        Text(
                                            text = "Qué se comprobó: ${AntiJargon.humanizeForBeginners(chk.checkedWhat, isBeginner)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ac.accent
                                        )
                                    }
                                    Text(
                                        text = if (isBeginner) AntiJargon.humanizeForBeginners(chk.plainSummary, true) else chk.plainSummary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ac.inkMuted
                                    )
                                    if (!isBeginner && chk.techDetail.isNotBlank()) {
                                        Text(chk.techDetail, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                    }
                                    chk.fixActionLabel?.let { fixLabel ->
                                        OutlinedButton(
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            onClick = {
                                                when (chk.fixRouteKey) {
                                                    "TAB_LIMPIAR_RAM" -> onNavigateRoute(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0))
                                                    "TAB_LIMPIAR_STORAGE" -> onNavigateRoute(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1))
                                                    "PROFILE_AHORRO" -> vm.applyProfile("ahorro")
                                                    "TOGGLE_THERMAL_GUARD" -> vm.toggleThermalPause()
                                                    "ROUTE_AUDITORIA" -> onNavigateRoute(AtlasRoute(AtlasTab.AUDITORIA))
                                                    "ROUTE_SISTEMA" -> onNavigateRoute(AtlasRoute(AtlasTab.SISTEMA))
                                                    "ROUTE_RED" -> onNavigateRoute(AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.AVANZADO))
                                                    "ROUTE_PANTALLA" -> onNavigateRoute(AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA))
                                                    "ROUTE_MODULOS" -> onNavigateRoute(AtlasRoute(AtlasTab.MODULOS))
                                                    "ROUTE_DIARIO" -> onNavigateRoute(AtlasRoute(AtlasTab.DIARIO))
                                                    "RUN_BENCHMARK" -> vm.runRealDeviceBenchmark()
                                                }
                                            }
                                        ) {
                                            Text(fixLabel, fontSize = 11.sp, color = ac.accent)
                                        }
                                    }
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
                        subtext = com.atlascore.android.core.system.TruthEngine.deriveBatteryTruth(snap.batteryPct, snap.charging).statusLabel,
                        icon = if (snap.charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                        subtextColor = if (snap.batteryPct <= 20 && !snap.charging) ac.warn else ac.ok,
                        expressiveKind = AtlasIconKind.BATTERY,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "Temperatura",
                        value = "${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C",
                        subtext = snap.thermalStatusLabel,
                        icon = Icons.Rounded.Thermostat,
                        subtextColor = tempZoneColor,
                        expressiveKind = AtlasIconKind.THERMAL,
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
                        expressiveKind = AtlasIconKind.RAM,
                        modifier = Modifier.weight(1f)
                    )
                    AtlasMetricTile(
                        label = "Red y DNS privado",
                        value = snap.networkTransport + if (snap.vpnActive) " · VPN" else "",
                        subtext = dnsDisplay,
                        icon = Icons.Rounded.Wifi,
                        expressiveKind = AtlasIconKind.NETWORK,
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
                            Triple("Dhizuku opcional", dz.kind == DhizukuStateKind.ACTIVE_READY, ac.accent),
                            Triple("Solo lectura", snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU, ac.warn)
                        )
                    } else {
                        listOf(
                            Triple("Shizuku", snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000, ac.accent),
                            Triple("Dhizuku", dz.kind == DhizukuStateKind.ACTIVE_READY, ac.accent),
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
                        val szTruth = com.atlascore.android.core.system.TruthEngine.deriveShizukuTruth(
                            installed = snap.shizukuInstalled || sz.binderAlive,
                            binderAlive = sz.binderAlive,
                            permissionGranted = sz.permissionGranted,
                            uid = sz.uid
                        )
                        "Binder: ${if (sz.binderAlive) "Activo" else "Detenido"} · API_V23: ${if (sz.permissionGranted) "UID ${sz.uid}" else "Pendiente"} · UserService: ${if (sz.userServiceBound) "AIDL OK" else "Standby"} · Shizuku: ${if (szTruth.ready || sz.binderAlive || snap.shizukuInstalled) "Sí" else "No"}"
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
                val effectiveThermalPausedUi = com.atlascore.android.core.security.ThermalGuard.resolveEffectiveThermalPause(
                    tempCelsius = snap.tempCelsius.takeIf { it > 0f },
                    persistedPausedByThermal = state.heavyTasksPausedByThermal
                )
                OutlinedButton(
                    onClick = { vm.toggleThermalPause() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = if (effectiveThermalPausedUi) "Reanudar tareas pesadas" else "Pausar tareas pesadas",
                        color = if (effectiveThermalPausedUi) ac.ok else ac.warn,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // 5b. Test de rendimiento real con historial (actual vs anterior vs óptimo) y recomendaciones
        item {
            val effectiveThermalPausedBench = com.atlascore.android.core.security.ThermalGuard.resolveEffectiveThermalPause(
                tempCelsius = snap.tempCelsius.takeIf { it > 0f },
                persistedPausedByThermal = state.heavyTasksPausedByThermal
            )
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Test de rendimiento", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text(
                            "Compara tu medición actual contra tu historial (${state.realBenchmarkHistory.size} guardadas) y valores esperados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                    }
                    Button(
                        onClick = { vm.runRealDeviceBenchmark() },
                        enabled = !benchRunning && !effectiveThermalPausedBench,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                    ) {
                        Text(
                            when {
                                benchRunning -> "Midiendo…"
                                benchComparison != null -> "Repetir test"
                                else -> "Probar ahora"
                            },
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
                if (effectiveThermalPausedBench) {
                    Text(
                        "Pausado por protección térmica (${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C). Espera a que baje para medir con seguridad.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.warn
                    )
                }
                benchComparison?.let { cmp ->
                    Text(cmp.summaryText, style = MaterialTheme.typography.bodySmall, color = ac.accent, fontWeight = FontWeight.Medium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        cmp.metrics.forEach { m ->
                            val deltaColor = when (m.improved) {
                                true -> ac.ok
                                false -> ac.warn
                                null -> ac.accent
                            }
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ac.surface2,
                                border = BorderStroke(1.dp, ac.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(m.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                        Text(m.deltaLabel, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = deltaColor)
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("Actual: ${m.currentText}", style = MaterialTheme.typography.labelSmall, color = ac.ink, modifier = Modifier.weight(1f))
                                        Text("Anterior: ${m.previousText}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted, modifier = Modifier.weight(1f))
                                    }
                                    Text("Esperado / óptimo: ${m.optimalRangeText}", style = MaterialTheme.typography.labelSmall, color = ac.accent)
                                }
                            }
                        }
                    }
                    if (cmp.recommendations.isNotEmpty()) {
                        HorizontalDivider(color = ac.border)
                        Text("Qué y cómo mejorar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        cmp.recommendations.forEach { rec ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(rec.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                    Text(rec.detail, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                }
                                OutlinedButton(
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    onClick = {
                                        when (rec.routeKey) {
                                            "TAB_LIMPIAR_STORAGE" -> onNavigateRoute(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 1))
                                            "TAB_LIMPIAR_RAM" -> onNavigateRoute(AtlasRoute(AtlasTab.LIMPIAR, limpiarTab = 0))
                                            "PROFILE_AHORRO" -> vm.applyProfile("ahorro")
                                            "ROUTE_PANTALLA" -> onNavigateRoute(AtlasRoute(AtlasTab.HERRAMIENTAS, HerramientasCategory.PANTALLA))
                                            "ROUTE_INICIO_PERFILES" -> vm.applyProfile("equilibrado")
                                        }
                                    }
                                ) { Text(rec.actionLabel, fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                            }
                        }
                    }
                } ?: lastRealBench?.let { b ->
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
                        onClick = {
                            if (profile.id == "modo_ia_lilith" && !state.lilithAdaptiveProfile.authorizedByUser) {
                                showLilithProfileAuthDialog = true
                            } else {
                                vm.applyProfile(profile.id)
                            }
                        }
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
        if (state.lilithAdaptiveProfile.enabled && state.activeProfileId == "modo_ia_lilith") {
            item {
                val aiProf = state.lilithAdaptiveProfile
                AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Ajuste automático activo",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = ac.accent
                        )
                        AtlasPillLabel(
                            text = "${aiProf.currentScale}x · ${aiProf.currentHz}",
                            color = ac.accent,
                            bgColor = ac.accentSoft
                        )
                    }
                    Text(aiProf.lastReason, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                    Text(
                        "Límites seguros: escalas ${aiProf.bounds.allowedAnimationScales.joinToString("/")} · ${aiProf.bounds.allowedRefreshRatesHz.joinToString("/")} Hz. Fuera de estos límites o riesgo alto, siempre te pido confirmación.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                    if (aiProf.unavailableSensors.isNotEmpty()) {
                        Text(
                            "Sensores no disponibles aquí: ${aiProf.unavailableSensors.joinToString(", ")}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.warn
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { vm.disableLilithAdaptiveProfile() },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                            modifier = Modifier.weight(1f)
                        ) { Text("Apagar y restaurar", fontSize = 11.sp, maxLines = 1) }
                        OutlinedButton(
                            onClick = { vm.evaluateLilithAdaptiveProfileNow() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Evaluar ahora", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            enabled = aiProf.history.isNotEmpty(),
                            onClick = { vm.revertLastLilithAdaptiveAdjustment() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Revertir último", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                        OutlinedButton(
                            enabled = aiProf.history.isNotEmpty() || aiProf.localRuleWeights.isNotEmpty(),
                            onClick = { vm.clearLilithAdaptiveLearning() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("Reiniciar historial", fontSize = 11.sp, color = ac.inkMuted, maxLines = 1) }
                    }
                    if (aiProf.history.isNotEmpty()) {
                        HorizontalDivider(color = ac.border)
                        aiProf.history.take(3).forEach { rec ->
                            Text(
                                "• ${rec.appliedScale}x / ${rec.appliedHz}: ${rec.outcomeDetail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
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

        // 7. Directorio organizado por categoría (temas centralizados en Ajustes)
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Funciones por categoría",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    AtlasPillLabel(
                        text = "${FUNCTION_DIRECTORY_CATEGORIES.size} áreas",
                        color = ac.accent,
                        bgColor = ac.accentSoft
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FUNCTION_DIRECTORY_CATEGORIES.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { cat ->
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable { onNavigateRoute(cat.route) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = ac.surface2,
                                    border = BorderStroke(1.dp, ac.border)
                                ) {
                                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            cat.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ac.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            cat.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ac.inkMuted,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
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

        // Identidad y versión
        item {
            Text(
                text = "Atlas Core · Price627-SAS · v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = ac.inkMuted,
                modifier = Modifier.padding(top = 6.dp, bottom = 20.dp)
            )
        }
    }

    if (showLilithProfileAuthDialog) {
        val bounds = state.lilithAdaptiveProfile.bounds
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { showLilithProfileAuthDialog = false },
            title = { Text("Autorizar el ajuste automático") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Al activarlo, permites que Atlas Core aplique reglas locales a este perfil dentro de límites seguros y usando solo señales disponibles (temperatura, memoria, batería y red).",
                        color = ac.ink
                    )
                    Text(
                        "Límites seguros permitidos:\n• Animaciones: ${bounds.allowedAnimationScales.joinToString(" / ")}x\n• Fluidez: ${bounds.allowedRefreshRatesHz.joinToString(" / ")} Hz\n• Espera entre ajustes: ${bounds.cooldownMs / 1000L} s\n• Nunca toca apps críticas, bancos ni ajustes fuera de estos límites.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Text(
                        "Los ajustes se registran antes de aplicarse y se pueden revertir. Puedes detener el modo y volver al perfil anterior cuando quieras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.accent
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        showLilithProfileAuthDialog = false
                        vm.enableLilithAdaptiveProfile(authorized = true)
                    }
                ) { Text("Autorizar y activar") }
            },
            dismissButton = {
                TextButton(onClick = { showLilithProfileAuthDialog = false }) {
                    Text("Cancelar", color = ac.inkMuted)
                }
            }
        )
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
    val trashBatches by vm.trashBatches.collectAsState()
    val storageOverview by vm.storageOverview.collectAsState()
    val cleanerScanning by vm.cleanerScanning.collectAsState()
    val cleanerScanStatus by vm.cleanerScanStatus.collectAsState()
    val scanProgress by vm.cleanerScanProgress.collectAsState()
    val scanProgressDetail by vm.cleanerScanProgressDetail.collectAsState()
    val scanWarnings by vm.cleanerWarnings.collectAsState()
    val scanError by vm.cleanerScanError.collectAsState()
    val lastCleanupOutcome by vm.lastCleanupOutcome.collectAsState()
    val ramSummary by vm.ramCleanSummary.collectAsState()
    val ramBoostReport by vm.ramBoostReport.collectAsState()
    val ramBoosting by vm.ramBoosting.collectAsState()
    val boostProtectedPreview by vm.boostProtectedPreview.collectAsState()
    val androidDataAccess by vm.androidDataAccess.collectAsState()

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE

    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedRamLevel by remember { mutableStateOf(RamCleanLevel.SUAVE) }
    var confirmMaximaDialog by remember { mutableStateOf(false) }
    var confirmStandardBoostDialog by remember { mutableStateOf(false) }
    var confirmMaximaCheck by remember { mutableStateOf(false) }
    var includeGamesInMaxima by remember { mutableStateOf(false) }
    var unlockedProtectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingOverrideEntry by remember { mutableStateOf<com.atlascore.android.core.system.BoostProtectionEntry?>(null) }
    var pendingOverrideConfirmed by remember { mutableStateOf(false) }
    var showProtectedPreview by remember { mutableStateOf(false) }
    var showNovaRecoveryGuide by remember { mutableStateOf(false) }
    var showClosedAppsList by remember { mutableStateOf(false) }
    var showProtectedAppsList by remember { mutableStateOf(false) }
    var showNonClosableAppsList by remember { mutableStateOf(false) }

    LaunchedEffect(selectedRamLevel) {
        vm.refreshBoostProtectedPreview(selectedRamLevel)
    }

    var searchQuery by remember { mutableStateOf("") }
    var safetyFilter by remember { mutableStateOf<StorageSafetyClass?>(null) }
    var moduleFilter by remember { mutableStateOf<CleanerModule?>(null) }
    var sortMode by remember { mutableIntStateOf(0) } // 0=Tamaño, 1=Nombre, 2=Fecha
    var showFullPaths by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    var confirmTrashMoveDialog by remember { mutableStateOf(false) }
    var confirmTrashMoveCheck by remember { mutableStateOf(false) }
    var confirmEmptyTrashDialog by remember { mutableStateOf(false) }
    var confirmEmptyTrashCheck by remember { mutableStateOf(false) }
    var pendingPermDeleteBatch by remember { mutableStateOf<String?>(null) }
    var pendingPermDeleteItem by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    var confirmPermDeleteCheck by remember { mutableStateOf(false) }
    var pendingLeftoverPaths by remember { mutableStateOf<List<String>?>(null) }

    val safTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.let { vm.registerSafTreeUri(it) }
    }
    val safSubdirLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { res ->
        res.data?.data?.let { vm.registerSafTreeUri(it) }
    }

    val safeCleanItems = remember(cleanerItems) { cleanerItems.filter { it.safetyClass == StorageSafetyClass.SAFE_CLEAN } }
    val selectedCleanerItems = remember(cleanerItems, selectedIds) {
        cleanerItems.filter { it.id in selectedIds && it.safetyClass != StorageSafetyClass.PERSONAL_PROTECTED }
    }
    val filteredCleanerItems = remember(cleanerItems, searchQuery, safetyFilter, moduleFilter, sortMode) {
        val q = searchQuery.trim()
        val list = cleanerItems.filter { item ->
            val safetyOk = safetyFilter == null || item.safetyClass == safetyFilter
            val moduleOk = moduleFilter == null || AtlasStorageCleaner.moduleForItem(item) == moduleFilter
            val textOk = q.isEmpty() ||
                item.name.contains(q, ignoreCase = true) ||
                item.sourceLabel.contains(q, ignoreCase = true) ||
                (item.packageOwner?.contains(q, ignoreCase = true) == true) ||
                (!isBeginner && item.redactedPath.contains(q, ignoreCase = true))
            safetyOk && moduleOk && textOk
        }
        when (sortMode) {
            1 -> list.sortedBy { it.name.lowercase(Locale.ROOT) }
            2 -> list.sortedByDescending { it.lastModifiedMs }
            else -> list.sortedByDescending { it.sizeBytes }
        }
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = AtlasSculptedCardShape,
                color = ac.surface,
                border = BorderStroke(1.dp, ac.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = AtlasSculptedButtonShape,
                            color = ac.accentSoft,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AtlasExpressiveIcon(kind = AtlasIconKind.CLEAN, sizeDp = 20.dp, tint = ac.accent, active = true)
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Limpiar y liberar memoria",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.ink
                            )
                            Text(
                                "Todo muestra qué se encontró, su nivel de seguridad y pide confirmación. Tus fotos, documentos, bancos y chats nunca se marcan para limpieza automática.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ac.inkMuted
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Memoria RAM", "Archivos y cachés", "Restos de apps").forEachIndexed { idx, label ->
                            val selected = activeTab == idx
                            Surface(
                                onClick = {
                                    activeTab = idx
                                    onTabChanged(idx)
                                },
                                shape = AtlasSculptedButtonShape,
                                color = if (selected) ac.accent else ac.surface2,
                                border = BorderStroke(1.dp, if (selected) ac.accent else ac.border),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) ac.accentInk else ac.ink,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            item {
                val ramPct = if (snap.ramTotalMb > 0) ((snap.ramUsedMb * 100) / snap.ramTotalMb).toInt() else 0
                val thermalOk = snap.tempCelsius < 42f
                val batteryOk = snap.charging || snap.batteryPct > 15
                val hasShizuku = snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000

                AtlasCard(modifier = Modifier.fillMaxWidth(), sculpted = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isBeginner) "Liberar memoria de fondo" else "Liberación profunda de RAM y cachés",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink
                        )
                        AtlasPillLabel("$ramPct% en uso", color = ac.accent, bgColor = ac.accentSoft)
                    }
                    Text(
                        "Uso actual: ${snap.ramUsedMb} de ${snap.ramTotalMb} MB · Temp: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat: ${snap.batteryPct}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        AtlasPillLabel(
                            text = if (hasShizuku) "Shizuku activo (cierre real)" else "API estándar (sin Shizuku)",
                            color = if (hasShizuku) ac.ok else ac.warn,
                            bgColor = if (hasShizuku) ac.okSoft else ac.warnSoft
                        )
                        AtlasPillLabel(
                            text = if (thermalOk) "Temp. segura" else "Caliente (≥42 °C)",
                            color = if (thermalOk) ac.ok else ac.danger,
                            bgColor = if (thermalOk) ac.okSoft else ac.dangerSoft
                        )
                        AtlasPillLabel(
                            text = if (batteryOk) "Batería OK" else "Batería baja",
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
                            if (isBeginner) {
                                "Atlas Core nunca modifica juegos. Solo cierra apps tras tu confirmación y te muestra cuáles sí se cerraron y cuáles Android protegió."
                            } else {
                                "Honestidad real: Atlas Core nunca inyecta código en juegos. La RAM antes/después se mide en tiempo real y se reporta qué apps cerró el sistema y cuáles impidió cerrar con el motivo exacto."
                            },
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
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
                    Text(
                        when (selectedRamLevel) {
                            RamCleanLevel.SUAVE -> "Suave: cierra tareas inactivas respetando launcher, accesibilidad, teclado, bancos, llamadas, Shizuku y Atlas."
                            RamCleanLevel.FUERTE -> "Fuerte: detiene apps de usuario no esenciales (force-stop vía Shizuku o API estándar) y recorta cachés. Nunca toca tus protegidas."
                            RamCleanLevel.MAXIMA -> "Máxima (!): intenta cerrar apps de usuario y sistema cerrables, pero MANTIENE PROTEGIDAS tu pantalla de inicio (ej. Nova), accesibilidad (doble toque), teclado, Shizuku, VPN, bancos y alarmas salvo que tú desbloquees una por una. Doble confirmación obligatoria."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedRamLevel == RamCleanLevel.MAXIMA) ac.danger else ac.inkMuted
                    )
                    // Collapsible protected apps preview before Boost
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showProtectedPreview = !showProtectedPreview },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Protegidas en todos los niveles (${boostProtectedPreview.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.ok
                                )
                                Text(
                                    if (showProtectedPreview) "Ocultar" else "Ver por qué",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.accent
                                )
                            }
                            Text(
                                "Tu pantalla de inicio y gestos, accesibilidad (doble toque para apagar), teclado, Shizuku, VPN, bancos, llamadas/alarmas y Atlas no se cierran solos.",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted
                            )
                            if (showProtectedPreview) {
                                HorizontalDivider(color = ac.border)
                                boostProtectedPreview.take(25).forEach { entry ->
                                    Text(
                                        "• ${entry.label} — ${if (isBeginner) entry.reasonBeginner else entry.reasonAdvanced}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted
                                    )
                                }
                                if (boostProtectedPreview.size > 25) {
                                    Text(
                                        "… y ${boostProtectedPreview.size - 25} app(s) protegida(s) más.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted
                                    )
                                }
                            }
                        }
                    }
                    // Generic launcher / accessibility recovery guide card
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ac.warnSoft,
                        border = BorderStroke(1.dp, ac.warn.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { showNovaRecoveryGuide = !showNovaRecoveryGuide },
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "¿Dejó de funcionar un gesto o servicio de accesibilidad?",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ac.warn
                                )
                                Text(
                                    if (showNovaRecoveryGuide) "Ocultar" else "Recuperar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.accent
                                )
                            }
                            if (showNovaRecoveryGuide) {
                                AtlasRamBooster.ACCESSIBILITY_RECOVERY_STEPS_BEGINNER.forEach { step ->
                                    Text(step, style = MaterialTheme.typography.labelSmall, color = ac.ink)
                                }
                                Text(
                                    "Nota honesta: Android no permite que Atlas vuelva a activar la accesibilidad por ti; si tras volver a activarla no responde, reinicia el teléfono.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted
                                )
                                OutlinedButton(
                                    onClick = { vm.openAccessibilitySettingsForRecovery() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Abrir Accesibilidad del sistema", fontSize = 11.sp, color = ac.accent)
                                }
                            }
                        }
                    }
                    Button(
                        enabled = !ramBoosting && (selectedRamLevel == RamCleanLevel.MAXIMA || (thermalOk && batteryOk)),
                        onClick = {
                            unlockedProtectedPackages = emptySet()
                            if (selectedRamLevel == RamCleanLevel.MAXIMA) {
                                confirmMaximaCheck = false
                                includeGamesInMaxima = false
                                confirmMaximaDialog = true
                            } else {
                                confirmStandardBoostDialog = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (selectedRamLevel == RamCleanLevel.MAXIMA) ac.danger else ac.accent,
                            contentColor = if (selectedRamLevel == RamCleanLevel.MAXIMA) Color.White else ac.accentInk
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (ramBoosting) "Ejecutando boost real…" else "Ejecutar Boost (${selectedRamLevel.label})",
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (ramBoosting) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ac.accent, trackColor = ac.surface2)
                    }
                    ramSummary?.let { summary ->
                        Text(summary, style = MaterialTheme.typography.bodySmall, color = ac.accent)
                    }
                }
            }

            ramBoostReport?.let { rep ->
                item {
                    val beforeMb = rep.beforeAvailBytes / (1024L * 1024L)
                    val afterMb = rep.afterAvailBytes / (1024L * 1024L)
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Informe medido de RAM y procesos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        Text(
                            "Nivel: ${rep.level.label} · Mecanismo: ${rep.bridgeUsed.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(Modifier.weight(1f), shape = RoundedCornerShape(10.dp), color = ac.surface2) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("RAM libre antes", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                    Text("$beforeMb MB", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ac.ink)
                                }
                            }
                            Surface(Modifier.weight(1f), shape = RoundedCornerShape(10.dp), color = ac.surface2) {
                                Column(Modifier.padding(10.dp)) {
                                    Text("RAM libre después", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                    Text("$afterMb MB", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (rep.reclaimedBytes > 0L) ac.ok else ac.warn)
                                }
                            }
                        }
                        Text(
                            "Diferencia real: ${AtlasRamBooster.formatRamDelta(rep.reclaimedBytes)} · ${rep.cacheTrimResult}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.ink
                        )
                        rep.readBack?.let { rb ->
                            val readBackOk = !rb.hasServiceLossAlert
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (readBackOk) ac.okSoft else ac.dangerSoft,
                                border = BorderStroke(
                                    1.dp,
                                    (if (readBackOk) ac.ok else ac.danger).copy(alpha = 0.45f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Comprobación posterior de servicios vivos (read-back)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (readBackOk) ac.ok else ac.danger
                                    )
                                    Text(rb.honestSummary, style = MaterialTheme.typography.labelSmall, color = ac.ink)
                                    rep.recoveryHint?.let { hint ->
                                        Text(hint, style = MaterialTheme.typography.labelSmall, color = ac.danger)
                                        OutlinedButton(
                                            onClick = { vm.openAccessibilitySettingsForRecovery() },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text("Abrir Accesibilidad", fontSize = 11.sp, color = ac.accent)
                                        }
                                    }
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                onClick = { showClosedAppsList = !showClosedAppsList }
                            ) { Text("Cerradas (${rep.closedApps.size})", fontSize = 10.sp, color = ac.ok, maxLines = 1) }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                onClick = { showProtectedAppsList = !showProtectedAppsList }
                            ) { Text("Protegidas (${rep.protectedApps.size})", fontSize = 10.sp, color = ac.accent, maxLines = 1) }
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                onClick = { showNonClosableAppsList = !showNonClosableAppsList }
                            ) { Text("No cerr. (${rep.nonClosableApps.size})", fontSize = 10.sp, color = ac.warn, maxLines = 1) }
                        }
                        if (showClosedAppsList) {
                            HorizontalDivider(color = ac.border)
                            if (rep.closedApps.isEmpty()) {
                                Text("Ninguna app pudo cerrarse en este intento.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            } else {
                                rep.closedApps.take(40).forEach { app ->
                                    Text(
                                        "• ${app.label}${if (app.isSystem) " [Sistema]" else ""} — ${app.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.ok
                                    )
                                }
                                if (rep.closedApps.size > 40) {
                                    Text("… y ${rep.closedApps.size - 40} más (ver resumen en Diario).", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                }
                            }
                        }
                        if (showProtectedAppsList) {
                            HorizontalDivider(color = ac.border)
                            if (rep.protectedApps.isEmpty()) {
                                Text("No se listaron apps protegidas en este reporte.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            } else {
                                rep.protectedApps.take(40).forEach { app ->
                                    Text(
                                        "• ${app.label} — ${app.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.accent
                                    )
                                }
                                if (rep.protectedApps.size > 40) {
                                    Text("… y ${rep.protectedApps.size - 40} más.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                }
                            }
                        }
                        if (showNonClosableAppsList) {
                            HorizontalDivider(color = ac.border)
                            if (rep.nonClosableApps.isEmpty()) {
                                Text("No quedaron apps bloqueadas en este intento.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            } else {
                                rep.nonClosableApps.take(40).forEach { app ->
                                    Text(
                                        "• ${app.label}${if (app.isSystem) " [Sistema]" else ""} — ${app.reason}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted
                                    )
                                }
                                if (rep.nonClosableApps.size > 40) {
                                    Text("… y ${rep.nonClosableApps.size - 40} más.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                }
                            }
                        }
                    }
                }
            }
        } else if (activeTab == 1) {
            item {
                val ov = storageOverview
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isBeginner) "Espacio real y permisos" else "Storage real Honor / Scoped Storage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink,
                            modifier = Modifier.weight(1f)
                        )
                        ov?.let {
                            val badgeColor = when (it.accessLevel) {
                                StorageAccessLevel.FULL_ACCESS -> ac.ok
                                StorageAccessLevel.PARTIAL_MEDIA_AND_SAF -> ac.warn
                                StorageAccessLevel.APP_ONLY -> ac.inkMuted
                            }
                            AtlasPillLabel(
                                text = if (isBeginner) it.accessLevel.beginnerLabel else it.accessLevel.advancedLabel,
                                color = badgeColor,
                                bgColor = ac.surface2
                            )
                        }
                    }
                    ov?.let {
                        Text(
                            "Libre: ${AtlasStorageCleaner.formatBytes(it.freeBytes)} de ${AtlasStorageCleaner.formatBytes(it.totalBytes)} · Volúmenes: ${it.externalVolumesCount}" +
                                (it.appCacheBytes?.let { c -> " · Caché propia: ${AtlasStorageCleaner.formatBytes(c)}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.ink
                        )
                    }
                    androidDataAccess.forEach { acc ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.border),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(acc.subdir, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                    val c = when (acc.status) {
                                        AndroidDataAccessStatus.DIRECT_OK, AndroidDataAccessStatus.SAF_GRANTED -> ac.ok
                                        AndroidDataAccessStatus.SHIZUKU_READY -> ac.accent
                                        else -> ac.warn
                                    }
                                    AtlasPillLabel(acc.status.beginnerLabel, color = c, bgColor = ac.surface)
                                }
                                Text(AntiJargon.humanizeForBeginners(acc.explanation, isBeginner), style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                Text(acc.howToFix, style = MaterialTheme.typography.labelSmall, color = ac.ink)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { safSubdirLauncher.launch(AtlasStorageCleaner.buildAndroidDataSafIntent("Android/data")) }
                        ) { Text("Elegir Android/data", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { safSubdirLauncher.launch(AtlasStorageCleaner.buildAndroidDataSafIntent("Android/obb")) }
                        ) { Text("Elegir Android/obb", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { safTreeLauncher.launch(null) }
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(15.dp), tint = ac.accent)
                            Spacer(Modifier.width(4.dp))
                            Text("Otra carpeta", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                        }
                        OutlinedButton(
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.openAllFilesAccess() }
                        ) { Text("Permiso archivos", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                    }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { vm.openSystemStorage() }
                    ) { Text("Abrir Almacenamiento del sistema", fontSize = 12.sp, color = ac.ink) }
                }
            }

            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (isBeginner) "Archivos revisados" else "Escáner real Honor / Android",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink
                        )
                        AtlasPillLabel(
                            text = if (cleanerItems.isEmpty()) "Sin revisar" else "${cleanerItems.size} reales",
                            color = ac.accent,
                            bgColor = ac.accentSoft
                        )
                    }
                    if (cleanerScanning) {
                        val det = scanProgressDetail
                        if (det != null && det.percent > 0) {
                            LinearProgressIndicator(
                                progress = { (det.percent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                                color = ac.accent,
                                trackColor = ac.surface2
                            )
                            Text(
                                "${det.phase} (${det.percent}%) · Carpeta: ${det.currentFolder} · Revisados: ${det.filesScanned} · Encontrados: ${AtlasStorageCleaner.formatBytes(det.foundBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.accent
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ac.accent, trackColor = ac.surface2)
                            scanProgress?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = ac.accent) }
                        }
                    } else {
                        scanProgress?.let { progress ->
                            Text(
                                progress,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cleanerScanStatus == com.atlascore.android.core.system.StorageScanStatus.FAILED) ac.danger else ac.inkMuted
                            )
                        }
                    }
                    scanError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = ac.danger)
                    }
                    scanWarnings.forEach { warn ->
                        Text("• ${AntiJargon.humanizeForBeginners(warn, isBeginner)}", style = MaterialTheme.typography.labelSmall, color = ac.warn)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (cleanerScanning) {
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                onClick = { vm.cancelHonorStorageScan() },
                                modifier = Modifier.weight(1f)
                            ) { Text("Cancelar escaneo", color = ac.danger) }
                        } else {
                            Button(
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                                onClick = { vm.scanHonorStorageAsync() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    if (cleanerScanStatus == StorageScanStatus.FAILED || cleanerScanStatus == StorageScanStatus.CANCELLED) {
                                        "Volver a intentar"
                                    } else {
                                        "Escanear espacio"
                                    }
                                )
                            }
                        }
                        OutlinedButton(
                            enabled = safeCleanItems.isNotEmpty() && !cleanerScanning,
                            shape = RoundedCornerShape(10.dp),
                            onClick = { selectedIds = safeCleanItems.map { it.id }.toSet() },
                            modifier = Modifier.weight(1f)
                        ) { Text("Elegir seguros (${safeCleanItems.size})", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                    }
                    lastCleanupOutcome?.let { out ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, if (out.blockedPaths.size > 0) ac.warn else ac.ok)
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Resultado verificado", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text(out.message, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                        }
                    }
                    if (cleanerItems.isNotEmpty()) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Buscar por nombre, extensión, origen o carpeta") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Mostrar ruta completa", style = MaterialTheme.typography.labelMedium, color = ac.inkMuted)
                            AtlasSwitch(checked = showFullPaths, onCheckedChange = { showFullPaths = it })
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(selected = moduleFilter == null, onClick = { moduleFilter = null }, label = { Text("Todos módulos") }, colors = atlasChipColors())
                            CleanerModule.entries.forEach { mod ->
                                FilterChip(
                                    selected = moduleFilter == mod,
                                    onClick = { moduleFilter = if (moduleFilter == mod) null else mod },
                                    label = { Text(mod.shortLabel) },
                                    colors = atlasChipColors()
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(selected = safetyFilter == null, onClick = { safetyFilter = null }, label = { Text("Toda seguridad") }, colors = atlasChipColors())
                            StorageSafetyClass.entries.forEach { cls ->
                                FilterChip(
                                    selected = safetyFilter == cls,
                                    onClick = { safetyFilter = cls },
                                    label = { Text(if (isBeginner) cls.beginnerLabel else cls.advancedLabel) },
                                    colors = atlasChipColors()
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf(0 to "Mayor tamaño", 1 to "Nombre", 2 to "Fecha").forEach { (idx, label) ->
                                FilterChip(
                                    selected = sortMode == idx,
                                    onClick = { sortMode = idx },
                                    label = { Text(label, maxLines = 1) },
                                    colors = atlasChipColors(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Button(
                            enabled = selectedCleanerItems.isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            onClick = {
                                confirmTrashMoveCheck = false
                                confirmTrashMoveDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            val totalSel = selectedCleanerItems.sumOf { it.sizeBytes }
                            Text("Mover a Papelera (${selectedCleanerItems.size} · ${AtlasStorageCleaner.formatBytes(totalSel)})")
                        }
                    }
                }
            }

            val groupedItems = filteredCleanerItems.take(120).groupBy { it.category }
            groupedItems.forEach { (cat, groupList) ->
                val selectableGroupIds = groupList
                    .filter { it.safetyClass != StorageSafetyClass.PERSONAL_PROTECTED }
                    .map { it.id }
                    .toSet()
                val allGroupSelected = selectableGroupIds.isNotEmpty() && selectableGroupIds.all { it in selectedIds }
                val groupBytes = groupList.sumOf { it.sizeBytes }
                item(key = "grp_hdr_$cat") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${AtlasStorageCleaner.categoryLabel(cat)} (${groupList.size} · ${AtlasStorageCleaner.formatBytes(groupBytes)})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = ac.ink
                            )
                        }
                        if (selectableGroupIds.isNotEmpty()) {
                            TextButton(onClick = {
                                selectedIds = if (allGroupSelected) {
                                    selectedIds - selectableGroupIds
                                } else {
                                    selectedIds + selectableGroupIds
                                }
                            }) {
                                Text(
                                    if (allGroupSelected) "Quitar grupo" else "Elegir grupo",
                                    fontSize = 11.sp,
                                    color = ac.accent
                                )
                            }
                        } else {
                            AtlasPillLabel("Bloqueado", color = ac.danger, bgColor = ac.surface2)
                        }
                    }
                }
                items(groupList, key = { it.id }) { item ->
                    val isProtected = item.safetyClass == StorageSafetyClass.PERSONAL_PROTECTED
                    val isChecked = item.id in selectedIds
                    val badgeColor = when (item.safetyClass) {
                        StorageSafetyClass.SAFE_CLEAN -> ac.ok
                        StorageSafetyClass.MANUAL_REVIEW -> ac.warn
                        StorageSafetyClass.PERSONAL_PROTECTED -> ac.danger
                    }
                    val badgeText = when (item.safetyClass) {
                        StorageSafetyClass.SAFE_CLEAN -> "Seguro"
                        StorageSafetyClass.MANUAL_REVIEW -> "Revisar"
                        StorageSafetyClass.PERSONAL_PROTECTED -> "No tocar"
                    }
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked && !isProtected,
                                enabled = !isProtected,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                                }
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, color = ac.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val displayPath = if (showFullPaths) item.path else item.redactedPath
                                val ownerHint = item.packageOwner?.let { " · $it" }.orEmpty()
                                Text(
                                    "${item.extensionLabel} · ${AtlasStorageCleaner.formatBytes(item.sizeBytes)} · ${AtlasStorageCleaner.ageLabel(item.lastModifiedMs)} · ${item.sourceLabel}$ownerHint",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    displayPath,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted,
                                    maxLines = if (showFullPaths) 3 else 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    AtlasStorageCleaner.itemDescription(item),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.ink,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    AtlasStorageCleaner.safetyReason(item),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isProtected) ac.danger else ac.inkMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            AtlasPillLabel(
                                text = badgeText,
                                color = badgeColor,
                                bgColor = ac.surface2
                            )
                        }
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
                        Text("Papelera reversible ($trashCount archivos)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = ac.ink)
                        OutlinedButton(
                            enabled = trashCount > 0,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (trashCount > 0) ac.danger.copy(alpha = 0.6f) else ac.border),
                            onClick = {
                                confirmEmptyTrashCheck = false
                                confirmEmptyTrashDialog = true
                            }
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(15.dp), tint = if (trashCount > 0) ac.danger else ac.inkMuted)
                            Spacer(Modifier.width(4.dp))
                            Text("Vaciar", color = if (trashCount > 0) ac.danger else ac.inkMuted, fontSize = 11.sp)
                        }
                    }
                    if (trashBatches.isEmpty()) {
                        Text(
                            "Lo que limpies se guarda aquí primero para que puedas restaurarlo si te arrepientes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.inkMuted
                        )
                    } else {
                        trashBatches.take(6).forEach { batch ->
                            HorizontalDivider(color = ac.border)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Lote (${batch.entries.size} · ${AtlasStorageCleaner.formatBytes(batch.totalBytes)})",
                                        fontWeight = FontWeight.SemiBold,
                                        color = ac.ink,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(batch.createdAtIso.take(16).replace("T", " "), style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    OutlinedButton(
                                        shape = RoundedCornerShape(10.dp),
                                        onClick = { vm.restoreTrashBatch(batch.batchId) }
                                    ) { Text("Restaurar", color = ac.ok, fontSize = 11.sp) }
                                    OutlinedButton(
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, ac.danger.copy(alpha = 0.5f)),
                                        onClick = {
                                            confirmPermDeleteCheck = false
                                            pendingPermDeleteBatch = batch.batchId
                                        }
                                    ) { Text("Borrar", color = ac.danger, fontSize = 11.sp) }
                                }
                            }
                            batch.entries.take(4).forEach { entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "• ${entry.fileName} (${AtlasStorageCleaner.formatBytes(entry.sizeBytes)})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row {
                                        TextButton(onClick = { vm.restoreSingleTrashItem(batch.batchId, entry.id) }) {
                                            Text("Restaurar", fontSize = 11.sp, color = ac.accent)
                                        }
                                        TextButton(onClick = {
                                            confirmPermDeleteCheck = false
                                            pendingPermDeleteItem = Triple(batch.batchId, entry.id, entry.fileName)
                                        }) {
                                            Text("Borrar", fontSize = 11.sp, color = ac.danger)
                                        }
                                    }
                                }
                            }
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
                                "• ${grp.files.firstOrNull()?.name ?: "Grupo"} × ${grp.files.size} (${AtlasStorageCleaner.formatBytes(grp.reclaimableBytes)} recuperables)",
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
                        "Busca registros residuales de aplicaciones que ya desinstalaste (respetando límites de Android/Honor) y muévelos a la papelera reversible.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Button(
                        enabled = !cleanerScanning,
                        onClick = { vm.scanHonorStorageAsync() },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (cleanerScanning) "Escaneando…" else "Buscar restos de apps") }
                }
            }
            if (cleanerLeftovers.isEmpty()) {
                item {
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Text("No se encontraron restos huérfanos en las rutas accesibles de este análisis.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                }
            } else {
                items(cleanerLeftovers, key = { it.id }) { item ->
                    AtlasCard(modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                Text(
                                    "${AtlasStorageCleaner.formatBytes(item.sizeBytes)} · ${item.sourceLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ac.inkMuted
                                )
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
        val overridable = remember(boostProtectedPreview) {
            boostProtectedPreview.filter { it.canOverrideIndividually }.take(20)
        }
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { confirmMaximaDialog = false },
            title = { Text("Boost Máximo — Doble confirmación") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Intentará cerrar apps de usuario y sistema cerrables. Se MANTIENEN PROTEGIDAS ${boostProtectedPreview.size} app(s) detectadas dinámicamente por rol (pantalla de inicio predeterminada/instaladas, accesibilidad habilitada, administrador de dispositivo, teclado IME, Shizuku, VPN activa, bancos, llamadas/alarmas y Atlas Core).",
                        color = ac.ink,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Por seguridad se omite `am kill-all` cuando existen launchers, accesibilidad, IME, VPN o llamadas activas.",
                        color = ac.ok,
                        style = MaterialTheme.typography.labelSmall
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Incluir juegos abiertos (sin inyección)", color = ac.ink, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        AtlasSwitch(checked = includeGamesInMaxima, onCheckedChange = { includeGamesInMaxima = it })
                    }
                    if (overridable.isNotEmpty()) {
                        HorizontalDivider(color = ac.border)
                        Text(
                            "Desbloqueo individual opcional (exige confirmación separada por app):",
                            color = ac.warn,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        overridable.forEach { entry ->
                            val unlocked = entry.packageName in unlockedProtectedPackages
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (unlocked) {
                                            unlockedProtectedPackages = unlockedProtectedPackages - entry.packageName
                                        } else {
                                            pendingOverrideConfirmed = false
                                            pendingOverrideEntry = entry
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = unlocked,
                                    onCheckedChange = { chk ->
                                        if (!chk) {
                                            unlockedProtectedPackages = unlockedProtectedPackages - entry.packageName
                                        } else {
                                            pendingOverrideConfirmed = false
                                            pendingOverrideEntry = entry
                                        }
                                    }
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(entry.label, color = ac.ink, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                                    Text(entry.category.labelBeginner, color = ac.inkMuted, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmMaximaCheck, onCheckedChange = { confirmMaximaCheck = it })
                        Text("Entiendo el riesgo, que no se puede deshacer y deseo continuar.", color = ac.ink, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmMaximaCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        confirmMaximaDialog = false
                        vm.cleanRamWithGuards(
                            level = RamCleanLevel.MAXIMA,
                            doubleConfirmed = true,
                            includeGamesInMaxima = includeGamesInMaxima,
                            userConfirmed = true,
                            explicitlyUnlockedProtectedPackages = unlockedProtectedPackages
                        )
                    }
                ) { Text("Ejecutar Máxima") }
            },
            dismissButton = {
                TextButton(onClick = { confirmMaximaDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    pendingOverrideEntry?.let { entry ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.danger,
            textContentColor = ac.ink,
            onDismissRequest = { pendingOverrideEntry = null },
            title = { Text("¿Permitir cerrar «${entry.label}»?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Rol protegido: ${entry.category.labelBeginner}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.warn
                    )
                    Text(
                        AtlasRamBooster.buildPerAppOverrideWarning(entry),
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ink
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = pendingOverrideConfirmed,
                            onCheckedChange = { pendingOverrideConfirmed = it }
                        )
                        Text(
                            "Entiendo que cerrar esta app puede requerir reiniciar el teléfono para recuperar gestos o accesibilidad.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.ink
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = pendingOverrideConfirmed,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        unlockedProtectedPackages = unlockedProtectedPackages + entry.packageName
                        pendingOverrideEntry = null
                    }
                ) { Text("Desbloquear solo esta app") }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverrideEntry = null }) {
                    Text("Mantener protegida", color = ac.ok)
                }
            }
        )
    }

    if (confirmStandardBoostDialog) {
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { confirmStandardBoostDialog = false },
            title = { Text("Confirmar Boost (${selectedRamLevel.label})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        if (selectedRamLevel == RamCleanLevel.FUERTE) {
                            "Se intentará cerrar apps de usuario no protegidas y recortar cachés internas. Sin tu confirmación no se cierra ningún proceso."
                        } else {
                            "Se intentará cerrar apps inactivas en segundo plano respetando todas tus apps protegidas y juegos. Sin tu confirmación no se cierra ningún proceso."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    Text(
                        "Se mantienen protegidas ${boostProtectedPreview.size} app(s) por rol (pantalla de inicio, accesibilidad, teclado IME, administrador de dispositivo, VPN, Shizuku, bancos, llamadas/alarmas y Atlas Core).",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.ok
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmStandardBoostDialog = false
                        vm.cleanRamWithGuards(
                            selectedRamLevel,
                            doubleConfirmed = false,
                            userConfirmed = true
                        )
                    }
                ) { Text("Confirmar y ejecutar") }
            },
            dismissButton = {
                TextButton(onClick = { confirmStandardBoostDialog = false }) {
                    Text("Cancelar", color = ac.inkMuted)
                }
            }
        )
    }

    if (confirmTrashMoveDialog) {
        val totalSelBytes = selectedCleanerItems.sumOf { it.sizeBytes }
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { confirmTrashMoveDialog = false },
            title = { Text("Doble confirmación: mover a Papelera") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Se moverán ${selectedCleanerItems.size} archivo(s) (${AtlasStorageCleaner.formatBytes(totalSelBytes)}) a la papelera reversible de Atlas Core. Podrás restaurarlos cuando quieras.",
                        color = ac.ink
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmTrashMoveCheck, onCheckedChange = { confirmTrashMoveCheck = it })
                        Text("Confirmado: mover solo los elementos seleccionados a Papelera.", color = ac.ink, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmTrashMoveCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        confirmTrashMoveDialog = false
                        vm.moveCleanerItemsToTrash(selectedCleanerItems, confirmed = true)
                        selectedIds = emptySet()
                    }
                ) { Text("Sí, mover a papelera") }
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

    pendingPermDeleteBatch?.let { batchId ->
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { pendingPermDeleteBatch = null },
            title = { Text("Borrar lote permanentemente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Este lote se borrará definitivamente de la papelera y no podrá restaurarse.", color = ac.ink)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmPermDeleteCheck, onCheckedChange = { confirmPermDeleteCheck = it })
                        Text("Entiendo que NO se puede deshacer.", color = ac.ink)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmPermDeleteCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        vm.permanentlyDeleteTrashBatch(batchId, doubleConfirmed = true)
                        pendingPermDeleteBatch = null
                    }
                ) { Text("Borrar definitivo") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermDeleteBatch = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    pendingPermDeleteItem?.let { (batchId, entryId, fileName) ->
        AlertDialog(
            containerColor = ac.surface, titleContentColor = ac.ink, textContentColor = ac.inkMuted,
            onDismissRequest = { pendingPermDeleteItem = null },
            title = { Text("Borrar definitivamente") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("«$fileName» se eliminará permanentemente de la papelera y no podrá restaurarse.", color = ac.ink)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmPermDeleteCheck, onCheckedChange = { confirmPermDeleteCheck = it })
                        Text("Entiendo que NO se puede deshacer.", color = ac.ink)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmPermDeleteCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.danger, contentColor = Color.White),
                    onClick = {
                        vm.permanentlyDeleteTrashItem(batchId, entryId, doubleConfirmed = true)
                        pendingPermDeleteItem = null
                    }
                ) { Text("Borrar definitivo") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPermDeleteItem = null }) { Text("Cancelar", color = ac.inkMuted) }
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
        contentPadding = PaddingValues(top = 6.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "games_benchmarks") {
            SessionBenchmarkCard(benchmarks = state.sessionBenchmarks)
        }
        item(key = "games_header") {
            Spacer(Modifier.height(2.dp))
            Surface(
                shape = AtlasSculptedCardShape,
                color = ac.surface,
                border = BorderStroke(1.dp, ac.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = AtlasSculptedButtonShape,
                            color = ac.accentSoft,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AtlasExpressiveIcon(kind = AtlasIconKind.GAMES, sizeDp = 20.dp, tint = ac.accent, active = true)
                            }
                        }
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
                        Surface(
                            onClick = { vm.refreshDevice() },
                            shape = AtlasSculptedButtonShape,
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.border),
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reescanear juegos", tint = ac.accent, modifier = Modifier.size(18.dp))
                            }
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
            }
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
    val wmDensitySummary by vm.wmDensitySummary.collectAsState()
    val gpuInfo by vm.gpuInfo.collectAsState()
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
    var swInput by remember { mutableStateOf((displayState.smallestWidthDp ?: 360).toString()) }
    var pendingHwuiMode by remember { mutableStateOf<HwuiRendererMode?>(null) }
    var confirmHwuiCheck by remember { mutableStateOf(false) }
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
        contentPadding = PaddingValues(top = 6.dp, bottom = 56.dp),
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
                            val appliedResText = wmSummary ?: displayState.resolutionOverride ?: "De fábrica"
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        if (isBeginner) "Aplicado ahora: $appliedResText"
                                        else "Aplicado ahora (wm size): $appliedResText",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ac.ok
                                    )
                                    Text(
                                        "Seleccionado: $resInput",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted
                                    )
                                }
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
                            val appliedDpiText = wmDensitySummary
                                ?: displayState.dpiOverride?.let { "$it dpi" }
                                ?: if (snap.densityDpi > 0) "${snap.densityDpi} dpi (fábrica)" else "De fábrica"
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        if (isBeginner) "Aplicado ahora: $appliedDpiText"
                                        else "Aplicado ahora (wm density): $appliedDpiText",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = ac.ok
                                    )
                                    Text(
                                        "Seleccionado: $dpiInput dpi",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.inkMuted
                                    )
                                }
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

                    // Ancho mínimo (Smallest Width sw dp) + Servicios en ejecución
                    val swMetrics = context.resources.displayMetrics
                    val liveSwDp = displayState.smallestWidthDp
                        ?: BankModeAndDisplayManager.calculateCurrentSmallestWidthDp(
                            swMetrics.widthPixels,
                            swMetrics.heightPixels,
                            snap.densityDpi.coerceAtLeast(160)
                        )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border)
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Ancho mínimo real (sw dp): $liveSwDp dp", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = ac.ok)
                                    Text("Rango seguro: ${BankModeAndDisplayManager.SAFE_SW_MIN}–${BankModeAndDisplayManager.SAFE_SW_MAX} dp · Algunas apps requieren cerrarse y abrirse de nuevo.", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                }
                                Text(probeLabel(displayState.smallestWidthProbe), style = MaterialTheme.typography.labelSmall, color = ac.accent)
                            }
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BankModeAndDisplayManager.SMALLEST_WIDTH_PRESETS.forEach { presetSw ->
                                    FilterChip(
                                        selected = liveSwDp == presetSw,
                                        onClick = {
                                            swInput = presetSw.toString()
                                            if (canWrite) vm.applySmallestWidthIndependent(swInput)
                                        },
                                        label = { Text("$presetSw dp", fontSize = 11.sp) },
                                        colors = atlasChipColors()
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = swInput,
                                    onValueChange = { swInput = it.filter { ch -> ch.isDigit() }.take(3) },
                                    label = { Text("Personalizado (320–720 dp)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    enabled = canWrite,
                                    onClick = { vm.applySmallestWidthIndependent(swInput) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                                ) { Text("Aplicar", maxLines = 1) }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(
                                    enabled = canWrite,
                                    onClick = { vm.restorePreviousSmallestWidth() },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Revertir sw", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                                OutlinedButton(
                                    enabled = canWrite,
                                    onClick = { vm.applySmallestWidthIndependent("reset") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) { Text("sw de fábrica", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            }
                            OutlinedButton(
                                onClick = { vm.openRunningServicesInspector() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Ver Servicios y RAM en ejecución", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                        }
                    }
                }
            }

            // Renderizado GPU y aviso honesto sobre drivers propietarios
            item {
                val info = gpuInfo
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Renderizado GPU y controladores (honesto)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    if (info != null) {
                        Text("SoC: ${info.socManufacturer} ${info.socModel} · Placa: ${info.boardPlatform}", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                        Text("GPU detectada: ${info.gpuFamily} · ${info.vulkanVersionLabel}", style = MaterialTheme.typography.bodySmall, color = ac.accent)
                        Text("Renderizador 2D activo: ${info.currentHwuiRenderer}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        val supported = remember(info) { GpuInspector.supportedHwuiModes(info) }
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            supported.forEach { mode ->
                                FilterChip(
                                    selected = info.activeMode == mode,
                                    onClick = {
                                        if (mode == HwuiRendererMode.DEFAULT) {
                                            vm.applyHwuiRenderer(mode)
                                        } else {
                                            confirmHwuiCheck = false
                                            pendingHwuiMode = mode
                                        }
                                    },
                                    label = { Text(mode.label, fontSize = 11.sp) },
                                    colors = atlasChipColors()
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.border)
                        ) {
                            Text(
                                info.proprietaryDriverNotice,
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted
                            )
                        }
                        OutlinedButton(
                            onClick = { vm.openDeveloperSettingsScreen() },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Abrir Opciones de desarrollador (controlador gráfico)", fontSize = 11.sp, color = ac.accent) }
                    } else {
                        Text("Leyendo información de hardware gráfico…", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    }
                }
                if (pendingHwuiMode != null) { val mode = pendingHwuiMode!!
                    AlertDialog(
                        containerColor = ac.surface,
                        titleContentColor = ac.ink,
                        textContentColor = ac.inkMuted,
                        onDismissRequest = { pendingHwuiMode = null },
                        title = { Text("Doble confirmación: renderizador 2D") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Cambiar a «${mode.label}» modifica debug.hwui.renderer mediante Shizuku.", color = ac.ink)
                                Text(mode.description, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(checked = confirmHwuiCheck, onCheckedChange = { confirmHwuiCheck = it })
                                    Text("Acepto reiniciar apps si es necesario y revertir si hay parpadeos.", color = ac.ink, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                enabled = confirmHwuiCheck,
                                colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                                onClick = {
                                    val chosen = mode
                                    pendingHwuiMode = null
                                    vm.applyHwuiRenderer(chosen)
                                }
                            ) { Text("Aplicar y verificar") }
                        },
                        dismissButton = {
                            TextButton(onClick = { pendingHwuiMode = null }) { Text("Cancelar", color = ac.inkMuted) }
                        }
                    )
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
private fun DesarrolladorScreen(
    vm: AtlasViewModel,
    initialCategoryName: String? = null,
    initialQuery: String = ""
) {
    val ac = LocalAtlasColors.current
    val snap by vm.snapshot.collectAsState()
    val values by vm.devOptionValues.collectAsState()
    val verifications by vm.devOptionVerifications.collectAsState()
    val gpuInfo by vm.gpuInfo.collectAsState()
    val runningServicesSnapshot by vm.runningServicesSnapshot.collectAsState()
    val runningServicesLoading by vm.runningServicesLoading.collectAsState()
    val runningServicesSheetOpen by vm.runningServicesSheetOpen.collectAsState()
    var selectedCategory by remember(initialCategoryName) {
        mutableStateOf(
            initialCategoryName?.let { name -> DevOptionCategory.entries.firstOrNull { it.name == name } }
        )
    }
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var pendingOption by remember { mutableStateOf<Pair<DeveloperOptionSpec, String>?>(null) }
    var doubleConfirmChecked by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.refreshDeveloperOptions()
    }

    val filteredOptions = remember(selectedCategory, query) {
        DeveloperOptionsRegistry.allOptions.filter { spec ->
            val catMatch = selectedCategory == null || spec.category == selectedCategory
            val q = query.trim().lowercase()
            val qMatch = q.isEmpty() ||
                spec.title.lowercase().contains(q) ||
                spec.plainDescription.lowercase().contains(q) ||
                spec.category.label.lowercase().contains(q)
            catMatch && qMatch
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                Text(
                    "Opciones de desarrollador",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = ac.ink
                )
                Text(
                    "Ajustes verificados por sonda en 9 categorías: Animaciones, Depuración, Red, Renderizado, Entrada, Audio, Energía, Pantalla y Diagnóstico. Nunca se marca OK si el sistema no confirma el cambio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AtlasPillLabel(
                        text = if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) "Shizuku activo" else "Solo lectura / Ajustes",
                        color = if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) ac.ok else ac.warn,
                        bgColor = if (snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000) ac.okSoft else ac.warnSoft
                    )
                    AtlasPillLabel(
                        text = "GPU: ${gpuInfo?.socManufacturer}",
                        color = ac.accent,
                        bgColor = ac.accentSoft
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { vm.refreshDeveloperOptions() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Refrescar", fontSize = 11.sp, color = ac.ink, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { vm.openDeveloperSettingsScreen() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Ajustes Android", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { vm.openRunningServicesInspector() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Servicios", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                label = { Text("Buscar ajuste o categoría") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("Todas (${DeveloperOptionsRegistry.allOptions.size})", maxLines = 1) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ac.accentSoft,
                        selectedLabelColor = ac.accent
                    )
                )
                DevOptionCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ac.accentSoft,
                            selectedLabelColor = ac.accent
                        )
                    )
                }
            }
        }

        items(filteredOptions, key = { it.id }) { spec ->
            val currentValue = values[spec.id]
            val verification = verifications[spec.id]
            val compatible = spec.isCompatible()
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(spec.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = ac.ink)
                        Text("${spec.category.label} · ${spec.requirement.label}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    }
                    val riskColor = when (spec.risk) {
                        RiskLevel.SEGURO, RiskLevel.NORMAL -> ac.ok
                        RiskLevel.AVANZADO -> ac.warn
                        RiskLevel.EXPERTO, RiskLevel.RIESGO -> ac.danger
                    }
                    val riskBg = when (spec.risk) {
                        RiskLevel.SEGURO, RiskLevel.NORMAL -> ac.okSoft
                        RiskLevel.AVANZADO -> ac.warnSoft
                        RiskLevel.EXPERTO, RiskLevel.RIESGO -> ac.dangerSoft
                    }
                    AtlasPillLabel(text = spec.risk.label, color = riskColor, bgColor = riskBg)
                }

                Text(spec.plainDescription, style = MaterialTheme.typography.bodySmall, color = ac.ink)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AtlasPillLabel(
                        text = if (compatible) "Valor real: ${currentValue ?: "Sin lectura directa"}" else "Requiere Android API ${spec.minApi}+",
                        color = if (compatible) ac.accent else ac.danger,
                        bgColor = if (compatible) ac.accentSoft else ac.dangerSoft
                    )
                    if (verification != null) {
                        val (vLabel, vColor, vBg) = when (verification) {
                            StorageProbeStatus.VERIFIED_WITH_PROBE -> Triple("Verificado", ac.ok, ac.okSoft)
                            StorageProbeStatus.APPLIED_NO_PROBE -> Triple("Sin sonda directa", ac.warn, ac.warnSoft)
                            else -> Triple("No aplicado", ac.danger, ac.dangerSoft)
                        }
                        AtlasPillLabel(text = vLabel, color = vColor, bgColor = vBg)
                    }
                }

                Text(spec.riskNote, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)

                if (spec.requirement == DevOptionRequirement.SYSTEM_SETTINGS_ONLY || spec.writeCommandPrefix == null) {
                    OutlinedButton(
                        onClick = {
                            if (spec.id == "dev.running_services") vm.openRunningServicesInspector()
                            else vm.openDeveloperSettingsScreen()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(spec.optimalLabel, fontSize = 12.sp, color = ac.accent)
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = compatible,
                            onClick = { vm.applyDeveloperOption(spec, spec.normalValue, doubleConfirmed = true) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Normal / Revertir", fontSize = 11.sp, color = ac.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            enabled = compatible,
                            onClick = {
                                if (spec.doubleConfirmRecommended) {
                                    doubleConfirmChecked = false
                                    pendingOption = spec to spec.optimalValue
                                } else {
                                    vm.applyDeveloperOption(spec, spec.optimalValue, doubleConfirmed = true)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Óptimo", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Text(
                        "Normal: ${spec.normalLabel} · Óptimo: ${spec.optimalLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }

    pendingOption?.let { (spec, targetVal) ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingOption = null },
            title = { Text("Confirmar cambio de sistema") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Vas a aplicar «${spec.title}» → $targetVal (${spec.optimalLabel}).",
                        color = ac.ink
                    )
                    Text(spec.riskNote, style = MaterialTheme.typography.bodySmall, color = ac.warn)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { doubleConfirmChecked = !doubleConfirmChecked }
                    ) {
                        Checkbox(checked = doubleConfirmChecked, onCheckedChange = { doubleConfirmChecked = it })
                        Text(
                            "Entiendo el riesgo y sé que puedo revertirlo con «Normal / Revertir».",
                            style = MaterialTheme.typography.bodySmall,
                            color = ac.ink
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = doubleConfirmChecked,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        pendingOption = null
                        vm.applyDeveloperOption(spec, targetVal, doubleConfirmed = true)
                    }
                ) { Text("Aplicar y verificar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingOption = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    if (runningServicesSheetOpen) {
        RunningServicesInspectorDialog(
            snapshot = runningServicesSnapshot,
            loading = runningServicesLoading,
            onRefresh = { vm.refreshRunningServicesInApp() },
            onOpenSystemSettings = { vm.openRunningServicesScreen() },
            onDismiss = { vm.dismissRunningServicesInspector() }
        )
    }
}

@Composable
private fun RunningServicesInspectorDialog(
    snapshot: RunningServicesSnapshot?,
    loading: Boolean,
    onRefresh: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val ac = LocalAtlasColors.current
    AlertDialog(
        containerColor = ac.surface,
        titleContentColor = ac.ink,
        textContentColor = ac.inkMuted,
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Servicios y RAM en ejecución", fontWeight = FontWeight.Bold, color = ac.ink)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (loading && snapshot == null) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ac.accent, trackColor = ac.surface2)
                    Text("Leyendo memoria y servicios reales del dispositivo…", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                } else if (snapshot == null) {
                    Text("Sin datos leídos todavía. Pulsa Actualizar.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                } else {
                    val mem = snapshot.memory
                    val total = mem.totalBytes.coerceAtLeast(1L).toFloat()
                    val sysFrac = (mem.systemBytes.toFloat() / total).coerceIn(0f, 1f)
                    val appFrac = (mem.appsBytes.toFloat() / total).coerceIn(0f, 1f - sysFrac)
                    val freeFrac = (1f - sysFrac - appFrac).coerceAtLeast(0f)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Memoria del dispositivo",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.ink
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(ac.surface)
                            ) {
                                if (sysFrac > 0f) Box(Modifier.fillMaxHeight().weight(sysFrac.coerceAtLeast(0.01f)).background(ac.inkMuted))
                                if (appFrac > 0f) Box(Modifier.fillMaxHeight().weight(appFrac.coerceAtLeast(0.01f)).background(ac.accent))
                                if (freeFrac > 0f) Box(Modifier.fillMaxHeight().weight(freeFrac.coerceAtLeast(0.01f)).background(ac.ok.copy(alpha = 0.55f)))
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Sistema", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                                    Text(AtlasStorageCleaner.formatBytes(mem.systemBytes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ac.ink)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Apps", style = MaterialTheme.typography.labelSmall, color = ac.accent)
                                    Text(
                                        if (mem.appsBytes > 0L) AtlasStorageCleaner.formatBytes(mem.appsBytes) else "Requiere Shizuku",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ac.accent
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Libre", style = MaterialTheme.typography.labelSmall, color = ac.ok)
                                    Text(AtlasStorageCleaner.formatBytes(mem.freeBytes), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = ac.ok)
                                }
                            }
                            Text(mem.sourceLabel, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                        }
                    }

                    snapshot.limitationNote?.let { note ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = ac.warnSoft,
                            border = BorderStroke(1.dp, ac.warn.copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(note, modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.labelSmall, color = ac.ink)
                        }
                    }

                    if (loading) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ac.accent, trackColor = ac.surface2)
                    }

                    if (snapshot.apps.isNotEmpty()) {
                        Text(
                            "Aplicaciones activas (${snapshot.apps.size})",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink
                        )
                        snapshot.apps.take(40).forEach { app ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ac.surface2,
                                border = BorderStroke(1.dp, ac.border),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            app.label + if (app.isSystem) " [Sistema]" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ac.ink,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${app.processCount} proceso(s) · ${app.serviceCount} servicio(s)" +
                                                (app.uptimeLabel?.let { " · $it" } ?: " · Sin tiempo expuesto"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ac.inkMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        app.ramBytes?.let { AtlasStorageCleaner.formatBytes(it) } ?: "N/D",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ac.accent
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider(color = ac.border)
                Text(
                    "Nota: en Honor/MagicOS el botón «Ajustes del sistema» puede abrir «Todas las aplicaciones» en vez de Servicios en ejecución.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.inkMuted
                )
                OutlinedButton(
                    onClick = onOpenSystemSettings,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Abrir en Ajustes del sistema", fontSize = 11.sp, color = ac.inkMuted)
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !loading,
                onClick = onRefresh,
                colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
            ) {
                Text(if (loading) "Leyendo…" else "Actualizar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar", color = ac.inkMuted) }
        }
    )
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
                Button(onClick = { subTab = 0 }, colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), shape = AtlasSculptedButtonShape, modifier = Modifier.weight(1f)) { Text(allowLabel) }
                OutlinedButton(onClick = { subTab = 1 }, shape = AtlasSculptedButtonShape, modifier = Modifier.weight(1f)) { Text(blockLabel, color = ac.ink) }
            } else {
                OutlinedButton(onClick = { subTab = 0 }, shape = AtlasSculptedButtonShape, modifier = Modifier.weight(1f)) { Text(allowLabel, color = ac.ink) }
                Button(onClick = { subTab = 1 }, colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk), shape = AtlasSculptedButtonShape, modifier = Modifier.weight(1f)) { Text(blockLabel) }
            }
        }

        if (subTab == 0) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 56.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    AtlasCard(modifier = Modifier.fillMaxWidth(), sculpted = true) {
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
                        "Atlas Core · Price627-SAS · v${BuildConfig.VERSION_NAME}",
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
                contentPadding = PaddingValues(bottom = 56.dp),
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
    val busyPkg by vm.appFreezeActionBusy.collectAsState()
    val freezeGuidance by vm.appFreezeGuidance.collectAsState()

    var filter by remember { mutableStateOf("") }
    var visibleCount by remember { mutableIntStateOf(20) }
    var pendingFreezeApp by remember { mutableStateOf<AuditedAppInfo?>(null) }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    val frozenLive = remember(apps) { apps.filter { it.isFrozen || it.isSuspended } }
    val frozenTrackedOnly = remember(frozenLive, state.frozenAppRecords) {
        val livePkgs = frozenLive.map { it.packageName }.toSet()
        state.frozenAppRecords.filter { it.packageName !in livePkgs }
    }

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
        contentPadding = PaddingValues(top = 6.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "audit_header") {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isBeginner) "Apps y permisos" else "Apps y permisos reales",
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
                    "Mostrando ${pageItems.size} de ${filtered.size} apps. Si congelas una aplicación secundaria, siempre aparecerá arriba con el botón «Descongelar»."
                } else {
                    "Mostrando ${pageItems.size} de ${filtered.size} apps. Sonda real PackageManager + lista persistente frozenAppRecords para descongelar siempre."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
            OutlinedTextField(
                value = filter,
                onValueChange = { filter = it; visibleCount = 20 },
                label = { Text(if (isBeginner) "Buscar aplicación" else "Filtrar app o paquete") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        if (frozenLive.isNotEmpty() || frozenTrackedOnly.isNotEmpty()) {
            item(key = "frozen_highlight") {
                AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = true) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.AcUnit, contentDescription = null, tint = ac.warn, modifier = Modifier.size(18.dp))
                            Text(
                                "Congeladas ahora (${frozenLive.size + frozenTrackedOnly.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ac.ink
                            )
                        }
                        Button(
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.ok, contentColor = Color.Black),
                            onClick = { vm.restoreAllTrackedFrozenApps() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("Descongelar todas", fontSize = 11.sp, maxLines = 1)
                        }
                    }
                    Text(
                        if (isBeginner) "Estas aplicaciones están pausadas. Toca «Descongelar» en cualquiera para volver a usarla."
                        else "Detectadas vía PackageManager / registro persistente. Disponibles incluso si se perdió el puente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                    frozenLive.forEach { app ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.warn.copy(alpha = 0.45f))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(app.label, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                    Text(
                                        when {
                                            app.isFrozen && app.isSuspended -> "Congelada y suspendida"
                                            app.isSuspended -> "Suspendida"
                                            else -> "Congelada"
                                        } + if (!isBeginner && app.freezeBridge.isNotBlank()) " · ${app.freezeBridge}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.warn
                                    )
                                }
                                Button(
                                    enabled = busyPkg != app.packageName,
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                                    onClick = { vm.freezeOrUnfreezeApp(app.packageName, freeze = false, confirmed = true) }
                                ) {
                                    Text(if (busyPkg == app.packageName) "Activando…" else "Descongelar", fontSize = 12.sp, maxLines = 1)
                                }
                            }
                        }
                    }
                    frozenTrackedOnly.forEach { rec: FrozenAppRecord ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = ac.surface2,
                            border = BorderStroke(1.dp, ac.warn.copy(alpha = 0.45f))
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(rec.label, fontWeight = FontWeight.SemiBold, color = ac.ink)
                                    Text(
                                        if (isBeginner) "Registrada como congelada" else "Registro local (${rec.bridge}) · ${rec.packageName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ac.warn
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        enabled = busyPkg != rec.packageName,
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                                        onClick = { vm.freezeOrUnfreezeApp(rec.packageName, freeze = false, confirmed = true) }
                                    ) {
                                        Text(if (busyPkg == rec.packageName) "Activando…" else "Descongelar", fontSize = 11.sp, maxLines = 1)
                                    }
                                    OutlinedButton(
                                        shape = RoundedCornerShape(8.dp),
                                        onClick = { vm.openAppSystemSettings(rec.packageName) },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                    ) { Text("Ajustes", fontSize = 11.sp, color = ac.ink) }
                                }
                            }
                        }
                    }
                }
            }
        }

        items(pageItems, key = { it.packageName }) { app ->
            val canAct = canWrite && !app.criticalExcluded
            val isWhitelisted = app.packageName in dozeWl
            val isCurrentlyFrozen = app.isFrozen || app.isSuspended
            AtlasCard(modifier = Modifier.fillMaxWidth(), highlighted = isCurrentlyFrozen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(app.label, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isCurrentlyFrozen) {
                            AtlasPillLabel(
                                if (app.isFrozen) "Congelada" else "Suspendida",
                                color = ac.warn,
                                bgColor = ac.warnSoft
                            )
                        }
                        if (app.isLikelyGame) AtlasPillLabel("Juego", color = ac.accent, bgColor = ac.accentSoft)
                        if (isWhitelisted) AtlasPillLabel(if (isBeginner) "Batería libre" else "Doze+", color = ac.warn, bgColor = ac.warnSoft)
                        if (app.criticalExcluded) AtlasPillLabel("Protegida", color = ac.ok, bgColor = ac.okSoft)
                    }
                }
                if (!isBeginner) {
                    Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }
                Text(
                    if (isBeginner) {
                        "Permisos sensibles: ${app.requestedDangerousCount} · Inicio automático: ${if (app.hasBootCompleted) "Sí" else "No"}" +
                            if (app.criticalExcluded) " · ${app.criticalReason.ifBlank { "Protegida por seguridad" }}" else ""
                    } else {
                        "Permisos sensibles: ${app.requestedDangerousCount} · BOOT_COMPLETED: ${if (app.hasBootCompleted) "Sí" else "No"}" +
                            (if (app.criticalExcluded) " · Protegida (${app.criticalReason.ifBlank { "crítica" }})" else "") +
                            (if (isCurrentlyFrozen && app.freezeBridge.isNotBlank()) " · Vía: ${app.freezeBridge}" else "")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )

                // SIEMPRE mostrar botón visible de Descongelar cuando esté congelada/suspendida
                if (isCurrentlyFrozen) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            enabled = busyPkg != app.packageName,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ac.ok, contentColor = Color.Black),
                            modifier = Modifier.weight(1f),
                            onClick = { vm.freezeOrUnfreezeApp(app.packageName, freeze = false, confirmed = true) }
                        ) {
                            Text(if (busyPkg == app.packageName) "Descongelando…" else "Descongelar", fontSize = 12.sp, maxLines = 1)
                        }
                        OutlinedButton(
                            shape = RoundedCornerShape(8.dp),
                            onClick = { vm.openAppSystemSettings(app.packageName) }
                        ) {
                            Text("Ajustes app", fontSize = 11.sp, color = ac.ink, maxLines = 1)
                        }
                    }
                } else if (!app.criticalExcluded) {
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
                            enabled = canAct && busyPkg != app.packageName,
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f),
                            onClick = { pendingFreezeApp = app }
                        ) { Text("Congelar", fontSize = 10.sp, color = ac.danger, maxLines = 1) }
                    }
                }
            }
        }
        if (filtered.size > pageItems.size) {
            item(key = "audit_load_more") {
                OutlinedButton(
                    onClick = { visibleCount += 20 },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cargar más (${filtered.size - pageItems.size} restantes)", color = ac.accent)
                }
            }
        }
        item(key = "audit_spacer") { Spacer(Modifier.height(20.dp)) }
    }

    pendingFreezeApp?.let { target ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingFreezeApp = null },
            title = { Text("Congelar «${target.label}»") },
            text = {
                Text(
                    "Se guardará copia del estado actual y la app quedará pausada hasta que pulses «Descongelar» aquí o en el Diario. No afecta a tus datos ni archivos.",
                    color = ac.ink
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.warn, contentColor = Color.Black),
                    onClick = {
                        vm.freezeOrUnfreezeApp(target.packageName, freeze = true, confirmed = true)
                        pendingFreezeApp = null
                    }
                ) { Text("Sí, congelar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingFreezeApp = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }

    freezeGuidance?.let { (pkg, guideText) ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { vm.dismissAppFreezeGuidance() },
            title = { Text("Cómo descongelar manualmente") },
            text = {
                Text(
                    "$guideText\n\nRuta: Ajustes > Aplicaciones > la app > Activar.",
                    color = ac.ink
                )
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        vm.openAppSystemSettings(pkg)
                        vm.dismissAppFreezeGuidance()
                    }
                ) { Text("Abrir Ajustes de la app") }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissAppFreezeGuidance() }) { Text("Cerrar", color = ac.inkMuted) }
            }
        )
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
        contentPadding = PaddingValues(bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Surface(
                shape = AtlasSculptedCardShape,
                color = ac.surface,
                border = BorderStroke(1.dp, ac.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = AtlasSculptedButtonShape,
                            color = ac.accentSoft,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                AtlasExpressiveIcon(kind = AtlasIconKind.JOURNAL, sizeDp = 19.dp, tint = ac.accent, active = true)
                            }
                        }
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
                            OutlinedButton(shape = AtlasSculptedButtonShape, onClick = { vm.verifyJournalIntegrity() }) { Text("Verificar", color = ac.accent) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(shape = AtlasSculptedButtonShape, onClick = { vm.undoLastChange() }, modifier = Modifier.weight(1f)) { Text("Deshacer último", color = ac.ink, maxLines = 1, fontSize = 12.sp) }
                        OutlinedButton(shape = AtlasSculptedButtonShape, onClick = { vm.undoAllChanges() }, modifier = Modifier.weight(1f)) { Text("Deshacer todo", color = ac.ink, maxLines = 1, fontSize = 12.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            shape = AtlasSculptedButtonShape,
                            border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.55f)),
                            onClick = onOpenDiagnostics,
                            modifier = Modifier.weight(1f)
                        ) { Text("Comprobar estado", color = ac.accent, maxLines = 1, fontSize = 12.sp) }
                        OutlinedButton(
                            enabled = entries.isNotEmpty(),
                            shape = AtlasSculptedButtonShape,
                            border = BorderStroke(1.dp, if (entries.isNotEmpty()) ac.danger.copy(alpha = 0.6f) else ac.border),
                            onClick = { showClearDialog = true },
                            modifier = Modifier.weight(1f)
                        ) { Text("Limpiar diario", color = if (entries.isNotEmpty()) ac.danger else ac.inkMuted, maxLines = 1, fontSize = 12.sp) }
                    }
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
                val guidance = com.atlascore.android.core.content.JournalHonestyAdvisor.evaluate(
                    action = entry.action,
                    command = entry.command,
                    diagnosticDetail = entry.diagnosticDetail,
                    probeStatus = entry.probeStatus,
                    isFailed = !isOk && entry.status.name != "ROLLED_BACK"
                )
                val finalBadgeLabel = if (isBeginner && guidance.honestStatusLabel.isNotBlank()) {
                    guidance.honestStatusLabel
                } else if (entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE && !isBeginner) {
                    "No verificado"
                } else badgeLabel
                val badgeColor = when {
                    guidance.isUnverified || entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE -> ac.warn
                    isOk -> ac.ok
                    else -> ac.danger
                }
                val badgeBg = when {
                    guidance.isUnverified || entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE -> ac.warnSoft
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
                        Text(
                            if (isBeginner) "#${entry.seq}" else "#${entry.seq} · ${entry.risk.label}",
                            fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                        AtlasPillLabel(finalBadgeLabel, color = badgeColor, bgColor = badgeBg)
                    }
                    val displayTitle = AntiJargon.humanizeForBeginners(entry.action, isBeginner).let {
                        if (isBeginner) com.atlascore.android.core.content.JournalHonestyAdvisor.stripTechnicalNoise(it) else it
                    }
                    Text(displayTitle, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    val summaryText = guidance.plainExplanation
                        ?: trimInfo?.summary
                        ?: AntiJargon.humanizeForBeginners(entry.diagnosticDetail, isBeginner).let {
                            if (isBeginner) com.atlascore.android.core.content.JournalHonestyAdvisor.stripTechnicalNoise(it) else it
                        }
                    if (summaryText.isNotBlank()) {
                        Text(
                            summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (guidance.isUnverified || entry.probeStatus == StorageProbeStatus.APPLIED_NO_PROBE) ac.warn else ac.inkMuted
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (guidance.recommendedAction == com.atlascore.android.core.content.JournalGuidanceAction.COLLAPSE_SHADE_SAFE) {
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.6f)),
                                onClick = { vm.collapseStatusBarShade() }
                            ) {
                                Text(guidance.actionLabel ?: "Contraer cortina", color = ac.accent, fontSize = 11.sp)
                            }
                        } else if (guidance.recommendedAction == com.atlascore.android.core.content.JournalGuidanceAction.OPEN_DISPLAY_SETTINGS) {
                            OutlinedButton(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, ac.accent.copy(alpha = 0.6f)),
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(android.provider.Settings.ACTION_DISPLAY_SETTINGS)
                                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                            ) {
                                Text(guidance.actionLabel ?: "Abrir pantalla", color = ac.accent, fontSize = 11.sp)
                            }
                        }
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
    var themeName by remember { mutableStateOf("") }
    var showFullResetDialog by remember { mutableStateOf(false) }
    var confirmFullResetCheck by remember { mutableStateOf(false) }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 56.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = AtlasSculptedCardShape,
                color = ac.surface,
                border = BorderStroke(1.dp, ac.border),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = AtlasSculptedButtonShape,
                        color = ac.accentSoft,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AtlasExpressiveIcon(kind = AtlasIconKind.SYSTEM, sizeDp = 20.dp, tint = ac.accent, active = true)
                        }
                    }
                    Text("Ajustes y apariencia", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = ac.ink, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { vm.restoreThemeFactory() }, shape = AtlasSculptedButtonShape) {
                        Text("Tema de fábrica", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = state.uxMode == UxMode.PRINCIPIANTE, onClick = { vm.setUxMode(UxMode.PRINCIPIANTE) }, label = { Text("Principiante") }, colors = atlasChipColors())
                FilterChip(selected = state.uxMode == UxMode.AVANZADO, onClick = { vm.setUxMode(UxMode.AVANZADO) }, label = { Text("Avanzado") }, colors = atlasChipColors())
                FilterChip(selected = state.languageCode == "es", onClick = { vm.setLanguage("es") }, label = { Text("ES") }, colors = atlasChipColors())
                FilterChip(selected = state.languageCode == "en", onClick = { vm.setLanguage("en") }, label = { Text("EN") }, colors = atlasChipColors())
            }
            Spacer(Modifier.height(6.dp))
            ThemeSelectorCard(
                selectedPalette = if (state.useV4ExpressiveTheme && state.activeCustomThemeId == null) state.v4Palette else null,
                useV4ExpressiveTheme = state.useV4ExpressiveTheme,
                themePreset = state.themePreset,
                activeCustomThemeId = state.activeCustomThemeId,
                darkModeOverride = state.darkModeOverride,
                oledBlack = state.oledBlackEnabled,
                adaptiveAccent = state.adaptiveAccentEnabled,
                highContrastEnabled = state.highContrastEnabled,
                uiDensity = state.uiDensity,
                uiScale = state.uiScale,
                launcherIconId = state.launcherIconId,
                isMaterialYouActive = !state.useV4ExpressiveTheme && state.activeCustomThemeId == null && state.themePreset == ThemePreset.MATERIAL_YOU,
                onSelectPalette = { palette -> vm.setV4Palette(palette) },
                onSelectPreset = { preset -> vm.setTheme(preset) },
                onSetDarkModeOverride = { override -> vm.setDarkModeOverride(override) },
                onToggleOled = { enabled -> vm.setOledBlack(enabled) },
                onToggleAdaptive = { enabled -> vm.setAdaptiveAccent(enabled) },
                onToggleHighContrast = { enabled -> vm.setHighContrast(enabled) },
                onSelectDensity = { density -> vm.setUiDensity(density) },
                onChangeUiScale = { scale -> vm.setUiScale(scale) },
                onSelectLauncherIcon = { variantId -> vm.setLauncherIcon(variantId) },
                onRevertLauncherIcon = { vm.revertLauncherIcon() },
                onSelectMaterialYou = { vm.setTheme(ThemePreset.MATERIAL_YOU) }
            )
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = themeName, onValueChange = { themeName = it }, label = { Text("Guardar tema propio") }, modifier = Modifier.weight(1f), singleLine = true)
                Button(
                    shape = AtlasSculptedButtonShape,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = { vm.saveCustomTheme(themeName); themeName = "" }
                ) { Text("Guardar") }
            }
            Spacer(Modifier.height(6.dp))
            AtlasCard(modifier = Modifier.fillMaxWidth(), sculpted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            "Frases diarias, consejos y datos curiosos",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ac.ink
                        )
                        Text(
                            "Banco local en español simple al abrir o cambiar de pestaña.",
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                    }
                    com.atlascore.android.ui.components.AtlasSwitch(
                        checked = state.dailyPhrasesEnabled,
                        onCheckedChange = { enabled -> vm.setDailyPhrasesEnabled(enabled) }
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
                AtlasSwitch(checked = state.safeModeEnabled, onCheckedChange = { vm.setSafeMode(it) })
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
                AtlasSwitch(checked = state.autoBackupEnabled, onCheckedChange = { vm.setAutoBackup(it) })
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
                        if (isBeginner) "Permiso para que los ajustes permanezcan" else "Permisos de sistema y enlaces oficiales (Shizuku / Dhizuku)",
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
                        "WRITE_SECURE_SETTINGS: ${if (snap.hasWriteSecureSettings) "Concedido (escritura directa para escalas y ajustes permitidos)." else "Pendiente. Concédelo en 1 toque vía Shizuku o con ADB."}"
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
                }
                HorizontalDivider(color = ac.border)
                OemPermissionGuides.OFFICIAL_BRIDGES.forEach { bridge ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = ac.surface2,
                        border = BorderStroke(1.dp, ac.border)
                    ) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val bridgeReady = when (bridge.id) {
                                "shizuku" -> if (sz.binderAlive && sz.permissionGranted) "Activo y autorizado" else if (snap.shizukuInstalled) "Instalado (falta iniciar/autorizar)" else "No instalado"
                                "dhizuku" -> if (com.atlascore.android.core.system.DhizukuBridge.queryStatus(context).installed) "Instalado (ver ficha debajo)" else "No instalado"
                                else -> "Opcional"
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(bridge.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                                AtlasPillLabel(bridgeReady, color = ac.accent, bgColor = ac.surface)
                            }
                            Text("Para qué se necesita: ${bridge.requiredFor}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            Text(bridge.plainExplanation, style = MaterialTheme.typography.labelSmall, color = ac.ink)
                            bridge.steps.forEach { step ->
                                Text(step, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                bridge.playStoreUrl?.let { playUrl ->
                                    OutlinedButton(
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f),
                                        onClick = { OemPermissionGuides.openExternalOfficialUrl(context, playUrl) }
                                    ) { Text("Google Play", fontSize = 11.sp, color = ac.accent, maxLines = 1) }
                                }
                                OutlinedButton(
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.weight(1f),
                                    onClick = { OemPermissionGuides.openExternalOfficialUrl(context, bridge.officialGitHubUrl) }
                                ) { Text("GitHub oficial", fontSize = 11.sp, color = ac.ink, maxLines = 1) }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } },
                        modifier = Modifier.weight(1f)
                    ) { Text("Accesibilidad", color = ac.ink, maxLines = 1) }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { vm.openDeveloperSettingsScreen() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Desarrollador", color = ac.ink, maxLines = 1) }
                }
            }
        }

        // ---- Module G: Actionable OEM permissions ----
        item {
            val oemPerms by vm.oemPermissions.collectAsState()
            val oemSummary = remember(oemPerms) { OemPermissionGuides.summarizePermissions(oemPerms) }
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
                        Text(
                            if (oemPerms.isNotEmpty()) "$brandLabel · ${oemSummary.valueText}" else brandLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.accent
                        )
                    }
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { vm.refreshOemPermissions() },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) { Text("Actualizar", color = ac.ink, maxLines = 1) }
                }
                Text(
                    if (oemPerms.isNotEmpty()) {
                        if (isBeginner) oemSummary.plainSummary else oemSummary.techSummary
                    } else if (isBeginner) {
                        "Comprobamos los permisos reales de tu equipo para que nada se cierre por sorpresa."
                    } else {
                        "Sondas reales: PowerManager, Settings.canDrawOverlays, ENABLED_ACCESSIBILITY_SERVICES. Inicio automático marcado honestamente como UNKNOWN (no verificable por API)."
                    },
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
                            Text("Cuándo se pide: ${perm.whenRequested}", style = MaterialTheme.typography.labelSmall, color = ac.ink)
                            if (perm.state != RealPermissionState.GRANTED) {
                                Text("Manual: ${perm.manualFallback}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                            }
                            if (!isBeginner) {
                                Text(perm.techHint, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.accent)
                            }
                            TextButton(onClick = { vm.openOemPermission(perm.id) }) {
                                Text(if (perm.id == CriticalPermissionId.BATTERY) "Sin restricciones" else "Abrir ajuste", color = ac.accent, fontWeight = FontWeight.SemiBold)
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
                Text(
                    AntiJargon.humanizeForBeginners(dz.detail, isBeginner) +
                        (dz.versionName?.let { " · Versión: $it" }.orEmpty()),
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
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
                if (dz.installed && !dz.permissionGranted) {
                    Button(
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        onClick = { vm.requestDhizukuPermission() },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Solicitar permiso a Dhizuku", maxLines = 1) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        onClick = { vm.refreshDhizukuStatus() },
                        modifier = Modifier.weight(1f)
                    ) { Text("Comprobar", color = ac.accent, maxLines = 1) }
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
                        "Política de privacidad (PRIVACY.md): cero telemetría, cero analítica y cero publicidad. Datos cifrados localmente con AndroidKeyStore (AES-256-GCM). Accesibilidad usa canRetrieveWindowContent=false y el Firewall VPN dual-stack (10.0.0.2/32 + fd00:4154::2/128, rutas 0.0.0.0/0 y ::/0) opera localmente sin servidores externos.",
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

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp), color = ac.border) }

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
