package com.atlascore.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.atlascore.android.core.model.RiskLevel

/**
 * Universal FeatureCard contract for Atlas Core:
 * toggle switch, title, clear description, real current value, normal parameter,
 * optimal recommended parameter, level, requirements, Apply, Restore, verified status,
 * Journal link, and confirm/double-confirm dialogs for Avanzado/Riesgo.
 */
@Composable
fun FeatureCard(
    id: String,
    title: String,
    description: String,
    currentValue: String,
    normalParam: String,
    optimalParam: String,
    risk: RiskLevel,
    requirement: String,
    verifiedLabel: String,
    checked: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onApply: () -> Unit,
    onRestore: (() -> Unit)? = null,
    onOpenJournal: (() -> Unit)? = null,
    enabled: Boolean = true,
    extraContent: @Composable (() -> Unit)? = null
) {
    var showConfirmDialog by remember { mutableStateOf(false) }
    var doubleConfirmChecked by remember { mutableStateOf(false) }

    val riskColor = when (risk) {
        RiskLevel.SEGURO -> MaterialTheme.colorScheme.primary
        RiskLevel.NORMAL -> MaterialTheme.colorScheme.secondary
        RiskLevel.AVANZADO -> MaterialTheme.colorScheme.tertiary
        RiskLevel.EXPERTO, RiskLevel.RIESGO -> MaterialTheme.colorScheme.error
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${risk.label} · $requirement",
                        style = MaterialTheme.typography.labelSmall,
                        color = riskColor,
                        fontWeight = FontWeight.Medium
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                        tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = checked,
                    enabled = enabled,
                    onCheckedChange = { next ->
                        if (risk == RiskLevel.RIESGO || risk == RiskLevel.AVANZADO || risk == RiskLevel.EXPERTO) {
                            doubleConfirmChecked = false
                            showConfirmDialog = true
                        } else {
                            onToggle(next)
                        }
                    }
                )
            }

            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Real actual: $currentValue", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Normal: $normalParam · Óptimo: $optimalParam",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Estado: $verifiedLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            extraContent?.invoke()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    enabled = enabled,
                    onClick = {
                        if (risk == RiskLevel.RIESGO || risk == RiskLevel.AVANZADO || risk == RiskLevel.EXPERTO) {
                            doubleConfirmChecked = false
                            showConfirmDialog = true
                        } else {
                            onApply()
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Aplicar", maxLines = 1)
                }
                if (onRestore != null) {
                    OutlinedButton(
                        enabled = enabled,
                        onClick = onRestore,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Restaurar", maxLines = 1)
                    }
                }
                if (onOpenJournal != null) {
                    TextButton(onClick = onOpenJournal) {
                        Text("Diario", maxLines = 1)
                    }
                }
            }
        }
    }

    if (showConfirmDialog) {
        val isRisk = risk == RiskLevel.RIESGO || risk == RiskLevel.EXPERTO
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(if (isRisk) "Doble confirmación (${risk.label})" else "Confirmar cambio (${risk.label})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Función: $title")
                    Text("Antes: $currentValue", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Después (óptimo): $optimalParam", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Se registrará snapshot y resultado P-S-E-V-J en el Diario cifrado.", style = MaterialTheme.typography.bodySmall)
                    if (isRisk) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = doubleConfirmChecked, onCheckedChange = { doubleConfirmChecked = it })
                            Text("Entiendo el riesgo y confirmo continuar.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isRisk || doubleConfirmChecked,
                    onClick = {
                        showConfirmDialog = false
                        onApply()
                    }
                ) { Text("Confirmar y aplicar") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancelar") }
            }
        )
    }
}
