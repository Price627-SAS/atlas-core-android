package com.atlascore.android.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.atlascore.android.ui.theme.LocalAtlasColors

/**
 * Universal FeatureCard contract for Atlas Core v2.6.0:
 * toggle switch, title, plain-Spanish description, real/normal/optimal readouts,
 * risk badge, "Explícamelo" plain-language dialog, Apply/Restore/Journal,
 * and confirm/double-confirm dialogs for Avanzado/Experto/Riesgo.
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
    onExplain: (() -> String)? = null,
    enabled: Boolean = true,
    extraContent: @Composable (() -> Unit)? = null
) {
    val ac = LocalAtlasColors.current
    var showConfirmDialog by remember { mutableStateOf(false) }
    var doubleConfirmChecked by remember { mutableStateOf(false) }
    var explainText by remember { mutableStateOf<String?>(null) }

    val (riskColor, riskBg) = when (risk) {
        RiskLevel.SEGURO -> ac.ok to ac.okSoft
        RiskLevel.NORMAL -> ac.accent to ac.accentSoft
        RiskLevel.AVANZADO -> ac.warn to ac.warnSoft
        RiskLevel.EXPERTO, RiskLevel.RIESGO -> ac.danger to ac.dangerSoft
    }

    AtlasCard(
        modifier = Modifier.fillMaxWidth(),
        highlighted = checked
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ac.ink
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AtlasPillLabel(text = risk.label, color = riskColor, bgColor = riskBg)
                    Text(
                        text = requirement,
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
            }
            androidx.compose.material3.IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (isFavorite) "Quitar de favoritos" else "Añadir a favoritos",
                    tint = if (isFavorite) ac.accent else ac.inkMuted
                )
            }
            Switch(
                checked = checked,
                enabled = enabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ac.accentInk,
                    checkedTrackColor = ac.accent,
                    uncheckedThumbColor = ac.inkMuted,
                    uncheckedTrackColor = ac.surface2,
                    uncheckedBorderColor = ac.borderStrong
                ),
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

        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = ac.inkMuted
        )

        HorizontalDivider(color = ac.border)

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Real actual: $currentValue",
                fontFamily = FontFamily.Monospace,
                style = MaterialTheme.typography.bodySmall,
                color = ac.ink
            )
            Text(
                text = "Normal: $normalParam · Óptimo: $optimalParam",
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )
            Text(
                text = "Estado: $verifiedLabel",
                style = MaterialTheme.typography.labelSmall,
                color = ac.accent
            )
        }

        extraContent?.invoke()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                enabled = enabled,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ac.accent,
                    contentColor = ac.accentInk,
                    disabledContainerColor = ac.surface2,
                    disabledContentColor = ac.inkMuted
                ),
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
                Text("Aplicar", maxLines = 1, fontWeight = FontWeight.SemiBold)
            }
            if (onRestore != null) {
                OutlinedButton(
                    enabled = enabled,
                    shape = RoundedCornerShape(12.dp),
                    onClick = onRestore,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Restaurar", maxLines = 1, color = ac.ink)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onExplain != null) {
                TextButton(onClick = { explainText = onExplain() }) {
                    Text("Explícamelo", maxLines = 1, color = ac.accent)
                }
            }
            if (onOpenJournal != null) {
                TextButton(onClick = onOpenJournal) {
                    Text("Ver diario", maxLines = 1, color = ac.inkMuted)
                }
            }
        }
    }

    explainText?.let { msg ->
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { explainText = null },
            title = { Text("Explicación en lenguaje claro") },
            text = { Text(msg, style = MaterialTheme.typography.bodySmall, color = ac.ink) },
            confirmButton = {
                TextButton(onClick = { explainText = null }) { Text("Entendido", color = ac.accent) }
            }
        )
    }

    if (showConfirmDialog) {
        val isRisk = risk == RiskLevel.RIESGO || risk == RiskLevel.EXPERTO
        AlertDialog(
            containerColor = ac.surface,
            titleContentColor = ac.ink,
            textContentColor = ac.inkMuted,
            onDismissRequest = { showConfirmDialog = false },
            title = { Text(if (isRisk) "Doble confirmación (${risk.label})" else "Confirmar cambio (${risk.label})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Función: $title", color = ac.ink)
                    Text("Antes: $currentValue", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Después (óptimo): $optimalParam", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall)
                    Text("Se registrará snapshot y resultado P-S-E-V-J en el Diario cifrado.", style = MaterialTheme.typography.bodySmall)
                    if (isRisk) {
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = doubleConfirmChecked, onCheckedChange = { doubleConfirmChecked = it })
                            Text("Entiendo el riesgo y confirmo continuar.", style = MaterialTheme.typography.bodySmall, color = ac.ink)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isRisk || doubleConfirmChecked,
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    onClick = {
                        showConfirmDialog = false
                        onApply()
                    }
                ) { Text("Confirmar y aplicar") }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancelar", color = ac.inkMuted) }
            }
        )
    }
}
