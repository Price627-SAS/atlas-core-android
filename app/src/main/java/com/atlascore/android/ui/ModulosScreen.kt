package com.atlascore.android.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasModuleSpec
import com.atlascore.android.core.model.PrivilegeMode
import com.atlascore.android.core.model.StoreModuleSpec
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.ui.components.AtlasCard
import com.atlascore.android.ui.components.AtlasPillLabel
import com.atlascore.android.ui.theme.LocalAtlasColors

enum class UnifiedModuleOrigin(val label: String) {
    INTEGRATED_ACTION("Integrado en sistema"),
    DECLARATIVE_CONTRACT("Núcleo verificable"),
    SIGNED_PACK("Pack verificado")
}

private enum class CatalogStatusFilter(val label: String) {
    ALL("Todos"),
    ACTIVE("Activos"),
    AVAILABLE("Disponibles"),
    REVOKED("Revocados")
}

data class IntegratedModuleSpec(
    val id: String,
    val title: String,
    val category: String,
    val version: String,
    val plainSummary: String,
    val requirement: String,
    val riskLevel: String,
    val minApi: Int,
    val routeKey: String,
    val revertHint: String
)

private data class UnifiedCatalogEntry(
    val id: String,
    val title: String,
    val category: String,
    val version: String,
    val origin: UnifiedModuleOrigin,
    val plainSummary: String,
    val technicalDetail: String,
    val requirement: String,
    val riskLevel: String,
    val compatibilityText: String,
    val isCompatible: Boolean,
    val isActive: Boolean,
    val isRevoked: Boolean,
    val isRisky: Boolean,
    val reversible: Boolean,
    val revertStrategy: String,
    val integrityText: String,
    val tags: List<String> = emptyList(),
    val storeSpec: StoreModuleSpec? = null,
    val declarativeSpec: AtlasModuleSpec? = null,
    val integratedSpec: IntegratedModuleSpec? = null
)

