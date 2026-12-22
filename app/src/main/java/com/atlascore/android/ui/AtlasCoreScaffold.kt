package com.atlascore.android.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.atlascore.android.core.model.AnimationScale
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.BlacklistEntry
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.ThemePreset

private enum class AtlasTab(val label: String) {
    INICIO("Inicio"),
    HERRAMIENTAS("Ajustes"),
    MODULOS("Listas"),
    AUDITORIA("Auditoría"),
    DIARIO("Diario"),
    SISTEMA("Sistema")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AtlasCoreScaffold(viewModel: AtlasViewModel) {
    var currentTab by remember { mutableStateOf(AtlasTab.INICIO) }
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
                title = { Text("Atlas Core", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { viewModel.refreshDevice() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Actualizar lectura")
                    }
                    TextButton(onClick = { viewModel.runTodoListo() }) {
                        Text("Todo listo")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AtlasTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        AtlasTab.INICIO -> Icons.Rounded.Home
                        AtlasTab.HERRAMIENTAS -> Icons.Rounded.Tune
                        AtlasTab.MODULOS -> Icons.Rounded.Shield
                        AtlasTab.AUDITORIA -> Icons.Rounded.VerifiedUser
                        AtlasTab.DIARIO -> Icons.Rounded.Lock
                        AtlasTab.SISTEMA -> Icons.Rounded.Settings
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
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
                AtlasTab.INICIO -> InicioScreen(viewModel)
                AtlasTab.HERRAMIENTAS -> HerramientasScreen(viewModel)
                AtlasTab.MODULOS -> ModulosListasScreen(viewModel)
                AtlasTab.AUDITORIA -> AuditoriaScreen(viewModel)
                AtlasTab.DIARIO -> DiarioScreen(viewModel)
                AtlasTab.SISTEMA -> SistemaScreen(viewModel)
            }
        }
    }
}

@Composable
private fun InicioScreen(vm: AtlasViewModel) {
    val snap by vm.snapshot.collectAsState()
    val state by vm.persistedState.collectAsState()
    val sz by vm.shizukuStatus.collectAsState()
    val warnings by vm.startupWarnings.collectAsState()
    val context = LocalContext.current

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
                    Text("Salud y estado real", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Batería: ${snap.batteryPct}% (${if (snap.charging) "Cargando" else "En descarga"}) · " +
                            "Temperatura: ${"%.1f".format(snap.tempCelsius)} °C (${snap.thermalStatusLabel})",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "RAM: ${snap.ramUsedMb}/${snap.ramTotalMb} MB · Disco: ${snap.storageUsedGb}/${snap.storageTotalGb} GB",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "DNS privado (solo lectura): ${snap.privateDnsHost}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        "Modo: ${
                            when (snap.privilegeMode) {
                                PrivilegeMode.SHIZUKU_UID2000 -> "Shizuku UID ${sz.uid} (autorizado)"
                                PrivilegeMode.WRITE_SECURE_SETTINGS -> "WRITE_SECURE_SETTINGS"
                                PrivilegeMode.AXMANAGER_UID2000 -> "AxManager UID 2000"
                                PrivilegeMode.READ_ONLY_NO_SHIZUKU -> "Sin Shizuku (solo lectura UID 2000)"
                            }
                        }",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = { vm.runTodoListo() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                        Spacer(Modifier.padding(4.dp))
                        Text("Todo listo")
                    }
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
                        warnings.forEach { w ->
                            Text(w, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = {
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Atlas Core — Diagnóstico redactado")
                                putExtra(Intent.EXTRA_TEXT, vm.buildRedactedDiagnostics())
                            }
                            runCatching {
                                context.startActivity(Intent.createChooser(share, "Exportar diagnóstico redactado"))
                            }
                        }) {
                            Text("Exportar diagnóstico redactado")
                        }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Shizuku y ADB inalámbrico", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Instalado: ${if (snap.shizukuInstalled) "Sí" else "No"} · Servicio: ${if (sz.binderAlive) "Activo" else "Detenido"} · " +
                            "Permiso API_V23: ${if (sz.permissionGranted) "Concedido (UID ${sz.uid})" else "Pendiente"}",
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
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"))
                                )
                            }
                        }) { Text("Play Store") }
                        OutlinedButton(onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases"))
                                )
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
                    Text(
                        "Guía rápida: Opciones de desarrollador → Depuración inalámbrica → Emparejar con Shizuku → Tocar Autorizar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text("Perfiles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                        Text(profile.description, style = MaterialTheme.typography.bodySmall)
                    }
                    Text(if (active) "Activo" else "${profile.animationScale.value}x", fontFamily = FontFamily.Monospace)
                }
            }
        }

        if (state.savedExitAnimationScale != null) {
            item {
                OutlinedButton(
                    onClick = { vm.exitProfileAndRestore() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Salir de perfil y restaurar snapshot exacto")
                }
            }
        }
        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun HerramientasScreen(vm: AtlasViewModel) {
    val snap by vm.snapshot.collectAsState()

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Escalas de animación (P-S-E-V-J)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Actual real: window=${snap.windowAnimationScale}x · transition=${snap.transitionAnimationScale}x · animator=${snap.animatorDurationScale}x",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (snap.privilegeMode == PrivilegeMode.READ_ONLY_NO_SHIZUKU) {
                        Text(
                            "Solo lectura sin WRITE_SECURE_SETTINGS/Shizuku. Ningún cambio se simula.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        AnimationScale.entries.forEach { scale ->
                            OutlinedButton(
                                onClick = { vm.applyAnimationScale(scale) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("${scale.value}x", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Módulos declarativos Fase 1", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(AtlasDefaults.declarativeModules) { mod ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(mod.title, fontWeight = FontWeight.SemiBold)
                    Text("${mod.id} · v${mod.version}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    if (mod.experimental || mod.note.isNotEmpty()) {
                        Text(
                            if (mod.note.isNotEmpty()) mod.note else "Experimental / solo lectura",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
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
                    OutlinedTextField(
                        value = newPrefix,
                        onValueChange = { newPrefix = it },
                        label = { Text("Prefijo exacto") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newSub,
                        onValueChange = { newSub = it },
                        label = { Text("Subcomando") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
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
                                Text("${rule.prefix} ${rule.subcommand}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("${rule.risk} · ${rule.allowedValues}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = rule.enabled, onCheckedChange = { vm.toggleAllowlistRule(rule.id, it) })
                        }
                    }
                }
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

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Auditoría real de paquetes (PackageManager)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Doze/wakelocks dumpsys requieren UID 2000; aquí se leen permisos sensibles y BOOT_COMPLETED reales sin permisos extra.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
        }
        items(apps, key = { it.packageName }) { app ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp)) {
                    Text(app.label, fontWeight = FontWeight.SemiBold)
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
                        Text("#${entry.seq} · ${entry.status.name} · ${entry.risk.name}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                        Text(entry.action, fontWeight = FontWeight.SemiBold)
                        Text(entry.command, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                        Text("SHA-256: ${entry.hash.take(24)}…", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { decryptedPreview = vm.decryptJournalPayload(entry) }) {
                                Text("Descifrar")
                            }
                            if (entry.reversible && !entry.rolledBack) {
                                TextButton(onClick = { vm.rollbackEntry(entry) }) {
                                    Text("Revertir")
                                }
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

    LazyColumn(
        Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Temas Material 3 Expressive", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(ThemePreset.entries) { preset ->
            val selected = state.themePreset == preset
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                ),
                onClick = { vm.setTheme(preset) }
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(preset.displayName, fontWeight = FontWeight.Medium)
                    Text(if (selected) "Activo" else if (preset.isDark) "Oscuro" else "Claro", style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item { HorizontalDivider(Modifier.padding(vertical = 8.dp)) }

        item {
            Text("Tabla de paridad Web / APK (v2.2)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
        items(AtlasDefaults.parityMatrixV22) { row ->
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
                    Text("com.atlascore.android · Price627-SAS/atlas-core-android", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
