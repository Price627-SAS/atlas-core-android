package com.atlascore.android.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.atlascore.android.core.data.DefaultModuleCatalog
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasModuleSpec
import com.atlascore.android.core.model.StoreModuleSpec
import com.atlascore.android.core.model.UxMode
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.ui.components.AtlasCard
import com.atlascore.android.ui.components.AtlasPillLabel
import com.atlascore.android.ui.components.StoreModulesCatalogCard
import com.atlascore.android.ui.theme.LocalAtlasColors

@Composable
fun ModulosCatalogScreen(vm: AtlasViewModel) {
    val state by vm.persistedState.collectAsState()
    val audio by vm.audioReport.collectAsState()
    val revokedStoreIds by vm.catalogRevokedIds.collectAsState()
    val revocationVerified by vm.catalogRevocationVerified.collectAsState()
    val catalogChecking by vm.catalogChecking.collectAsState()
    var subTab by remember { mutableIntStateOf(0) } // 0=Catálogo, 1=Instalados, 2=Updates, 3=Revocados
    var newSourceUrl by remember { mutableStateOf("") }

    // Deduplicate strictly by id so zero duplicate modules ever render.
    val uniqueModules = remember { AtlasDefaults.declarativeModules.distinctBy { it.id } }

    val modules = uniqueModules.filter { mod ->
        val isRevoked = mod.revoked || mod.id in state.revokedModuleIds
        when (subTab) {
            1 -> mod.installed && !isRevoked
            2 -> mod.updateAvailable && !isRevoked
            3 -> isRevoked
            else -> true
        }
    }

    val isBeginner = state.uxMode == UxMode.PRINCIPIANTE

    LazyColumnModulos(
        totalUniqueCount = uniqueModules.size,
        subTab = subTab,
        onSelectSubTab = { subTab = it },
        modules = modules,
        enabledIds = state.enabledModuleIds,
        revokedIds = state.revokedModuleIds,
        sources = state.communitySources,
        newSourceUrl = newSourceUrl,
        onSourceChange = { newSourceUrl = it },
        onAddSource = {
            vm.addCommunitySource(newSourceUrl)
            newSourceUrl = ""
        },
        onToggleEnabled = { id, enabled -> vm.toggleModuleEnabled(id, enabled) },
        onToggleRevoke = { id, revoke -> vm.toggleModuleRevoked(id, revoke) },
        audioSummary = if (isBeginner) {
            "Reducción de ruido: ${if (audio.noiseSuppressorAvailable) "Sí" else "No"} · Cancelación de eco: ${if (audio.echoCancelerAvailable) "Sí" else "No"}"
        } else {
            "NS=${if (audio.noiseSuppressorAvailable) "Sí" else "No"} · AEC=${if (audio.echoCancelerAvailable) "Sí" else "No"} · AGC=${if (audio.autoGainControlAvailable) "Sí" else "No"}"
        },
        audioOutputs = audio.activeOutputs.joinToString(", ").ifEmpty { "Sin salidas detectadas" },
        audioNote = AntiJargon.humanizeForBeginners(audio.note, isBeginner),
        storeModules = DefaultModuleCatalog.curatedModules,
        installedStoreIds = state.installedStoreModuleIds,
        revokedStoreIds = revokedStoreIds,
        revocationVerified = revocationVerified,
        catalogChecking = catalogChecking,
        onCheckCatalogUpdates = { vm.verifyAndCheckCatalogUpdates() },
        onToggleStoreModule = { spec, enable -> vm.toggleStoreModule(spec, enable) },
        isBeginner = isBeginner
    )
}

