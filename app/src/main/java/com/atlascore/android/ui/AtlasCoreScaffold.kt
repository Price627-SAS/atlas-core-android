package com.atlascore.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.atlascore.android.BuildConfig
import com.atlascore.android.core.model.AiAutonomyLevel
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.model.UpdateChannel
import com.atlascore.android.core.security.DiagnosticSanitizer
import com.atlascore.android.ui.components.FeatureCard
import java.util.Locale

private enum class AtlasTab(val label: String) {
    INICIO("Inicio"),
    OPTIMIZAR("Optimizar"),
    JUEGOS("Juegos"),
    HERRAMIENTAS("Herramientas"),
    MODULOS("Módulos"),
    IA("IA"),
    LISTAS("Listas"),
    AUDITORIA("Auditoría"),
    DIARIO("Diario"),
    SISTEMA("Sistema")
}

private data class SearchableFeatureItem(
    val title: String,
    val description: String,
    val risk: RiskLevel,
    val targetTab: AtlasTab
)

private val GLOBAL_SEARCH_CATALOG = listOf(
    SearchableFeatureItem("Escalas de animación (3 claves)", "window, transition y animator via Shizuku", RiskLevel.SEGURO, AtlasTab.OPTIMIZAR),
    SearchableFeatureItem("Todo listo autónomo", "Diagnóstico + 0.5x seguro idempotente", RiskLevel.SEGURO, AtlasTab.INICIO),
    SearchableFeatureItem("Perfiles (9 modos)", "Diario, Jugar, Ahorro, Equilibrado, Trabajo, Estudio, Viaje, Noche", RiskLevel.SEGURO, AtlasTab.OPTIMIZAR),
    SearchableFeatureItem("Escaneo Wi-Fi segundo plano", "wifi_scan_throttle_enabled", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Mostrar toques", "Indicador visual de pulsaciones", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Always On Display (AOD)", "doze_always_on reversible", RiskLevel.NORMAL, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Luz cálida", "night_display_activated", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Brillo adaptativo", "screen_brightness_mode", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Mantenimiento fstrim", "sm fstrim con guardas térmicas ≤38 °C", RiskLevel.AVANZADO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("Densidad DPI reversible", "wm density 200..640 o reset", RiskLevel.NORMAL, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("GameManager / Juegos", "Modo rendimiento, estándar o ahorro por paquete", RiskLevel.NORMAL, AtlasTab.JUEGOS),
    SearchableFeatureItem("Compilación ART speed-profile", "cmd package compile -m speed-profile", RiskLevel.AVANZADO, AtlasTab.JUEGOS),
    SearchableFeatureItem("Benchmark CPU/IO real", "Medición local sin simulación", RiskLevel.SEGURO, AtlasTab.HERRAMIENTAS),
    SearchableFeatureItem("IA neuronal local", "Aprendizaje dinámico, autonomía y chat", RiskLevel.SEGURO, AtlasTab.IA),
    SearchableFeatureItem("Automatización y reglas", "Disparadores con histéresis 120 s", RiskLevel.NORMAL, AtlasTab.OPTIMIZAR),
    SearchableFeatureItem("Lista blanca / negra", "Anti-inyección y doble confirmación", RiskLevel.RIESGO, AtlasTab.LISTAS),
    SearchableFeatureItem("Auditoría de permisos", "PackageManager + BOOT_COMPLETED", RiskLevel.SEGURO, AtlasTab.AUDITORIA),
    SearchableFeatureItem("Diario Keystore AES-256-GCM", "Cadena SHA-256 y rollback", RiskLevel.SEGURO, AtlasTab.DIARIO),
    SearchableFeatureItem("Temas día/noche y respaldo", "Material 3 Expressive, radio, fuente, JSON", RiskLevel.SEGURO, AtlasTab.SISTEMA)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtlasCoreScaffold(viewModel: AtlasViewModel) {
    var currentTab by remember { mutableStateOf(AtlasTab.INICIO) }
    var showSearch by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val statusMsg by viewModel.statusMessage.collectAsState()

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Atlas Core", fontWeight = FontWeight.Bold)
                        Text(
                            "v${BuildConfig.VERSION_NAME} · ${currentTab.label}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showSearch = true }) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar funciones")
                    }
                    IconButton(onClick = { viewModel.refreshDevice() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar lectura")
                    }
                }
            )
        },
        floatingActionButton = {
            if (currentTab == AtlasTab.INICIO || currentTab == AtlasTab.OPTIMIZAR) {
                ExtendedFloatingActionButton(
                    onClick = { viewModel.runTodoListo() },
                    icon = { Icon(Icons.Rounded.CheckCircle, contentDescription = null) },
                    text = { Text("Todo listo") }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Surface(tonalElevation = 3.dp, shadowElevation = 4.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AtlasTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        val icon = when (tab) {
                            AtlasTab.INICIO -> Icons.Rounded.Home
                            AtlasTab.OPTIMIZAR -> Icons.Rounded.Tune
                            AtlasTab.JUEGOS -> Icons.Rounded.SportsEsports
                            AtlasTab.HERRAMIENTAS -> Icons.Rounded.Build
                            AtlasTab.MODULOS -> Icons.Rounded.Extension
                            AtlasTab.IA -> Icons.Rounded.AutoAwesome
                            AtlasTab.LISTAS -> Icons.Rounded.Shield
                            AtlasTab.AUDITORIA -> Icons.Rounded.VerifiedUser
                            AtlasTab.DIARIO -> Icons.Rounded.Lock
                            AtlasTab.SISTEMA -> Icons.Rounded.Settings
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { currentTab = tab },
                            leadingIcon = { Icon(icon, contentDescription = null) },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.widthIn(min = 84.dp)
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (currentTab) {
                AtlasTab.INICIO -> InicioScreen(viewModel, onNavigate = { currentTab = it })
                AtlasTab.OPTIMIZAR -> OptimizarScreen(viewModel, onOpenJournal = { currentTab = AtlasTab.DIARIO })
                AtlasTab.JUEGOS -> JuegosScreen(viewModel, onOpenJournal = { currentTab = AtlasTab.DIARIO })
                AtlasTab.HERRAMIENTAS -> HerramientasScreen(viewModel, onOpenJournal = { currentTab = AtlasTab.DIARIO })
                AtlasTab.MODULOS -> ModulosCatalogScreen(viewModel)
                AtlasTab.IA -> IaScreen(viewModel)
                AtlasTab.LISTAS -> ModulosListasScreen(viewModel)
                AtlasTab.AUDITORIA -> AuditoriaScreen(viewModel)
                AtlasTab.DIARIO -> DiarioScreen(viewModel)
                AtlasTab.SISTEMA -> SistemaScreen(viewModel)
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
}

@Composable
private fun GlobalSearchDialog(
    onDismiss: () -> Unit,
    onSelectTab: (AtlasTab) -> Unit
) {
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
                        label = { Text("Todos") }
                    )
                    listOf(RiskLevel.SEGURO, RiskLevel.NORMAL, RiskLevel.AVANZADO, RiskLevel.RIESGO).forEach { r ->
                        FilterChip(
                            selected = selectedRisk == r,
                            onClick = { selectedRisk = r },
                            label = { Text(r.label) }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.height(220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered) { item ->
                        Card(
                            onClick = { onSelectTab(item.targetTab) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(Modifier.padding(10.dp)) {
                                Text(item.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${item.targetTab.label} · ${item.risk.label} · ${item.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cerrar") }
        }
    )
}

@Composable
private fun InicioScreen(vm: AtlasViewModel, onNavigate: (AtlasTab) -> Unit) {
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val sz by vm.shizukuStatus.collectAsState()
    val warnings by vm.startupWarnings.collectAsState()
    val context = LocalContext.current
    var revealDns by remember { mutableStateOf(false) }

    val (healthScore, healthReason) = remember(snap) { AtlasDefaults.calculateHealthScore(snap) }
    val dnsDisplay = if (revealDns) snap.privateDnsHost else DiagnosticSanitizer.maskPrivateDnsHost(snap.privateDnsHost)
    val canRevealDns = !DiagnosticSanitizer.isSystemDnsLabel(snap.privateDnsHost)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tu equipo, en su mejor punto.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Salud real del equipo", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        Text("$healthScore/100", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(
                        progress = { healthScore / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(healthReason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    Text(
                        "Batería: ${snap.batteryPct}% (${if (snap.charging) "Cargando" else "En descarga"}) · " +
                            "Temp: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C (${snap.thermalStatusLabel})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB · Disco: ${snap.storageUsedGb}/${snap.storageTotalGb} GB",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Pantalla: ${snap.densityDpi} dpi · ${snap.refreshRateHz.toInt()} Hz · Red: ${snap.networkTransport}${if (snap.vpnActive) " (VPN)" else ""}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "Animaciones reales: w=${snap.windowAnimationScale}x · t=${snap.transitionAnimationScale}x · a=${snap.animatorDurationScale}x",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "DNS privado: $dnsDisplay",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        if (canRevealDns) {
                            TextButton(onClick = { revealDns = !revealDns }) {
                                Text(if (revealDns) "Ocultar" else "Ver")
                            }
                        }
                    }
                    Text(
                        "Privilegio: ${
                            when (snap.privilegeMode) {
                                PrivilegeMode.SHIZUKU_UID2000 -> "Shizuku UID ${sz.uid} (autorizado)"
                                PrivilegeMode.WRITE_SECURE_SETTINGS -> "WRITE_SECURE_SETTINGS"
                                PrivilegeMode.AXMANAGER_UID2000 -> "AxManager UID 2000"
                                PrivilegeMode.READ_ONLY_NO_SHIZUKU -> "Sin Shizuku (solo lectura UID 2000)"
                            }
                        } · Perfil activo: ${state.activeProfileId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.lastTodoListoMessage?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (warnings.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Avisos de lectura segura", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        warnings.forEach { w -> Text(w, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shizuku / AxManager y ADB inalámbrico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Shizuku instalado: ${if (snap.shizukuInstalled) "Sí" else "No"} · AxManager: ${if (snap.axManagerInstalled) "Sí" else "No"} · " +
                            "Binder: ${if (sz.binderAlive) "Activo" else "Detenido"} · API_V23: ${if (sz.permissionGranted) "UID ${sz.uid}" else "Pendiente"}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (sz.binderAlive && !sz.permissionGranted) {
                        Button(onClick = { vm.requestShizukuAuthorization() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Autorizar en Shizuku")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api")))
                            }
                        }) { Text("Play Store") }
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases")))
                            }
                        }) { Text("GitHub") }
                        OutlinedButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Diagnóstico redactado")
                                putExtra(Intent.EXTRA_TEXT, vm.buildRedactedDiagnostics())
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(share, "Exportar diagnóstico redactado"))
                            }
                        }) { Text("Diagnóstico") }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Compatibilidad OEM: ${vm.oemProfile.vendor} (${vm.oemProfile.skin})", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text("Shizuku: ${vm.oemProfile.shizukuStability}", style = MaterialTheme.typography.bodySmall)
                    Text("Límites honestos: ${vm.oemProfile.readOnlyCaveats}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(vm.oemProfile.recommendedNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        item {
            Text("Novedades v2.4.0", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { onNavigate(AtlasTab.MODULOS) }) { Text("10 Módulos") }
                OutlinedButton(onClick = { onNavigate(AtlasTab.OPTIMIZAR) }) { Text("Privacidad/Rend.") }
                OutlinedButton(onClick = { onNavigate(AtlasTab.IA) }) { Text("Tendencias IA") }
                OutlinedButton(onClick = { onNavigate(AtlasTab.DIARIO) }) { Text("Deshacer todo") }
                OutlinedButton(onClick = { onNavigate(AtlasTab.JUEGOS) }) { Text("HUD Juegos") }
            }
        }

        item {
            Text("Accesos rápidos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { onNavigate(AtlasTab.OPTIMIZAR) }, modifier = Modifier.weight(1f)) { Text("Optimizar") }
                OutlinedButton(onClick = { onNavigate(AtlasTab.JUEGOS) }, modifier = Modifier.weight(1f)) { Text("Juegos") }
                OutlinedButton(onClick = { onNavigate(AtlasTab.IA) }, modifier = Modifier.weight(1f)) { Text("IA local") }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun OptimizarScreen(vm: AtlasViewModel, onOpenJournal: () -> Unit) {
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

        item {
            FeatureCard(
                id = "feat.anim_scales",
                title = "Escalas de animación (3 claves)",
                description = "Ejecuta settings put global sobre window, transition y animator_duration_scale vía Shizuku y verifica con settings get global.",
                currentValue = "w=${snap.windowAnimationScale} · t=${snap.transitionAnimationScale} · a=${snap.animatorDurationScale}",
                normalParam = "1.0x (fábrica)",
                optimalParam = "0.5x (Diario)",
                risk = RiskLevel.SEGURO,
                requirement = "Shizuku UID 2000",
                verifiedLabel = if (kotlin.math.abs(snap.windowAnimationScale - snap.transitionAnimationScale) < 0.02f) "Coherente en 3 claves" else "Desalineado",
                checked = kotlin.math.abs(snap.windowAnimationScale - 0.5f) < 0.02f,
                isFavorite = "feat.anim_scales" in state.favoriteFeatureIds,
                onToggleFavorite = { vm.toggleFavorite("feat.anim_scales") },
                onToggle = { enable -> vm.applyAnimationScale(if (enable) AnimationScale.X05 else AnimationScale.X10) },
                onApply = { vm.applyAnimationScale(AnimationScale.X05) },
                onRestore = { vm.applyAnimationScale(AnimationScale.X10) },
                onOpenJournal = onOpenJournal,
                enabled = canWrite,
                extraContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        AnimationScale.entries.forEach { scale ->
                            OutlinedButton(
                                enabled = canWrite,
                                onClick = { vm.applyAnimationScale(scale) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("${scale.value}x", maxLines = 1)
                            }
                        }
                    }
                }
            )
        }

        item {
            Text("Perfiles completos (restauración exacta)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(AtlasDefaults.builtInProfiles) { profile ->
            val active = state.activeProfileId == profile.id
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                onClick = { vm.applyProfile(profile.id) }
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, fontWeight = FontWeight.SemiBold)
                        Text("${profile.description} · Hz: ${profile.targetHzLabel}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text(if (active) "Activo" else "${profile.animationScale.value}x", fontFamily = FontFamily.Monospace)
                }
            }
        }
        if (state.savedExitAnimationScale != null) {
            item {
                OutlinedButton(onClick = { vm.exitProfileAndRestore() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Salir de perfil y restaurar snapshot (${state.savedExitAnimationScale}x)")
                }
            }
        }

        item {
            HorizontalDivider()
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Automatización (histéresis 120 s)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (state.automationsPaused) "Pausa" else "Activa", style = MaterialTheme.typography.labelSmall)
                    Switch(checked = !state.automationsPaused, onCheckedChange = { vm.toggleAutomationsPaused(!it) })
                }
            }
        }
        items(state.automationRules, key = { it.id }) { rule ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(rule.name, fontWeight = FontWeight.SemiBold)
                            Text("${rule.trigger.label}: ${rule.threshold} → ${rule.actionSummary}", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(checked = rule.enabled, onCheckedChange = { vm.toggleAutomationRule(rule.id, it) })
                    }
                    TextButton(onClick = { vm.testAutomationRule(rule) }) { Text("Probar condición actual") }
                }
            }
        }

        item { Spacer(Modifier.height(84.dp)) }
    }
}

