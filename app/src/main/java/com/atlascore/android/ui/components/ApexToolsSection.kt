package com.atlascore.android.ui.components

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.core.automation.GameDetectorAccessibilityService
import com.atlascore.android.core.model.ApexEngineConfig
import com.atlascore.android.core.model.AuditedAppInfo
import com.atlascore.android.core.model.CrosshairStyle
import com.atlascore.android.core.network.FirewallProtectionState
import com.atlascore.android.core.network.GameFirewallVpnService
import com.atlascore.android.ui.theme.LocalAtlasColors

fun isZeroTouchAccessibilityEnabled(context: Context): Boolean {
    return runCatching {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val expected = "${context.packageName}/${GameDetectorAccessibilityService::class.java.name}"
        enabled.contains(expected) || enabled.contains(GameDetectorAccessibilityService::class.java.simpleName)
    }.getOrDefault(false)
}

@Composable
fun ZeroTouchMasterCard(
    config: ApexEngineConfig,
    userServiceBound: Boolean,
    onToggleZeroTouch: (Boolean) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    isBeginner: Boolean = false
) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    val serviceActive = remember(config.zeroTouchEnabled) { isZeroTouchAccessibilityEnabled(context) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ac.surface,
        border = BorderStroke(1.dp, if (config.zeroTouchEnabled && serviceActive) ac.accent else ac.border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isBeginner) "Detección automática de juegos" else "Automatización Zero-Touch (Accesibilidad)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(
                        if (isBeginner) {
                            "Detecta cuándo abres y cierras un juego sin leer el contenido de tu pantalla."
                        } else {
                            "Detecta entrada y salida de juegos vía TYPE_WINDOW_STATE_CHANGED (canRetrieveWindowContent=false)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                }
                Switch(
                    checked = config.zeroTouchEnabled,
                    onCheckedChange = onToggleZeroTouch
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isBeginner) {
                        "Servicio: ${if (serviceActive) "Activo" else "Inactivo"} · Asistente: ${if (userServiceBound) "Conectado" else "Básico"}"
                    } else {
                        "Servicio: ${if (serviceActive) "Activo" else "Inactivo"} · Shizuku UserService: ${if (userServiceBound) "AIDL conectado" else "Modo shell"}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (serviceActive) ac.ok else ac.warn,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = onOpenAccessibilitySettings,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Accesibilidad", fontSize = 11.sp, color = ac.ink)
                }
            }
        }
    }
}

@Composable
fun ApexOverlayAndCrosshairCard(
    config: ApexEngineConfig,
    onToggleOverlayDefault: (Boolean) -> Unit,
    onLaunchTestOverlay: () -> Unit,
    onStopOverlay: () -> Unit,
    onOpenOverlayPermission: () -> Unit,
    onUpdateCrosshair: (Boolean, CrosshairStyle, String, Int) -> Unit,
    onToggleOledPixelShift: (Boolean) -> Unit = {},
    isBeginner: Boolean = false
) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    val canDrawOverlay = remember(config.overlayEnabled) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }
    val paletteColors = remember {
        listOf("#3DD6A4", "#FF4D4F", "#F5A524", "#38BDF8", "#FFFFFF")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ac.surface,
        border = BorderStroke(1.dp, ac.border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isBeginner) "Panel flotante de juego y mira" else "HUD Flotante Compose + Mira Táctica",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = ac.ink
                    )
                    Text(
                        if (isBeginner) {
                            "Muestra datos en pantalla mientras juegas, sin estorbar tus toques ni tapar botones."
                        } else {
                            "FPS reales SurfaceFlinger + píldora arrastrable + retícula central FLAG_NOT_TOUCHABLE."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = ac.inkMuted
                    )
                }
                Switch(
                    checked = config.overlayEnabled,
                    onCheckedChange = onToggleOverlayDefault
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (isBeginner) "Cuidado de pantalla (cambio suave)" else "Protección OLED (Pixel Shift ±2 px)",
                        fontWeight = FontWeight.Medium,
                        color = ac.ink
                    )
                    Text(
                        "Mueve ligeramente el indicador cada 45 s para evitar marcas en pantalla.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                Switch(
                    checked = config.oledPixelShiftEnabled,
                    onCheckedChange = onToggleOledPixelShift
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (canDrawOverlay) onLaunchTestOverlay() else onOpenOverlayPermission()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (canDrawOverlay) "Lanzar HUD" else "Permiso HUD", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onStopOverlay,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Detener HUD", fontSize = 12.sp, color = ac.ink)
                }
            }

            HorizontalDivider(color = ac.border)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Mira Táctica (Crosshair)", fontWeight = FontWeight.Medium, color = ac.ink)
                Switch(
                    checked = config.crosshair.enabled,
                    onCheckedChange = {
                        onUpdateCrosshair(it, config.crosshair.style, config.crosshair.colorHex, config.crosshair.sizeDp)
                    }
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CrosshairStyle.entries.forEach { st ->
                    FilterChip(
                        selected = config.crosshair.style == st,
                        onClick = {
                            onUpdateCrosshair(config.crosshair.enabled, st, config.crosshair.colorHex, config.crosshair.sizeDp)
                        },
                        label = { Text(st.label, fontSize = 12.sp) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Color:", style = MaterialTheme.typography.labelMedium, color = ac.inkMuted)
                paletteColors.forEach { hex ->
                    val c = runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(ac.accent)
                    val selected = config.crosshair.colorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .background(c, CircleShape)
                            .border(if (selected) 2.5.dp else 1.dp, if (selected) ac.ink else ac.border, CircleShape)
                            .clickable {
                                onUpdateCrosshair(config.crosshair.enabled, config.crosshair.style, hex, config.crosshair.sizeDp)
                            }
                    )
                }
            }

            Column {
                Text(
                    "Tamaño de mira: ${config.crosshair.sizeDp} dp",
                    style = MaterialTheme.typography.labelMedium,
                    color = ac.inkMuted
                )
                Slider(
                    value = config.crosshair.sizeDp.toFloat(),
                    onValueChange = { v ->
                        onUpdateCrosshair(config.crosshair.enabled, config.crosshair.style, config.crosshair.colorHex, v.toInt())
                    },
                    valueRange = 12f..48f
                )
            }
        }
    }
}