private val INTEGRATED_CATALOG_MODULES: List<IntegratedModuleSpec> = listOf(
    IntegratedModuleSpec(
        id = "int.display_sw",
        title = "Ancho mínimo (sw dp) y DPI",
        category = "Pantalla",
        version = "4.2.8",
        plainSummary = "Calcula tu ancho mínimo real y aplica valores seguros (320–720 dp) con restauración inmediata.",
        requirement = "Shizuku UID 2000",
        riskLevel = "Normal",
        minApi = 29,
        routeKey = "ROUTE_PANTALLA",
        revertHint = "Pulsa «Restaurar anterior» o «De fábrica» para volver al DPI original."
    ),
    IntegratedModuleSpec(
        id = "int.gpu_hwui",
        title = "Selector de renderizado GPU (HWUI)",
        category = "Gráficos",
        version = "4.2.8",
        plainSummary = "Detecta SoC/GPU real y permite alternar SkiaGL, Vulkan o ANGLE según soporte del teléfono.",
        requirement = "Shizuku UID 2000 + Vulkan compatible",
        riskLevel = "Avanzado",
        minApi = 29,
        routeKey = "ROUTE_PANTALLA",
        revertHint = "Vuelve al modo predeterminado del fabricante cuando quieras."
    ),
    IntegratedModuleSpec(
        id = "int.dev_options",
        title = "Opciones de desarrollador (9 áreas)",
        category = "Diagnóstico",
        version = "4.2.8",
        plainSummary = "Agrupa animaciones, depuración, red, renderizado, entrada, audio, energía, pantalla y servicios.",
        requirement = "Solo lectura o Shizuku / Ajustes Android",
        riskLevel = "Avanzado",
        minApi = 29,
        routeKey = "ROUTE_DEVELOPER",
        revertHint = "Cada opción incluye botones Normal, Óptimo recomendado y Revertir."
    ),
    IntegratedModuleSpec(
        id = "int.running_services",
        title = "Servicios en ejecución del sistema",
        category = "Diagnóstico",
        version = "4.2.8",
        plainSummary = "Acceso directo al monitor nativo de procesos activos en memoria de Android.",
        requirement = "Ajustes de desarrollador habilitados",
        riskLevel = "Seguro",
        minApi = 29,
        routeKey = "ACTION_RUNNING_SERVICES",
        revertHint = "Solo inspección; no modifica procesos."
    ),
    IntegratedModuleSpec(
        id = "int.battery_unrestricted",
        title = "Exclusión de optimización de batería",
        category = "Batería",
        version = "4.2.8",
        plainSummary = "Abre la solicitud oficial de Android para mantener activas sesiones de juego y reversión automática.",
        requirement = "Permiso manual del usuario en Android",
        riskLevel = "Seguro",
        minApi = 29,
        routeKey = "ACTION_BATTERY_UNRESTRICTED",
        revertHint = "Reversible en Ajustes → Aplicaciones → Atlas Core → Batería."
    ),
    IntegratedModuleSpec(
        id = "int.storage_vault",
        title = "Limpiar espacio y papelera reversible",
        category = "Almacenamiento",
        version = "4.2.8",
        plainSummary = "Escaneo real con ruta completa, tipo de archivo, origen, nivel de seguridad y papelera reversible.",
        requirement = "Almacenamiento / Carpeta elegida / Todos los archivos opcional",
        riskLevel = "Seguro",
        minApi = 29,
        routeKey = "ROUTE_LIMPIAR_STORAGE",
        revertHint = "Restaura cualquier lote o archivo individual desde la Papelera interna."
    ),
    IntegratedModuleSpec(
        id = "int.thermal_guard",
        title = "Guarda térmica preventiva (≥39–42 °C)",
        category = "Rendimiento",
        version = "4.2.8",
        plainSummary = "Supervisa la temperatura real de batería/sistema y pospone tareas pesadas si supera el umbral.",
        requirement = "Sensores integrados",
        riskLevel = "Seguro",
        minApi = 29,
        routeKey = "ROUTE_INICIO",
        revertHint = "Activable o pausable manualmente desde Inicio."
    ),
    IntegratedModuleSpec(
        id = "int.network_dns",
        title = "Perfiles de DNS privado y prueba de latencia",
        category = "Red",
        version = "4.2.8",
        plainSummary = "Mide latencia real TLS y alterna perfiles seguros (Cloudflare, Quad9, Mullvad, AdGuard o Auto).",
        requirement = "Shizuku UID 2000",
        riskLevel = "Normal",
        minApi = 29,
        routeKey = "ROUTE_AVANZADO",
        revertHint = "Guarda tu DNS previo en el Diario para restaurarlo en un toque."
    ),
    IntegratedModuleSpec(
        id = "int.accessibility_detector",
        title = "Detector automático de juegos en ventana",
        category = "Automatización",
        version = "4.2.8",
        plainSummary = "Detecta inicio y salida de juegos sin leer contenido de pantalla ni contraseñas.",
        requirement = "Servicio de Accesibilidad (canRetrieveWindowContent=false)",
        riskLevel = "Seguro",
        minApi = 29,
        routeKey = "ROUTE_JUEGOS",
        revertHint = "Desactiva el servicio en Accesibilidad en cualquier momento."
    ),
    IntegratedModuleSpec(
        id = "int.panel_diagnostics",
        title = "Comprobación integral (12 puntos)",
        category = "Privacidad",
        version = "4.2.8",
        plainSummary = "Evalúa memoria, temperatura, almacenamiento, red, permisos, juegos y pantalla en tiempo real.",
        requirement = "Integrado en la app",
        riskLevel = "Seguro",
        minApi = 29,
        routeKey = "ACTION_TODO_LISTO",
        revertHint = "Solo lectura y evaluación; no realiza cambios destructivos."
    )
)

