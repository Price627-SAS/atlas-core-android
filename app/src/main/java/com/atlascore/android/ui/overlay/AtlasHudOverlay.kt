package com.atlascore.android.ui.overlay

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.core.model.CrosshairConfig
import com.atlascore.android.core.model.CrosshairStyle
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

object PixelShiftCalculator {
    const val SHIFT_INTERVAL_MS = 45_000L
    val pattern: List<Pair<Int, Int>> = listOf(
        -2 to 0,
        0 to -2,
        2 to 0,
        0 to 2
    )

    fun offsetForStep(step: Int): Pair<Int, Int> {
        val idx = ((step % pattern.size) + pattern.size) % pattern.size
        return pattern[idx]
    }

    fun deltaBetween(previousOffset: Pair<Int, Int>, nextStep: Int): Pair<Int, Int> {
        val next = offsetForStep(nextStep)
        return (next.first - previousOffset.first) to (next.second - previousOffset.second)
    }
}

data class OverlayHudState(
    val tempCelsius: Float = 0f,
    val refreshRateHz: Float = 60f,
    val realFps: Float? = null,
    val freeRamMb: Long = 0L,
    val activeProfileLabel: String = "Equilibrado",
    val activeGameName: String? = null,
    val expanded: Boolean = false,
    val thermalWarning: String? = null,
    val firewallActive: Boolean = false,
    val oledPixelShiftEnabled: Boolean = true,
    val opacity: Float = 0.92f,
    val scale: Float = 1.0f,
    val isBeginner: Boolean = true,
    val crosshair: CrosshairConfig = CrosshairConfig()
)