@Composable
fun ApexFirewallAndHibernationCard(
    config: ApexEngineConfig,
    auditedApps: List<AuditedAppInfo>,
    canWriteShizuku: Boolean,
    onToggleFirewallPackage: (String) -> Unit,
    onStartFirewallVpn: () -> Unit,
    onStopFirewallVpn: () -> Unit,
    onToggleHibernationPackage: (String) -> Unit,
    onFreeHibernationNow: () -> Unit,
    isBeginner: Boolean = false
) {
    val ac = LocalAtlasColors.current
    val context = LocalContext.current
    var showFirewallPicker by remember { mutableStateOf(false) }
    var showHibernationPicker by remember { mutableStateOf(false) }
    val vpnSnapshot by GameFirewallVpnService.snapshotFlow.collectAsState()
    val vpnRunning = vpnSnapshot.isRunning

    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        if (VpnService.prepare(context) == null) {
            onStartFirewallVpn()
        }
    }

    val safeUserCandidates = remember(auditedApps) {
        auditedApps.filter { !it.isSystem && !it.criticalExcluded && !it.isLikelyGame }.take(20)
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ac.surface,
        border = BorderStroke(1.dp, ac.border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (isBeginner) "Cortafuegos por app e hibernación" else "Firewall VPN Local Dual-Stack (IPv4 + IPv6)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
            Text(
                if (isBeginner) {
                    "Corta el internet solo a las apps secundarias que elijas y pausa otras para ahorrar recursos. Nunca modifica tus juegos."
                } else {
                    "Sumidero local 10.0.0.2/32 + fd00:0:0:1::2/128 (0.0.0.0/0 y ::/0) solo para las apps elegidas, con DNS local coherente y sin servidores externos."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )

            // Firewall section
            val statusColor = when (vpnSnapshot.state) {
                FirewallProtectionState.ACTIVE_DUAL_STACK -> ac.ok
                FirewallProtectionState.ACTIVE_IPV4_ONLY_LEAK_RISK -> ac.warn
                FirewallProtectionState.FAILED -> ac.danger
                FirewallProtectionState.STOPPED -> ac.inkMuted
            }
            val statusLabel = GameFirewallVpnService.honestStatusMessage(
                state = vpnSnapshot.state,
                blockedCount = vpnSnapshot.blockedPackages.size.takeIf { it > 0 } ?: config.firewallPackages.size,
                isBeginner = isBeginner
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        if (isBeginner) {
                            "Apps elegidas: ${config.firewallPackages.size} · ${if (vpnRunning) "Activo" else "Apagado"}"
                        } else {
                            "Lista VPN: ${config.firewallPackages.size} apps · ${vpnSnapshot.state.name}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = statusColor
                    )
                    Text(
                        statusLabel,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp,
                        color = statusColor
                    )
                }
                OutlinedButton(onClick = { showFirewallPicker = !showFirewallPicker }, shape = RoundedCornerShape(10.dp)) {
                    Text(if (showFirewallPicker) "Ocultar" else "Elegir apps", fontSize = 11.sp, color = ac.ink)
                }
            }
            if (showFirewallPicker) {
                safeUserCandidates.forEach { app ->
                    val checked = app.packageName in config.firewallPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleFirewallPackage(app.packageName) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggleFirewallPackage(app.packageName) })
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 12.sp, color = ac.ink)
                            Text(app.packageName, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ac.inkMuted)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    enabled = config.firewallPackages.isNotEmpty(),
                    onClick = {
                        val prepIntent = VpnService.prepare(context)
                        if (prepIntent != null) {
                            vpnPermissionLauncher.launch(prepIntent)
                        } else {
                            onStartFirewallVpn()
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ac.accent, contentColor = ac.accentInk),
                    modifier = Modifier.weight(1f)
                ) { Text("Activar Firewall", fontSize = 12.sp) }
                OutlinedButton(
                    onClick = onStopFirewallVpn,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) { Text("Detener Firewall", fontSize = 12.sp, color = ac.ink) }
            }

            HorizontalDivider(color = ac.border)

            // Hibernation section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Lista de Hibernación: ${config.hibernationPackages.size} apps",
                    style = MaterialTheme.typography.labelMedium,
                    color = ac.ink
                )
                OutlinedButton(onClick = { showHibernationPicker = !showHibernationPicker }, shape = RoundedCornerShape(10.dp)) {
                    Text(if (showHibernationPicker) "Ocultar" else "Elegir apps", fontSize = 11.sp, color = ac.ink)
                }
            }
            if (showHibernationPicker) {
                safeUserCandidates.forEach { app ->
                    val checked = app.packageName in config.hibernationPackages
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggleHibernationPackage(app.packageName) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { onToggleHibernationPackage(app.packageName) })
                        Column(Modifier.weight(1f)) {
                            Text(app.label, fontSize = 12.sp, color = ac.ink)
                            Text(app.packageName, fontSize = 10.sp, fontFamily = FontFamily.Monospace, color = ac.inkMuted)
                        }
                    }
                }
            }
            OutlinedButton(
                enabled = canWriteShizuku && config.hibernationPackages.isNotEmpty(),
                onClick = onFreeHibernationNow,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isBeginner) "Pausar apps seleccionadas ahora" else "Hibernar seleccionadas ahora (Standby + AppOps + force-stop)",
                    fontSize = 11.sp,
                    color = ac.accent
                )
            }
        }
    }
}

