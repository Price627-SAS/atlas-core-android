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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.atlascore.android.core.model.AtlasDefaults

@Composable
fun ModulosCatalogScreen(vm: AtlasViewModel) {
    val state by vm.persistedState.collectAsState()
    val audio by vm.audioReport.collectAsState()
    var subTab by remember { mutableIntStateOf(0) } // 0=Catálogo, 1=Instalados, 2=Updates, 3=Revocados
    var newSourceUrl by remember { mutableStateOf("") }

    val modules = AtlasDefaults.declarativeModules.filter { mod ->
        val isRevoked = mod.revoked || mod.id in state.revokedModuleIds
        when (subTab) {
            1 -> mod.installed && !isRevoked
            2 -> mod.updateAvailable && !isRevoked
            3 -> isRevoked
            else -> true
        }
    }

    LazyColumnModulos(
        subTab = subTab,
        onSelectSubTab = { subTab = it },
        modules = modules,
        revokedIds = state.revokedModuleIds,
        sources = state.communitySources,
        newSourceUrl = newSourceUrl,
        onSourceChange = { newSourceUrl = it },
        onAddSource = {
            vm.addCommunitySource(newSourceUrl)
            newSourceUrl = ""
        },
        onToggleRevoke = { id, revoke -> vm.toggleModuleRevoked(id, revoke) },
        audioSummary = "NS=${if (audio.noiseSuppressorAvailable) "Sí" else "No"} · AEC=${if (audio.echoCancelerAvailable) "Sí" else "No"} · AGC=${if (audio.autoGainControlAvailable) "Sí" else "No"}",
        audioOutputs = audio.activeOutputs.joinToString(", ").ifEmpty { "Sin salidas detectadas" },
        audioNote = audio.note
    )
}

@Composable
private fun LazyColumnModulos(
    subTab: Int,
    onSelectSubTab: (Int) -> Unit,
    modules: List<com.atlascore.android.core.model.AtlasModuleSpec>,
    revokedIds: Set<String>,
    sources: List<String>,
    newSourceUrl: String,
    onSourceChange: (String) -> Unit,
    onAddSource: () -> Unit,
    onToggleRevoke: (String, Boolean) -> Unit,
    audioSummary: String,
    audioOutputs: String,
    audioNote: String
) {
    androidx.compose.foundation.lazy.LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Spacer(Modifier.height(4.dp))
            Text("Módulos declarativos (contrato SHA-256)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text("Sin código arbitrario ni shell libre. Los 10 módulos oficiales del contrato v2.2.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Catálogo", "Instalados", "Actualizaciones", "Revocados").forEachIndexed { i, label ->
                    FilterChip(selected = subTab == i, onClick = { onSelectSubTab(i) }, label = { Text(label) })
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Sonda real de audio nativo", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Text(audioSummary, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Salidas: $audioOutputs", style = MaterialTheme.typography.bodySmall)
                    Text(audioNote, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (modules.isEmpty()) {
            item {
                Text("Sin módulos en esta vista.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(modules.size, key = { modules[it].id }) { idx ->
                val mod = modules[idx]
                val isRevoked = mod.revoked || mod.id in revokedIds
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${mod.title} · v${mod.version}", fontWeight = FontWeight.SemiBold)
                        Text("${mod.id} · ${mod.category.label}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                        Text("Precondiciones: ${mod.preconditions}", style = MaterialTheme.typography.bodySmall)
                        Text("Snapshot: ${mod.snapshotKeys.joinToString(", ")}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Rollback: ${mod.rollbackStrategy}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Firmante: ${mod.signer} · ${mod.publicKeyHint} · ${mod.sha256Hint}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                        if (mod.note.isNotEmpty()) {
                            Text(mod.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isRevoked) {
                                OutlinedButton(onClick = { onToggleRevoke(mod.id, false) }) { Text("Restaurar") }
                            } else {
                                OutlinedButton(onClick = { onToggleRevoke(mod.id, true) }) { Text("Revocar") }
                            }
                            if (mod.experimental) {
                                Text("Experimental / solo lectura", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider()
            Text("Fuentes HTTPS comunitarias", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            sources.forEach { src ->
                Text("• $src", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
            }
            OutlinedTextField(
                value = newSourceUrl,
                onValueChange = onSourceChange,
                label = { Text("https://repo.ejemplo/catalog.json") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            Button(onClick = onAddSource) { Text("Añadir fuente HTTPS") }
            Spacer(Modifier.height(16.dp))
        }
    }
}