@Composable
fun ModulosCatalogScreen(
    vm: AtlasViewModel,
    onNavigateCatalogAction: (String) -> Unit = {}
) {
    val ac = LocalAtlasColors.current
    val state by vm.persistedState.collectAsState()
    val snap by vm.snapshot.collectAsState()
    val audio by vm.audioReport.collectAsState()
    val revokedStoreIds by vm.catalogRevokedIds.collectAsState()
    val revocationVerified by vm.catalogRevocationVerified.collectAsState()
    val catalogChecking by vm.catalogChecking.collectAsState()

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE
    val sdkInt = Build.VERSION.SDK_INT
    val shizukuReady = snap.privilegeMode == PrivilegeMode.SHIZUKU_UID2000

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Todas") }
    var statusFilter by remember { mutableStateOf(CatalogStatusFilter.ALL) }
    var riskFilter by remember { mutableStateOf("Todos") }
    var visibleLimit by remember { mutableIntStateOf(24) }
    var detailEntry by remember { mutableStateOf<UnifiedCatalogEntry?>(null) }
    var pendingRiskConfirm by remember { mutableStateOf<UnifiedCatalogEntry?>(null) }
    var doubleConfirmCheck by remember { mutableStateOf(false) }
    var showExtraSection by remember { mutableStateOf(false) }
    var newSourceUrl by remember { mutableStateOf("") }

    // ONE unified catalog: 48 signed packs + 10 core contracts + 10 integrated Android tools, deduplicated by id
    val unifiedEntries = remember(
        state.enabledModuleIds,
        state.revokedModuleIds,
        state.installedStoreModuleIds,
        revokedStoreIds,
        sdkInt,
        shizukuReady
    ) {
        val raw = mutableListOf<UnifiedCatalogEntry>()

        DefaultModuleCatalog.curatedModules.forEach { mod ->
            val isRevoked = mod.id in revokedStoreIds || mod.id in state.revokedModuleIds
            val installed = !isRevoked && mod.id in state.installedStoreModuleIds
            val integrity = DefaultModuleCatalog.verifyModuleIntegrity(mod)
            val risky = !mod.riskLevel.equals("Seguro", ignoreCase = true)
            val needsShizuku = mod.requiredBridge.contains("Shizuku", ignoreCase = true)
            val compat = if (needsShizuku && !shizukuReady) {
                "Android ${Build.VERSION.RELEASE} (requiere Shizuku para aplicar)"
            } else {
                "Compatible con Android ${Build.VERSION.RELEASE} (API $sdkInt)"
            }
            raw += UnifiedCatalogEntry(
                id = mod.id,
                title = mod.title,
                category = mod.category,
                version = mod.version,
                origin = UnifiedModuleOrigin.SIGNED_PACK,
                plainSummary = AntiJargon.humanizeForBeginners(mod.beginnerSummary.ifBlank { mod.description }, true),
                technicalDetail = mod.advancedDetail.ifBlank { mod.description },
                requirement = AntiJargon.humanizeForBeginners(mod.requiredBridge, isBeginner),
                riskLevel = mod.riskLevel,
                compatibilityText = compat,
                isCompatible = true,
                isActive = installed,
                isRevoked = isRevoked,
                isRisky = risky,
                reversible = mod.reversible,
                revertStrategy = mod.rollbackStrategy,
                integrityText = if (integrity.valid) "Verificado SHA-256 (${mod.sha256.take(12)}…)" else integrity.reason,
                tags = mod.tags,
                storeSpec = mod
            )
        }

        AtlasDefaults.declarativeModules.forEach { mod ->
            val isRevoked = mod.revoked || mod.id in state.revokedModuleIds
            val enabled = !isRevoked && mod.id in state.enabledModuleIds
            val risky = mod.experimental
            raw += UnifiedCatalogEntry(
                id = mod.id,
                title = mod.title,
                category = mod.category.label,
                version = mod.version,
                origin = UnifiedModuleOrigin.DECLARATIVE_CONTRACT,
                plainSummary = AntiJargon.humanizeForBeginners(
                    mod.note.ifBlank { mod.preconditions },
                    isBeginner
                ),
                technicalDetail = "Precondiciones: ${mod.preconditions} | Claves: ${mod.snapshotKeys.joinToString(", ")}",
                requirement = AntiJargon.humanizeForBeginners(mod.preconditions, isBeginner),
                riskLevel = if (mod.experimental) "Avanzado" else "Seguro",
                compatibilityText = "Android ${Build.VERSION.RELEASE} (API $sdkInt)",
                isCompatible = true,
                isActive = enabled,
                isRevoked = isRevoked,
                isRisky = risky,
                reversible = true,
                revertStrategy = mod.rollbackStrategy,
                integrityText = "${mod.signer} · ${mod.sha256Hint}",
                declarativeSpec = mod
            )
        }

        INTEGRATED_CATALOG_MODULES.forEach { item ->
            val apiOk = sdkInt >= item.minApi
            val risky = !item.riskLevel.equals("Seguro", ignoreCase = true)
            raw += UnifiedCatalogEntry(
                id = item.id,
                title = item.title,
                category = item.category,
                version = item.version,
                origin = UnifiedModuleOrigin.INTEGRATED_ACTION,
                plainSummary = item.plainSummary,
                technicalDetail = "Integrado nativamente en Atlas Core v${item.version} · API mínima ${item.minApi}.",
                requirement = item.requirement,
                riskLevel = item.riskLevel,
                compatibilityText = if (apiOk) "Disponible en este equipo (API $sdkInt)" else "Requiere Android API ${item.minApi}",
                isCompatible = apiOk,
                isActive = true,
                isRevoked = false,
                isRisky = risky,
                reversible = true,
                revertStrategy = item.revertHint,
                integrityText = "Integrado en la app (sin descargas externas)",
                integratedSpec = item
            )
        }

        raw.distinctBy { it.id }
    }

    val categories = remember(unifiedEntries) {
        listOf("Todas") + unifiedEntries.map { it.category }.distinct().sorted()
    }
    val riskLevels = remember { listOf("Todos", "Seguro", "Normal", "Avanzado", "Riesgo") }

    val filteredEntries = remember(unifiedEntries, searchQuery, selectedCategory, statusFilter, riskFilter) {
        val q = searchQuery.trim()
        unifiedEntries.filter { entry ->
            val catOk = selectedCategory == "Todas" || entry.category.equals(selectedCategory, ignoreCase = true)
            val statusOk = when (statusFilter) {
                CatalogStatusFilter.ALL -> true
                CatalogStatusFilter.ACTIVE -> entry.isActive && !entry.isRevoked
                CatalogStatusFilter.AVAILABLE -> !entry.isActive && !entry.isRevoked
                CatalogStatusFilter.REVOKED -> entry.isRevoked
            }
            val riskOk = riskFilter == "Todos" || entry.riskLevel.equals(riskFilter, ignoreCase = true)
            val textOk = q.isEmpty() ||
                entry.title.contains(q, ignoreCase = true) ||
                entry.plainSummary.contains(q, ignoreCase = true) ||
                entry.category.contains(q, ignoreCase = true) ||
                entry.tags.any { it.contains(q, ignoreCase = true) }
            catOk && statusOk && riskOk && textOk
        }
    }

    val visibleEntries = remember(filteredEntries, visibleLimit) {
        filteredEntries.take(visibleLimit)
    }

    fun executeCatalogAction(entry: UnifiedCatalogEntry, enable: Boolean) {
        when {
            entry.storeSpec != null -> vm.toggleStoreModule(entry.storeSpec, enable)
            entry.declarativeSpec != null -> vm.toggleModuleEnabled(entry.declarativeSpec.id, enable)
            entry.integratedSpec != null -> onNavigateCatalogAction(entry.integratedSpec.routeKey)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "Catálogo único (${unifiedEntries.size} integrados)",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(
                        if (revocationVerified) {
                            "Todos integrados en Atlas Core (sin descargas externas) · Lista de seguridad al día."
                        } else {
                            "Un solo catálogo con todos los módulos integrados, estado real, requisitos y reversión."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (revocationVerified) ac.ok else ac.inkMuted
                    )
                }
                OutlinedButton(
                    enabled = !catalogChecking,
                    shape = RoundedCornerShape(10.dp),
                    onClick = { vm.verifyAndCheckCatalogUpdates() }
                ) {
                    Text(if (catalogChecking) "Revisando…" else "Verificar", fontSize = 11.sp, color = ac.accent, maxLines = 1)
                }
            }
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    visibleLimit = 24
                },
                label = { Text("Buscar módulo, categoría o función…") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CatalogStatusFilter.entries.forEach { st ->
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = {
                            statusFilter = st
                            visibleLimit = 24
                        },
                        label = { Text(st.label, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ac.accentSoft,
                            selectedLabelColor = ac.accent,
                            containerColor = ac.surface2,
                            labelColor = ac.inkMuted
                        )
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    val count = if (cat == "Todas") unifiedEntries.size else unifiedEntries.count { it.category.equals(cat, ignoreCase = true) }
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = {
                            selectedCategory = cat
                            visibleLimit = 24
                        },
                        label = { Text("$cat ($count)", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ac.accentSoft,
                            selectedLabelColor = ac.accent,
                            containerColor = ac.surface2,
                            labelColor = ac.inkMuted
                        )
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                riskLevels.forEach { r ->
                    FilterChip(
                        selected = riskFilter == r,
                        onClick = { riskFilter = r },
                        label = { Text("Riesgo: $r", fontSize = 11.sp, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ac.accentSoft,
                            selectedLabelColor = ac.accent,
                            containerColor = ac.surface2,
                            labelColor = ac.inkMuted
                        )
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "No hay módulos que coincidan con los filtros actuales.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ac.inkMuted
                    )
                }
            }
        } else {
            items(visibleEntries, key = { it.id }) { entry ->
                val riskColor = when {
                    entry.riskLevel.equals("Seguro", true) -> ac.ok
                    entry.riskLevel.equals("Normal", true) -> ac.accent
                    entry.riskLevel.equals("Avanzado", true) -> ac.warn
                    else -> ac.danger
                }
                AtlasCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = entry.isActive && !entry.isRevoked && entry.origin != UnifiedModuleOrigin.INTEGRATED_ACTION,
                    onClick = { detailEntry = entry }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${entry.title} · v${entry.version}",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium,
                                color = ac.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${entry.category} · ${entry.origin.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted
                            )
                        }
                        when {
                            entry.isRevoked -> {
                                AtlasPillLabel("Revocado", color = ac.danger, bgColor = ac.dangerSoft)
                            }
                            entry.integratedSpec != null -> {
                                OutlinedButton(
                                    shape = RoundedCornerShape(10.dp),
                                    enabled = entry.isCompatible,
                                    onClick = {
                                        if (entry.isRisky) {
                                            doubleConfirmCheck = false
                                            pendingRiskConfirm = entry
                                        } else {
                                            executeCatalogAction(entry, true)
                                        }
                                    }
                                ) { Text("Abrir", fontSize = 12.sp, color = ac.accent, maxLines = 1) }
                            }
                            entry.declarativeSpec != null -> {
                                Switch(
                                    checked = entry.isActive,
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = ac.accentInk,
                                        checkedTrackColor = ac.accent,
                                        uncheckedThumbColor = ac.inkMuted,
                                        uncheckedTrackColor = ac.surface2,
                                        uncheckedBorderColor = ac.borderStrong
                                    ),
                                    onCheckedChange = { wantEnable ->
                                        if (wantEnable && entry.isRisky) {
                                            doubleConfirmCheck = false
                                            pendingRiskConfirm = entry
                                        } else {
                                            executeCatalogAction(entry, wantEnable)
                                        }
                                    }
                                )
                            }
                            else -> {
                                OutlinedButton(
                                    shape = RoundedCornerShape(10.dp),
                                    onClick = {
                                        val wantEnable = !entry.isActive
                                        if (wantEnable && entry.isRisky) {
                                            doubleConfirmCheck = false
                                            pendingRiskConfirm = entry
                                        } else {
                                            executeCatalogAction(entry, wantEnable)
                                        }
                                    }
                                ) {
                                    Text(
                                        if (entry.isActive) "Revertir / Quitar" else "Activar",
                                        fontSize = 12.sp,
                                        color = if (entry.isActive) ac.ok else ac.accent,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AtlasPillLabel(
                            text = when {
                                entry.isRevoked -> "Revocado"
                                entry.integratedSpec != null -> "Integrado"
                                entry.isActive -> "Activo"
                                else -> "Disponible"
                            },
                            color = if (entry.isActive && !entry.isRevoked) ac.ok else ac.inkMuted,
                            bgColor = if (entry.isActive && !entry.isRevoked) ac.okSoft else ac.surface2
                        )
                        AtlasPillLabel("Riesgo: ${entry.riskLevel}", color = riskColor, bgColor = ac.surface2)
                    }

                    Text(entry.plainSummary, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                    Text("Compatibilidad: ${entry.compatibilityText}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    Text("Requisito: ${entry.requirement}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                }
            }

            if (filteredEntries.size > visibleEntries.size) {
                item {
                    OutlinedButton(
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { visibleLimit += 24 }
                    ) {
                        Text("Mostrar más (${filteredEntries.size - visibleEntries.size} restantes)", color = ac.accent)
                    }
                }
            }
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showExtraSection = !showExtraSection },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Sonda de audio y fuentes comunitarias",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(if (showExtraSection) "Ocultar" else "Ver", color = ac.accent, fontSize = 12.sp)
                }
                if (showExtraSection) {
                    HorizontalDivider(color = ac.border)
                    Text(
                        "Audio hardware: NS=${if (audio.noiseSuppressorAvailable) "Sí" else "No"} · AEC=${if (audio.echoCancelerAvailable) "Sí" else "No"} · AGC=${if (audio.autoGainControlAvailable) "Sí" else "No"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.ink
                    )
                    Text("Salidas activas: ${audio.activeOutputs.joinToString(", ").ifEmpty { "Predeterminada" }}", style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    Text(AntiJargon.humanizeForBeginners(audio.note, isBeginner), style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    HorizontalDivider(color = ac.border)
                    state.communitySources.forEach { src ->
                        Text("• $src", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    }
                    OutlinedTextField(
                        value = newSourceUrl,
                        onValueChange = { newSourceUrl = it },
                        label = { Text("https://repo.mi-servidor.dev/catalog.json") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Button(
                        onClick = {
                            vm.addCommunitySource(newSourceUrl)
                            newSourceUrl = ""
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                    ) { Text("Añadir fuente HTTPS") }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    detailEntry?.let { entry ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { detailEntry = null },
            title = { Text("${entry.title} (v${entry.version})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AtlasPillLabel(entry.category, color = ac.accent, bgColor = ac.accentSoft)
                        AtlasPillLabel("Riesgo: ${entry.riskLevel}", color = ac.ink, bgColor = ac.surface2)
                    }
                    Text(entry.plainSummary, style = MaterialTheme.typography.bodyMedium, color = ac.ink)
                    Text("Compatibilidad: ${entry.compatibilityText}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("Requisito: ${entry.requirement}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("Reversible: ${entry.revertStrategy}", style = MaterialTheme.typography.bodySmall, color = ac.ok)
                    Text("Integridad: ${entry.integrityText}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    if (!isBeginner && entry.technicalDetail.isNotBlank()) {
                        Text(entry.technicalDetail, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
                    }
                }
            },
            confirmButton = {
                if (!entry.isRevoked) {
                    Button(
                        colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                        onClick = {
                            detailEntry = null
                            val wantEnable = entry.integratedSpec != null || !entry.isActive
                            if (wantEnable && entry.isRisky) {
                                doubleConfirmCheck = false
                                pendingRiskConfirm = entry
                            } else {
                                executeCatalogAction(entry, wantEnable)
                            }
                        }
                    ) {
                        Text(
                            when {
                                entry.integratedSpec != null -> "Abrir herramienta"
                                entry.isActive -> "Desactivar y revertir"
                                else -> "Activar ahora"
                            }
                        )
                    }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (entry.declarativeSpec != null) {
                        TextButton(onClick = {
                            vm.toggleModuleRevoked(entry.declarativeSpec.id, !entry.isRevoked)
                            detailEntry = null
                        }) {
                            Text(if (entry.isRevoked) "Restaurar" else "Revocar", color = ac.warn)
                        }
                    }
                    TextButton(onClick = { detailEntry = null }) { Text("Cerrar", color = ac.inkMuted) }
                }
            }
        )
    }

    pendingRiskConfirm?.let { entry ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { pendingRiskConfirm = null },
            title = { Text("Doble confirmación (${entry.riskLevel})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(entry.title, fontWeight = FontWeight.SemiBold, color = ac.ink)
                    Text(entry.plainSummary, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    Text("Cómo revertir: ${entry.revertStrategy}", style = MaterialTheme.typography.labelSmall, color = ac.ok)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = doubleConfirmCheck, onCheckedChange = { doubleConfirmCheck = it })
                        Text("Entiendo los requisitos y el efecto en mi dispositivo.", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = doubleConfirmCheck,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        val target = entry
                        pendingRiskConfirm = null
                        executeCatalogAction(target, true)
                    }
                ) { Text("Confirmar y aplicar") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRiskConfirm = null }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}
