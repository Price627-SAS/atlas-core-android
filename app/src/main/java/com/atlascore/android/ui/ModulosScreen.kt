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
import com.atlascore.android.ui.components.AtlasCard
import com.atlascore.android.ui.components.AtlasPillLabel
import com.atlascore.android.ui.components.StoreModulesCatalogCard
import com.atlascore.android.ui.theme.LocalAtlasColors

@Composable
fun ModulosCatalogScreen(vm: AtlasViewModel) {
    val state by vm.persistedState.collectAsState()
    val audio by vm.audioReport.collectAsState()
    var subTab by remember { mutableIntStateOf(0) } // 0=Catálogo, 1=Instalados, 2=Updates, 3=Revocados
    var newSourceUrl by remember { mutableStateOf("") }
    var publisherKeyInput by remember { mutableStateOf("") }

    // Deduplicate strictly by id so zero duplicate modules ever render.
    val uniqueModules = remember { AtlasDefaults.declarativeModules.distinctBy { it.id } }

    val modules = uniqueModules.filter { mod ->
        val isRevoked = mod.revoked || mod.id in state.revokedModuleIds
        (!state.safeModeEnabled || !mod.experimental) && when (subTab) {
            1 -> mod.installed && !isRevoked
            2 -> mod.updateAvailable && !isRevoked
            3 -> isRevoked
            else -> true
        }
    }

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
        onFetchCatalog = vm::fetchCommunityCatalog,
        publisherKeyInput = publisherKeyInput,
        onPublisherKeyChange = { publisherKeyInput = it },
        trustedPublisherKeyCount = state.trustedModulePublisherKeys.size,
        onTrustPublisherKey = {
            vm.trustModulePublisherKey(publisherKeyInput)
            publisherKeyInput = ""
        },
        onToggleEnabled = { id, enabled -> vm.toggleModuleEnabled(id, enabled) },
        onToggleRevoke = { id, revoke -> vm.toggleModuleRevoked(id, revoke) },
        audioSummary = "NS=${if (audio.noiseSuppressorAvailable) "Sí" else "No"} · AEC=${if (audio.echoCancelerAvailable) "Sí" else "No"} · AGC=${if (audio.autoGainControlAvailable) "Sí" else "No"}",
        audioOutputs = audio.activeOutputs.joinToString(", ").ifEmpty { "Sin salidas detectadas" },
        audioNote = audio.note,
        storeModules = (DefaultModuleCatalog.curatedModules + state.downloadedStoreModules)
            .distinctBy { it.id }
            .filter { !state.safeModeEnabled || !it.experimental },
        installedStoreIds = state.installedStoreModuleIds,
        revokedStoreIds = state.revokedModuleIds,
        onToggleStoreModule = { spec, enable -> vm.toggleStoreModule(spec, enable) },
        onRevokeStoreModule = { id, revoked ->
            if (revoked) vm.revokeStoreModule(id) else vm.toggleModuleRevoked(id, false)
        },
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
    onFetchCatalog: (String) -> Unit,
    publisherKeyInput: String,
    onPublisherKeyChange: (String) -> Unit,
    trustedPublisherKeyCount: Int,
    onTrustPublisherKey: () -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onToggleRevoke: (String, Boolean) -> Unit,
    audioSummary: String,
    audioOutputs: String,
    audioNote: String,
    storeModules: List<StoreModuleSpec>,
    installedStoreIds: Set<String>,
    revokedStoreIds: Set<String>,
    onToggleStoreModule: (StoreModuleSpec, Boolean) -> Unit,
    onRevokeStoreModule: (String, Boolean) -> Unit
) {
    val ac = LocalAtlasColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Módulos declarativos ($totalUniqueCount)",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Text(
                    "Activa, desactiva o revoca cada contrato SHA-256. Sin código arbitrario ni shell libre.",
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
                        "Sonda real de audio nativo",
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = ac.ink
                    )
                    AtlasPillLabel(text = "Hardware", color = ac.accent, bgColor = ac.accentSoft)
                }
                Text(audioSummary, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.ink)
                Text("Salidas: $audioOutputs", style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
                Text(audioNote, style = MaterialTheme.typography.labelSmall, color = ac.inkMuted)
            }
        }

        item {
            StoreModulesCatalogCard(
                modules = storeModules,
                installedIds = installedStoreIds,
                revokedIds = revokedStoreIds,
                onInstallToggle = onToggleStoreModule,
                onRevoke = onRevokeStoreModule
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
                                "${mod.id} · ${mod.category.label}",
                                fontFamily = FontFamily.Monospace,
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
                    if (mod.note.isNotEmpty()) {
                        Text(mod.note, style = MaterialTheme.typography.bodySmall, color = ac.accent)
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
                Text(
                    "Claves Ed25519 confiables: $trustedPublisherKeyCount · Los catálogos sin firma válida y módulos con SHA-256 incorrecto se rechazan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ac.inkMuted
                )
                sources.forEach { source ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(source, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted, modifier = Modifier.weight(1f))
                        OutlinedButton(
                            onClick = { onFetchCatalog(source) },
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Descargar / verificar", color = ac.accent) }
                    }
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
                OutlinedTextField(
                    value = publisherKeyInput,
                    onValueChange = onPublisherKeyChange,
                    label = { Text("Clave pública Ed25519 (Base64 X.509)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                OutlinedButton(
                    onClick = onTrustPublisherKey,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Confiar en esta clave", color = ac.warn)
                }
                Text(
                    "Confía solo en claves cuyo origen hayas verificado por un canal independiente. Descargar verifica la firma y cada SHA-256; no ejecuta acciones del módulo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = ac.warn
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