@Composable
private fun JuegosScreen(vm: AtlasViewModel, onOpenJournal: () -> Unit) {
    val state by vm.persistedState.collectAsState()
    val snap by vm.snapshot.collectAsState()
    val apps by vm.auditedApps.collectAsState()
    var query by remember { mutableStateOf("") }
    var newGameName by remember { mutableStateOf("") }
    var newGamePkg by remember { mutableStateOf("") }
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    val filteredGames = state.games.filter {
        query.isBlank() || it.name.contains(query, ignoreCase = true) || it.packageName.contains(query, ignoreCase = true)
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text("Biblioteca y GameManager", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Buscar juego o paquete") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Agregar juego personalizado", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    OutlinedTextField(value = newGameName, onValueChange = { newGameName = it }, label = { Text("Nombre") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = newGamePkg, onValueChange = { newGamePkg = it }, label = { Text("Paquete (com.ejemplo.juego)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Button(onClick = {
                        vm.addCustomGame(newGameName, newGamePkg)
                        newGameName = ""; newGamePkg = ""
                    }) { Text("Añadir") }
                }
            }
        }
        item {
            var hudRunning by remember { mutableStateOf(false) }
            var hudSeconds by remember { mutableIntStateOf(0) }
            LaunchedEffect(hudRunning) {
                while (hudRunning) {
                    kotlinx.coroutines.delay(1000L)
                    hudSeconds += 1
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("HUD real de sesión (sin simulación)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Temp: ${String.format(Locale.US, "%.1f", snap.tempCelsius)} °C · Bat: ${snap.batteryPct}% · RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB · Cronómetro: ${hudSeconds / 60}:${"%02d".format(hudSeconds % 60)}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { hudRunning = !hudRunning }) { Text(if (hudRunning) "Pausar" else "Iniciar") }
                        TextButton(onClick = { hudRunning = false; hudSeconds = 0 }) { Text("Reiniciar") }
                    }
                }
            }
        }
        items(filteredGames, key = { it.packageName }) { game ->
            FeatureCard(
                id = "feat.game_${game.packageName}",
                title = "${game.name} (${game.region})",
                description = "Paquete: ${game.packageName}. Render: ${(game.renderScale * 100).toInt()}% · Objetivo: ${game.targetFps} FPS.",
                currentValue = "Modo: ${game.mode} · ${game.targetHzLabel} · ${game.targetFps} FPS",
                normalParam = "standard",
                optimalParam = "performance",
                risk = RiskLevel.NORMAL,
                requirement = "Shizuku UID 2000",
                verifiedLabel = if (canWrite) "Listo para ejecutar" else "Solo lectura",
                checked = game.mode == "performance",
                isFavorite = false,
                onToggleFavorite = {},
                onToggle = { vm.applyGameMode(game, if (it) "performance" else "standard") },
                onApply = { vm.applyGameMode(game, "performance") },
                onRestore = { vm.applyGameMode(game, "standard") },
                onOpenJournal = onOpenJournal,
                enabled = canWrite,
                extraContent = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(enabled = canWrite, onClick = { vm.applyGameMode(game, "battery") }) { Text("Ahorro") }
                        OutlinedButton(enabled = canWrite, onClick = { vm.compileGameArt(game) }) { Text("ART") }
                    }
                }
            )
        }
        val detectedGames = apps.filter { it.isLikelyGame }
        if (detectedGames.isNotEmpty()) {
            item {
                Text("Detectados en este dispositivo (CATEGORY_GAME)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(detectedGames, key = { it.packageName }) { app ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontWeight = FontWeight.SemiBold)
                            Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { vm.addCustomGame(app.label, app.packageName) }) { Text("Añadir") }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun HerramientasScreen(vm: AtlasViewModel, onOpenJournal: () -> Unit) {
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val bench by vm.benchmarkReport.collectAsState()
    val sensors by vm.sensors.collectAsState()
    val canWrite = snap.privilegeMode != PrivilegeMode.READ_ONLY_NO_SHIZUKU

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { Spacer(Modifier.height(4.dp)) }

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
                        verifyArgv = listOf("settings", "get", "global", "wifi_scan_throttle_enabled"),
                        expectedOutput = "1",
                        rollbackArgv = listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "0")
                    )
                },
                onRestore = {
                    vm.executeValidatedFeatureCommand(
                        "feat.wifi_throttle", "Restaurar escaneo Wi-Fi → 0", "atlas.wifi_scan_throttle",
                        listOf("settings", "put", "global", "wifi_scan_throttle_enabled", "0"),
                        RiskLevel.SEGURO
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
                onApply = {
                    vm.executeValidatedFeatureCommand(
                        "feat.fstrim", "sm fstrim mantenimiento", "atlas.telemetry_touch_storage_suite",
                        listOf("sm", "fstrim"), RiskLevel.AVANZADO, requiresFstrimGuards = true
                    )
                },
                onOpenJournal = onOpenJournal,
                enabled = canWrite
            )
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Laboratorio CPU / IO (medición real)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        bench?.summary ?: "Pulsa Ejecutar para medir rendimiento real en JVM y caché privada.",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(onClick = { vm.runMicroBenchmark() }) { Text("Ejecutar benchmark") }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sensores hardware reales (${sensors.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (sensors.isEmpty()) {
                        Text("No expuestos por el dispositivo.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        sensors.forEach { s ->
                            Text("• $s", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }

        item {
            Text("Módulos declarativos (${AtlasDefaults.declarativeModules.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(AtlasDefaults.declarativeModules) { mod ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${mod.title} · v${mod.version}", fontWeight = FontWeight.SemiBold)
                    Text("${mod.id} · ${mod.sha256Hint}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                    if (mod.experimental || mod.note.isNotEmpty()) {
                        Text(
                            mod.note.ifEmpty { "Experimental / solo lectura" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun IaScreen(vm: AtlasViewModel) {
    val state by vm.persistedState.collectAsState()
    val insight by vm.aiInsight.collectAsState()
    var input by remember { mutableStateOf("") }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("IA neuronal local (sin API key)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    insight?.let {
                        Text("Índice local: ${it.score}/100 · Perfil sugerido: «${it.recommendedProfileId}»", fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
                        Text(it.reason, style = MaterialTheme.typography.bodySmall)
                        Text("Tendencias: ${it.trendSummary}", style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        if (!it.heavyInferenceAllowed) {
                            Text("Guarda térmica: inferencia local pesada en pausa (>38 °C).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                        if (it.anomalyDetected) {
                            Text("Anomalía detectada: revisa temperatura, RAM, drenaje o disco.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { vm.recordAiHelpfulVote(true) }) { Text("Esto ayudó") }
                        OutlinedButton(onClick = { vm.recordAiHelpfulVote(false) }) { Text("No ayudó") }
                        TextButton(onClick = { vm.resetAiWeights() }) { Text("Borrar pesos") }
                    }
                    Text("Pesos locales: ${state.aiWeights.samplesSeen} muestras · 👍${state.aiWeights.helpfulVotes} 👎${state.aiWeights.unhelpfulVotes}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }

        item {
            Text("Nivel de autonomía", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AiAutonomyLevel.entries.forEach { lvl ->
                    FilterChip(
                        selected = state.aiAutonomy == lvl,
                        onClick = { vm.setAiAutonomy(lvl) },
                        label = { Text(lvl.label) }
                    )
                }
            }
            Text(state.aiAutonomy.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Chat persistente local", fontWeight = FontWeight.SemiBold)
                    if (state.aiChatHistory.isEmpty()) {
                        Text("Prueba escribir: «optimiza», «perfil jugar», «ahorro batería», «temperatura» o «shizuku».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        state.aiChatHistory.takeLast(8).forEach { msg ->
                            Text(
                                "${if (msg.role == "user") "Tú" else "Atlas IA"}: ${msg.text}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (msg.role == "user") MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.primary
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
                        Button(onClick = {
                            vm.sendAiChat(input)
                            input = ""
                        }) { Text("Enviar") }
                    }
                }
            }
        }

        item {
            Text("Runtimes locales opcionales", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(AtlasDefaults.optionalAiRuntimes) { rt ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("${rt.name} (${if (rt.installed) "Integrado" else "Opcional"})", fontWeight = FontWeight.SemiBold)
                    Text("${rt.sizeLabel} · ${rt.ramRequiredLabel} · Licencia: ${rt.license}", style = MaterialTheme.typography.bodySmall)
                    Text(rt.sha256, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("IA online opcional (3 pasos)", fontWeight = FontWeight.SemiBold)
                    Text("1. Elegir proveedor: Gemini / Groq / OpenAI / compatible.", style = MaterialTheme.typography.bodySmall)
                    Text("2. Guardar clave cifrada en Android Keystore (nunca en texto plano ni enviada sin confirmar).", style = MaterialTheme.typography.bodySmall)
                    Text("3. Confirmación explícita antes de cada envío, sin datos personales.", style = MaterialTheme.typography.bodySmall)
                    Text("Actual: ${state.onlineAiConfig.provider} · Confirmar siempre: ${if (state.onlineAiConfig.confirmBeforeEverySend) "Sí" else "No"}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun ModulosListasScreen(vm: AtlasViewModel) {
    val state by vm.persistedState.collectAsState()
    var subTab by remember { mutableIntStateOf(0) }
    var newPrefix by remember { mutableStateOf("settings put global") }
    var newSub by remember { mutableStateOf("") }
    var pendingUnlock by remember { mutableStateOf<BlacklistEntry?>(null) }
    var confirmChecked by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (subTab == 0) {
                Button(onClick = { subTab = 0 }, modifier = Modifier.weight(1f)) { Text("Lista blanca") }
                OutlinedButton(onClick = { subTab = 1 }, modifier = Modifier.weight(1f)) { Text("Lista negra") }
            } else {
                OutlinedButton(onClick = { subTab = 0 }, modifier = Modifier.weight(1f)) { Text("Lista blanca") }
                Button(onClick = { subTab = 1 }, modifier = Modifier.weight(1f)) { Text("Lista negra") }
            }
        }

        if (subTab == 0) {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(value = newPrefix, onValueChange = { newPrefix = it }, label = { Text("Prefijo exacto") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(value = newSub, onValueChange = { newSub = it }, label = { Text("Subcomando") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            if (newSub.isNotBlank()) {
                                vm.addAllowlistRule(newPrefix, newSub, "validado")
                                newSub = ""
                            }
                        }) { Text("Añadir regla") }
                        OutlinedButton(onClick = { vm.restoreFactoryAllowlist() }) { Text("Fábrica") }
                    }
                }
                items(state.allowlist, key = { it.id }) { rule ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("${rule.prefix} ${rule.subcommand}".trim(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("${rule.risk.label} · ${rule.allowedValues}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = rule.enabled, onCheckedChange = { vm.toggleAllowlistRule(rule.id, it) })
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        } else {
            LazyColumn(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.blacklist, key = { it.id }) { entry ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(entry.target, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                                Text(entry.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (entry.protected) {
                                OutlinedButton(onClick = {
                                    confirmChecked = false
                                    pendingUnlock = entry
                                }) { Text("Desbloquear") }
                            } else {
                                OutlinedButton(onClick = { vm.protectBlacklistEntry(entry.id) }) { Text("Proteger") }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    pendingUnlock?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingUnlock = null },
            title = { Text("Doble confirmación (Riesgo)") },
            text = {
                Column {
                    Text("Desbloquear «${target.target}» queda registrado en el estado local.")
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmChecked, onCheckedChange = { confirmChecked = it })
                        Text("Entiendo el riesgo y deseo desbloquearlo.")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = confirmChecked,
                    onClick = {
                        vm.unlockBlacklistEntry(target)
                        pendingUnlock = null
                    }
                ) { Text("Confirmar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingUnlock = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun AuditoriaScreen(vm: AtlasViewModel) {
    val apps by vm.auditedApps.collectAsState()
    var filter by remember { mutableStateOf("") }
    val filtered = apps.filter {
        filter.isBlank() || it.label.contains(filter, ignoreCase = true) || it.packageName.contains(filter, ignoreCase = true)
    }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Auditoría real de paquetes (PackageManager)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Permisos sensibles y BOOT_COMPLETED reales sin permisos invasivos.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedTextField(value = filter, onValueChange = { filter = it }, label = { Text("Filtrar app o paquete") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        }
        items(filtered, key = { it.packageName }) { app ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp)) {
                    Text(app.label + if (app.isLikelyGame) " [Juego]" else "", fontWeight = FontWeight.SemiBold)
                    Text(app.packageName, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Permisos sensibles: ${app.requestedDangerousCount} · BOOT_COMPLETED: ${if (app.hasBootCompleted) "Sí" else "No"}" +
                            if (app.criticalExcluded) " · Excluida por seguridad" else "",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun DiarioScreen(vm: AtlasViewModel) {
    val entries by vm.journal.collectAsState()
    var decryptedPreview by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Diario Keystore AES-256-GCM", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedButton(onClick = { vm.verifyJournalIntegrity() }) { Text("Verificar SHA-256") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.undoLastChange() }, modifier = Modifier.weight(1f)) { Text("Deshacer último") }
                OutlinedButton(onClick = { vm.undoAllChanges() }, modifier = Modifier.weight(1f)) { Text("Deshacer todo") }
            }
            decryptedPreview?.let {
                Text(it, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        if (entries.isEmpty()) {
            item {
                Text(
                    "Sin transacciones aún. Ejecuta un ajuste P-S-E-V-J para crear la primera entrada cifrada.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(entries, key = { it.id }) { entry ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("#${entry.seq} · ${entry.status.name} · ${entry.risk.label}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                        Text(entry.action, fontWeight = FontWeight.SemiBold)
                        Text(entry.command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        if (entry.diagnosticDetail.isNotBlank()) {
                            Text(
                                "Causa / detalle: ${entry.diagnosticDetail}",
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (entry.status.name.contains("OK")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        entry.steps.forEach { st ->
                            Text("• [${st.phase}:${st.status}] ${st.detail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("SHA-256: ${entry.hash.take(24)}…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { decryptedPreview = vm.decryptJournalPayload(entry) }) { Text("Descifrar") }
                            if (entry.reversible && !entry.rolledBack) {
                                TextButton(onClick = { vm.rollbackEntry(entry) }) { Text("Revertir") }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SistemaScreen(vm: AtlasViewModel) {
    val state by vm.persistedState.collectAsState()
    val context = LocalContext.current
    var themeName by remember { mutableStateOf("") }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Temas Material 3 Expressive (día / noche)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = state.darkModeOverride == null, onClick = { vm.setDarkModeOverride(null) }, label = { Text("Auto tema") })
                FilterChip(selected = state.darkModeOverride == false, onClick = { vm.setDarkModeOverride(false) }, label = { Text("Día") })
                FilterChip(selected = state.darkModeOverride == true, onClick = { vm.setDarkModeOverride(true) }, label = { Text("Noche") })
            }
            Text("Radio de esquinas: ${state.cornerRadiusDp} dp", style = MaterialTheme.typography.bodySmall)
            Slider(value = state.cornerRadiusDp.toFloat(), onValueChange = { vm.setCornerRadius(it.toInt()) }, valueRange = 6f..28f)
            Text("Escala de fuente: ${String.format(Locale.US, "%.2f", state.fontScale)}x", style = MaterialTheme.typography.bodySmall)
            Slider(value = state.fontScale, onValueChange = { vm.setFontScale(it) }, valueRange = 0.85f..1.3f)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = themeName, onValueChange = { themeName = it }, label = { Text("Guardar tema propio") }, modifier = Modifier.weight(1f), singleLine = true)
                Button(onClick = { vm.saveCustomTheme(themeName); themeName = "" }) { Text("Guardar") }
            }
        }
        items(ThemePreset.entries) { preset ->
            val selected = state.themePreset == preset
            Card(
                colors = CardDefaults.cardColors(containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface),
                onClick = { vm.setTheme(preset) }
            ) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(preset.displayName, fontWeight = FontWeight.Medium)
                    Text(if (selected) "Activo" else if (preset.isDark) "Oscuro" else "Claro", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        if (state.customThemes.isNotEmpty()) {
            item { Text("Temas propios guardados", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }
            items(state.customThemes, key = { it.id }) { custom ->
                Card(onClick = { vm.applyCustomTheme(custom) }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(custom.name, fontWeight = FontWeight.SemiBold)
                        Text("${custom.basePreset.displayName} · ${custom.cornerRadiusDp}dp", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("Canales, respaldo y modo seguro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                UpdateChannel.entries.forEach { ch ->
                    FilterChip(selected = state.updateChannel == ch, onClick = { vm.setUpdateChannel(ch) }, label = { Text(ch.label) })
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Modo seguro (desactiva módulos experimentales)", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Switch(checked = state.safeModeEnabled, onCheckedChange = { vm.setSafeMode(it) })
            }
            var backupPwd by remember { mutableStateOf("") }
            var importRaw by remember { mutableStateOf("") }
            var previewSummary by remember { mutableStateOf<String?>(null) }
            var verifiedRestoreJson by remember { mutableStateOf<String?>(null) }
            var qrPayloadText by remember { mutableStateOf("") }

            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Presupuesto de rendimiento en vivo", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text(vm.getMemoryBudgetSummary(), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Respaldo automático programado", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Switch(checked = state.autoBackupEnabled, onCheckedChange = { vm.setAutoBackup(it) })
            }
            OutlinedTextField(value = backupPwd, onValueChange = { backupPwd = it }, label = { Text("Contraseña respaldo AES-GCM (opcional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            OutlinedButton(onClick = {
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Respaldo v2.4")
                    putExtra(Intent.EXTRA_TEXT, vm.exportEncryptedBackup(backupPwd))
                }
                runCatching { context.startActivity(Intent.createChooser(share, "Exportar respaldo")) }
            }, modifier = Modifier.fillMaxWidth()) {
                Text(if (backupPwd.isBlank()) "Exportar respaldo JSON" else "Exportar respaldo cifrado AES-256-GCM")
            }
            OutlinedTextField(value = importRaw, onValueChange = { importRaw = it }, label = { Text("Pegar respaldo para vista previa") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    val p = vm.previewBackup(importRaw, backupPwd)
                    previewSummary = p.summary
                    verifiedRestoreJson = if (p.valid) p.payloadJson else null
                }) { Text("Vista previa") }
                Button(enabled = verifiedRestoreJson != null, onClick = {
                    verifiedRestoreJson?.let { vm.restoreFromBackupJson(it) }
                    previewSummary = null; verifiedRestoreJson = null; importRaw = ""
                }) { Text("Restaurar") }
            }
            previewSummary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }

            HorizontalDivider(Modifier.padding(vertical = 4.dp))
            Text("Tema propio por código QR (payload)", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            OutlinedTextField(value = qrPayloadText, onValueChange = { qrPayloadText = it }, label = { Text("atlascore-theme://v1/…") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { qrPayloadText = vm.exportActiveThemeQrPayload() }) { Text("Generar QR") }
                Button(onClick = { if (vm.importThemeQrPayload(qrPayloadText)) qrPayloadText = "" }) { Text("Importar QR") }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("Tabla de paridad Web / APK (v2.4.0)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(AtlasDefaults.parityMatrixV24) { row ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("${row.phase} · ${row.feature}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text("Dónde: ${row.location} · Web: ${row.webStatus} · APK: ${row.apkStatus} · Teléfono: ${row.realPhoneStatus}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Créditos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Desarrollado por John · Price627-SAS", style = MaterialTheme.typography.bodyMedium)
                    Text("Co-creado con Lilith — arquitectura, IA y diseño.", style = MaterialTheme.typography.bodyMedium)
                    Text("«Tu equipo, en su mejor punto.»", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Text("com.atlascore.android · v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Licencia OSS: Kotlin, Jetpack Compose, Material 3, DataStore, Shizuku API (Apache-2.0).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