@Composable
fun ApexUltraSessionControlsCard(
    config: ApexEngineConfig,
    hasDndPolicyAccess: Boolean,
    onToggleWifiLowLatency: (Boolean) -> Unit,
    onToggleDndPolicyInGame: (Boolean) -> Unit,
    onTogglePreferGameOverlay: (Boolean) -> Unit,
    onOpenDndPolicySettings: () -> Unit,
    isBeginner: Boolean = false
) {
    val ac = LocalAtlasColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = ac.surface,
        border = BorderStroke(1.dp, ac.border)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                if (isBeginner) "Controles de partida (Wi-Fi y No molestar)" else "Apex Ultra: Red Baja Latencia, DND y Game Overlay",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = ac.ink
            )
            Text(
                if (isBeginner) {
                    "Mejora la estabilidad del Wi-Fi y evita distracciones mientras juegas. Todo vuelve a su estado previo al salir."
                } else {
                    "Capacidades nativas v4.2.7 sin root con rollback automático al terminar la partida."
                },
                style = MaterialTheme.typography.bodySmall,
                color = ac.inkMuted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (isBeginner) "Wi-Fi estable para jugar" else "Wi-Fi Baja Latencia (WifiLock)", fontWeight = FontWeight.Medium, color = ac.ink)
                    Text(
                        if (isBeginner) "Prioriza la respuesta del Wi-Fi mientras estás en partida." else "Adquiere WIFI_MODE_FULL_LOW_LATENCY en Wi-Fi activo.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                Switch(checked = config.wifiLowLatencyEnabled, onCheckedChange = onToggleWifiLowLatency)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (isBeginner) "Silenciar avisos en partida" else "Bloquear llamadas y banners en partida (DND)", fontWeight = FontWeight.Medium, color = ac.ink)
                    Text(
                        if (hasDndPolicyAccess) "Acceso a No Molestar concedido (restauración exacta)."
                        else if (isBeginner) "Necesita permiso de No Molestar."
                        else "Concede acceso No Molestar o usa respaldo Shizuku.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hasDndPolicyAccess) ac.ok else ac.warn
                    )
                }
                Switch(checked = config.dndPolicyInGameEnabled, onCheckedChange = onToggleDndPolicyInGame)
            }

            if (!hasDndPolicyAccess) {
                OutlinedButton(
                    onClick = onOpenDndPolicySettings,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Conceder acceso No Molestar", fontSize = 12.sp, color = ac.accent)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(if (isBeginner) "Usar modo de juego del sistema" else "Preferir Game Overlay 3D nativo", fontWeight = FontWeight.Medium, color = ac.ink)
                    Text(
                        if (isBeginner) "Mantiene los botones y textos del juego proporcionados." else "Usa device_config game_overlay antes de recurrir a wm size.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ac.inkMuted
                    )
                }
                Switch(checked = config.preferNativeGameOverlay, onCheckedChange = onTogglePreferGameOverlay)
            }
        }
    }
}