@Composable
fun AtlasHudOverlay(
    state: OverlayHudState,
    onDrag: (dx: Int, dy: Int) -> Unit,
    onDragEnd: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onSelectQuickProfile: (String) -> Unit,
    onFreeRamNow: () -> Unit,
    onToggleFirewall: (Boolean) -> Unit,
    onToggleCrosshair: (Boolean) -> Unit,
    onTogglePixelShift: (Boolean) -> Unit = {},
    onOpacityChange: (Float) -> Unit = {},
    onScaleChange: (Float) -> Unit = {},
    onPixelShiftDelta: (dx: Int, dy: Int) -> Unit = { _, _ -> },
    onRollbackAll: () -> Unit,
    onCloseOverlay: () -> Unit
) {
    var pixelStep by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableStateOf(0 to 0) }
    LaunchedEffect(state.oledPixelShiftEnabled) {
        if (!state.oledPixelShiftEnabled) {
            if (lastOffset != (0 to 0)) {
                onPixelShiftDelta(-lastOffset.first, -lastOffset.second)
                lastOffset = 0 to 0
            }
            return@LaunchedEffect
        }
        while (true) {
            delay(PixelShiftCalculator.SHIFT_INTERVAL_MS)
            val nextOffset = PixelShiftCalculator.offsetForStep(pixelStep)
            val dx = nextOffset.first - lastOffset.first
            val dy = nextOffset.second - lastOffset.second
            lastOffset = nextOffset
            pixelStep = (pixelStep + 1) % PixelShiftCalculator.pattern.size
            onPixelShiftDelta(dx, dy)
        }
    }

    val accent = Color(0xFF00E5FF)
    val mintAccent = Color(0xFF34D399)
    val warnAccent = Color(0xFFF5A524)
    val critAccent = Color(0xFFFF5A5F)
    val bg = Color(0xF00D131D)
    val safeOpacity = HudBoundsCalculator.clampOpacity(state.opacity)
    val safeScale = HudBoundsCalculator.clampScale(state.scale)
    val borderColor = when {
        state.tempCelsius >= 42f -> critAccent
        state.tempCelsius >= 39f -> warnAccent
        else -> accent.copy(alpha = 0.6f)
    }
    val transformModifier = Modifier
        .alpha(safeOpacity)
        .graphicsLayer(scaleX = safeScale, scaleY = safeScale)

    if (!state.expanded) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = bg,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 6.dp,
            modifier = transformModifier
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() }
                    ) { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x.roundToInt(), dragAmount.y.roundToInt())
                    }
                }
                .clickable { onToggleExpand() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("HUD", color = accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                val tempStr = if (state.tempCelsius > 0f) String.format(Locale.US, "%.1f°C", state.tempCelsius) else "N/D"
                val fpsOrHzStr = state.realFps?.let { "${it.roundToInt()} FPS" } ?: if (state.isBeginner) "Fluidez" else "${state.refreshRateHz.roundToInt()}Hz"
                val ramStr = if (state.freeRamMb > 0L) "${state.freeRamMb}MB" else "N/D"
                Text(
                    text = "$tempStr · $fpsOrHzStr · $ramStr",
                    color = Color(0xFFEAF6FA),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = bg,
            border = BorderStroke(1.dp, borderColor),
            tonalElevation = 10.dp,
            modifier = transformModifier
                .width(292.dp)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = { onDragEnd() },
                        onDragCancel = { onDragEnd() }
                    ) { change, dragAmount ->
                        change.consume()
                        onDrag(dragAmount.x.roundToInt(), dragAmount.y.roundToInt())
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = state.activeGameName ?: "HUD Apex Engine",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val headerRateStr = state.realFps?.let {
                            "${it.roundToInt()} FPS (Panel ${state.refreshRateHz.roundToInt()} Hz)"
                        } ?: "${state.refreshRateHz.roundToInt()} Hz"
                        Text(
                            text = "${String.format(Locale.US, "%.1f", state.tempCelsius)} °C · $headerRateStr · ${state.freeRamMb} MB libre",
                            color = Color(0xFFA9B7C6),
                            fontSize = 11.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.IconButton(onClick = onToggleExpand, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ExpandLess, contentDescription = "Minimizar", tint = Color.White)
                        }
                        androidx.compose.material3.IconButton(onClick = onCloseOverlay, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cerrar HUD", tint = Color(0xFFA9B7C6))
                        }
                    }
                }

                if (!state.thermalWarning.isNullOrBlank()) {
                    Surface(
                        color = warnAccent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, warnAccent.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = state.thermalWarning,
                            color = Color(0xFFFFE5B4),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Text(
                    text = "Perfil instantáneo",
                    color = Color(0xFFA9B7C6),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QuickProfileChip(if (state.isBeginner) "Ahorro" else "Ahorro\n0.5x", state.activeProfileLabel.contains("Ahorro"), accent, Modifier.weight(1f)) {
                        onSelectQuickProfile("ahorro")
                    }
                    QuickProfileChip(if (state.isBeginner) "Normal" else "Equilib.\n1.0x", state.activeProfileLabel.contains("Equilibrado") || state.activeProfileLabel.contains("Normal"), accent, Modifier.weight(1f)) {
                        onSelectQuickProfile("equilibrado")
                    }
                    QuickProfileChip(if (state.isBeginner) "Fluidez" else "Apex\nRend.", state.activeProfileLabel.contains("Apex") || state.activeProfileLabel.contains("Rendimiento") || state.activeProfileLabel.contains("Fluidez"), accent, Modifier.weight(1f)) {
                        onSelectQuickProfile("rendimiento")
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Opacidad", color = Color(0xFFA9B7C6), fontSize = 11.sp)
                        Text("${(safeOpacity * 100).roundToInt()}%", color = Color.White, fontSize = 11.sp)
                    }
                    Slider(
                        value = safeOpacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.45f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Tamaño", color = Color(0xFFA9B7C6), fontSize = 11.sp)
                        Text("${(safeScale * 100).roundToInt()}%", color = Color.White, fontSize = 11.sp)
                    }
                    Slider(
                        value = safeScale,
                        onValueChange = onScaleChange,
                        valueRange = 0.85f..1.25f,
                        colors = SliderDefaults.colors(thumbColor = mintAccent, activeTrackColor = mintAccent)
                    )
                }

                OutlinedButton(
                    onClick = onFreeRamNow,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
                ) {
                    Icon(Icons.Rounded.Memory, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isBeginner) "Liberar memoria ahora" else "Liberar RAM ahora", color = Color.White, fontSize = 12.sp)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Shield, contentDescription = null, tint = mintAccent, modifier = Modifier.size(16.dp))
                        Text(if (state.isBeginner) "Red protegida" else "Bloquear red externa", color = Color.White, fontSize = 12.sp)
                    }
                    Switch(checked = state.firewallActive, onCheckedChange = onToggleFirewall)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                        Text(if (state.isBeginner) "Mira en pantalla" else "Mira Táctica (Crosshair)", color = Color.White, fontSize = 12.sp)
                    }
                    Switch(checked = state.crosshair.enabled, onCheckedChange = onToggleCrosshair)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (state.isBeginner) "Proteger pantalla" else "Protección OLED (±2 px)", color = Color(0xFFD8E1EA), fontSize = 11.sp)
                    Switch(checked = state.oledPixelShiftEnabled, onCheckedChange = onTogglePixelShift)
                }

                Button(
                    onClick = onRollbackAll,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF223041))
                ) {
                    Icon(Icons.Rounded.Restore, contentDescription = null, tint = Color(0xFFFFB4B4), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (state.isBeginner) "Restaurar todo" else "Restaurar todo (Rollback)", color = Color.White, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun QuickProfileChip(
    label: String,
    selected: Boolean,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color(0xFF1A2026),
        border = BorderStroke(1.dp, if (selected) accent else Color(0xFF2C3640))
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
            Text(
                text = label,
                color = if (selected) accent else Color(0xFFD8E1EA),
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
fun TacticalCrosshairOverlay(config: CrosshairConfig) {
    val parsedColor = parseSafeColor(config.colorHex)
    val boxSize = config.sizeDp.coerceIn(10, 64).dp
    Canvas(modifier = Modifier.size(boxSize)) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension / 2f
        val strokeWidth = (size.minDimension * 0.11f).coerceIn(2f, 6f)

        when (config.style) {
            CrosshairStyle.DOT -> {
                drawCircle(color = parsedColor, radius = (radius * 0.34f).coerceAtLeast(3f), center = Offset(cx, cy))
                drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = (radius * 0.42f).coerceAtLeast(4f), center = Offset(cx, cy), style = Stroke(width = 1.5f))
            }
            CrosshairStyle.CROSS -> {
                val gap = radius * 0.25f
                drawLine(color = parsedColor, start = Offset(cx - radius, cy), end = Offset(cx - gap, cy), strokeWidth = strokeWidth)
                drawLine(color = parsedColor, start = Offset(cx + gap, cy), end = Offset(cx + radius, cy), strokeWidth = strokeWidth)
                drawLine(color = parsedColor, start = Offset(cx, cy - radius), end = Offset(cx, cy - gap), strokeWidth = strokeWidth)
                drawLine(color = parsedColor, start = Offset(cx, cy + gap), end = Offset(cx, cy + radius), strokeWidth = strokeWidth)
                drawCircle(color = parsedColor, radius = 2.2f, center = Offset(cx, cy))
            }
            CrosshairStyle.CIRCLE -> {
                drawCircle(color = parsedColor, radius = radius * 0.85f, center = Offset(cx, cy), style = Stroke(width = strokeWidth))
                drawCircle(color = parsedColor, radius = (radius * 0.18f).coerceAtLeast(2.5f), center = Offset(cx, cy))
            }
        }
    }
}

private fun parseSafeColor(hex: String): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(Color(0xFF3DD6A4))
}