@Composable
private fun LazyColumnModulos(
    totalUniqueCount: Int,
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
    modules: List<AtlasModuleSpec>,
    enabledIds: Set<String>,
    revokedIds: Set<String>,
    sources: List<String>,
    newSourceUrl: String,
    onSourceChange: (String) -> Unit,
    onAddSource: () -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onToggleRevoke: (String, Boolean) -> Unit,
    audioSummary: String,
    audioOutputs: String,
    audioNote: String,
    storeModules: List<StoreModuleSpec>,
    installedStoreIds: Set<String>,
    revokedStoreIds: Set<String>,
    revocationVerified: Boolean,
    catalogChecking: Boolean,
    onCheckCatalogUpdates: () -> Unit,
    onToggleStoreModule: (StoreModuleSpec, Boolean) -> Unit,
    isBeginner: Boolean
) {
    val ac = LocalAtlasColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (isBeginner) "Complementos verificados ($totalUniqueCount)" else "Módulos declarativos ($totalUniqueCount)",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Text(
                    if (isBeginner) "Complementos comprobados antes de instalarse. Cada uno se puede activar o quitar de forma segura."
                    else "Activa, desactiva o revoca cada contrato SHA-256. Sin código arbitrario ni shell libre.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Catálogo", "Instalados", "Actualizaciones", "Revocados").forEachIndexed { i, label ->
                    FilterChip(
                        selected = subTab == i,
                        onClick = { onSelectSubTab(i) },
                        label = { Text(label) },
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

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (isBeginner) "Comprobación real de sonido" else "Sonda real de audio nativo",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = ac.ink
                    )
                    AtlasPillLabel(text = "Hardware", color = ac.accent, bgColor = ac.accentSoft)
                }
                Text(audioSummary, fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                Text("Salidas: $audioOutputs", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text(audioNote, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
        }

        item {
            StoreModulesCatalogCard(
                modules = storeModules,
                installedIds = installedStoreIds,
                revokedIds = revokedStoreIds,
                revocationVerified = revocationVerified,
                catalogChecking = catalogChecking,
                onCheckUpdates = onCheckCatalogUpdates,
                onInstallToggle = onToggleStoreModule,
                isBeginner = isBeginner
            )
        }

        if (modules.isEmpty()) {
            item {
                AtlasCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Sin módulos en esta vista.", style = MaterialTheme.typography.bodyMedium, color = ac.inkMuted)
                }
            }
        } else {
            items(modules.size, key = { modules[it].id }) { idx ->
                val mod = modules[idx]
                val isRevoked = mod.revoked || mod.id in revokedIds
                val isEnabled = !isRevoked && mod.id in enabledIds
                AtlasCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlighted = isEnabled && !mod.experimental
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${mod.title} · v${mod.version}",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleMedium,
                                color = ac.ink
                            )
                            Text(
                                if (isBeginner) "${mod.category.label} · Complemento verificado" else "${mod.id} · ${mod.category.label}",
                                fontFamily = if (isBeginner) FontFamily.Default else FontFamily.Monospace,
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.inkMuted
                            )
                        }
                        Switch(
                            checked = isEnabled,
                            enabled = !isRevoked,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ac.accentInk,
                                checkedTrackColor = ac.accent,
                                uncheckedThumbColor = ac.inkMuted,
                                uncheckedTrackColor = ac.surface2,
                                uncheckedBorderColor = ac.borderStrong
                            ),
                            onCheckedChange = { onToggleEnabled(mod.id, it) }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (isRevoked) {
                            AtlasPillLabel("Revocado", color = ac.danger, bgColor = ac.dangerSoft)
                        } else if (isEnabled) {
                            AtlasPillLabel("Activo", color = ac.ok, bgColor = ac.okSoft)
                        } else {
                            AtlasPillLabel("Desactivado", color = ac.inkMuted, bgColor = ac.surface2)
                        }
                        if (mod.experimental) {
                            AtlasPillLabel("Experimental", color = ac.warn, bgColor = ac.warnSoft)
                        }
                    }

                    HorizontalDivider(color = ac.border)

                    if (isBeginner) {
                        Text(AntiJargon.humanizeForBeginners("Requisitos: ${mod.preconditions}", true), style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        Text("Se puede deshacer de inmediato si lo apagas.", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                    } else {
                        Text("Precondiciones: ${mod.preconditions}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        Text(
                            "Snapshot: ${mod.snapshotKeys.joinToString(", ")}",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                        Text("Rollback: ${mod.rollbackStrategy}", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                        Text(
                            "Firmante: ${mod.signer} · ${mod.publicKeyHint} · ${mod.sha256Hint}",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = ac.inkMuted
                        )
                    }
                    if (mod.note.isNotEmpty()) {
                        Text(AntiJargon.humanizeForBeginners(mod.note, isBeginner), style = MaterialTheme.typography.bodySmall, color = ac.accent)
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            shape = RoundedCornerShape(12.dp),
                            onClick = { onToggleRevoke(mod.id, !isRevoked) }
                        ) {
                            Text(if (isRevoked) "Restaurar" else "Revocar", color = ac.ink)
                        }
                        if (mod.experimental) {
                            Text(
                                "Solo lectura hasta confirmar efecto real",
                                style = MaterialTheme.typography.labelSmall,
                                color = ac.warn
                            )
                        }
                    }
                }
            }
        }

        item {
            AtlasCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    "Fuentes HTTPS comunitarias",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                sources.forEach { src ->
                    Text("• $src", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                }
                OutlinedTextField(
                    value = newSourceUrl,
                    onValueChange = onSourceChange,
                    label = { Text("https://repo.mi-servidor.dev/catalog.json") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Button(
                    onClick = onAddSource,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk)
                ) {
                    Text("Añadir fuente HTTPS", fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
