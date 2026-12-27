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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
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

/**
 * Theme-synced color tokens passed from the active Atlas Core palette into the floating overlay.
 */
data class AtlasHudThemeColors(
    val surface: Color = Color(0xFF14181F),
    val surfaceAlt: Color = Color(0xFF1E252E),
    val ink: Color = Color(0xFFEEF3F7),
    val inkMuted: Color = Color(0xFF9FB0C0),
    val accent: Color = Color(0xFF2DD4BF),
    val accentSoft: Color = Color(0x282DD4BF),
    val accentInk: Color = Color(0xFF042420),
    val border: Color = Color(0x33FFFFFF),
    val ok: Color = Color(0xFF34D399),
    val warn: Color = Color(0xFFFBBF24),
    val danger: Color = Color(0xFFF87171)
)

data class OverlayHudState(
    val tempCelsius: Float = 0f,
    val refreshRateHz: Float = 60f,
    val realFps: Float? = null,
    val freeRamMb: Long = 0L,
    val activeProfileLabel: String = "Equilibrado",
    val activeGameName: String? = null,
    val expanded: Boolean = false,
    val displayMode: HudDisplayMode = HudDisplayMode.COMPACT,
    val snapEdges: Boolean = true,
    val thermalWarning: String? = null,
    val firewallActive: Boolean = false,
    val oledPixelShiftEnabled: Boolean = true,
    val opacity: Float = 0.92f,
    val scale: Float = 0.85f,
    val isBeginner: Boolean = true,
    val crosshair: CrosshairConfig = CrosshairConfig(),
    val themeColors: AtlasHudThemeColors = AtlasHudThemeColors()
)

@Composable
fun AtlasHudOverlay(
    state: OverlayHudState,
    onDrag: (dx: Int, dy: Int) -> Unit,
    onDragEnd: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onChangeDisplayMode: (HudDisplayMode) -> Unit = { mode ->
        if (mode == HudDisplayMode.EXPANDED && !state.expanded) onToggleExpand()
        else if (mode != HudDisplayMode.EXPANDED && state.expanded) onToggleExpand()
    },
    onToggleSnapEdges: (Boolean) -> Unit = {},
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

    val colors = state.themeColors
    val safeOpacity = HudBoundsCalculator.clampOpacity(state.opacity)
    val safeScale = HudBoundsCalculator.clampScale(state.scale)
    val effectiveMode = if (state.expanded) HudDisplayMode.EXPANDED else state.displayMode
    val thermalDotColor = when {
        state.tempCelsius >= 42f -> colors.danger
        state.tempCelsius >= 39f -> colors.warn
        else -> colors.ok
    }
    val borderColor = when {
        state.tempCelsius >= 42f -> colors.danger
        state.tempCelsius >= 39f -> colors.warn
        else -> colors.accent.copy(alpha = 0.62f)
    }

    val transformModifier = Modifier
        .alpha(safeOpacity)
        .graphicsLayer(
            scaleX = safeScale,
            scaleY = safeScale,
            transformOrigin = TransformOrigin(0f, 0f)
        )

    val tempStr = if (state.tempCelsius > 0f) String.format(Locale.US, "%.0f°", state.tempCelsius) else "—"
    val rateStr = state.realFps?.let { "${it.roundToInt()}" } ?: "${state.refreshRateHz.roundToInt()}Hz"

    when (effectiveMode) {
        HudDisplayMode.MINIMAL -> {
            // Ultra-compact pill: single glance, tiny footprint, free drag + edge magnet
            Surface(
                shape = CircleShape,
                color = colors.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.2.dp, borderColor),
                tonalElevation = 4.dp,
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
                    .clickable { onChangeDisplayMode(HudDisplayMode.COMPACT) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(thermalDotColor)
                    )
                    Text(
                        text = "$tempStr $rateStr",
                        color = colors.ink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        HudDisplayMode.COMPACT -> {
            val ramStr = if (state.freeRamMb > 0L) "${state.freeRamMb}M" else "—"
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = colors.surface.copy(alpha = 0.95f),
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
                    .clickable { onChangeDisplayMode(HudDisplayMode.EXPANDED) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = "Mover",
                        tint = colors.inkMuted,
                        modifier = Modifier.size(13.dp)
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(thermalDotColor)
                    )
                    Text(
                        text = tempStr,
                        color = thermalDotColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = state.realFps?.let { "${it.roundToInt()} FPS" } ?: rateStr,
                        color = colors.ink,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = ramStr,
                        color = colors.inkMuted,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                }
            }
        }

        HudDisplayMode.EXPANDED -> {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surface.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, borderColor),
                tonalElevation = 10.dp,
                modifier = transformModifier
                    .width(268.dp)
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
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.activeGameName ?: "HUD Atlas Core",
                                color = colors.ink,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                            val headerRate = state.realFps?.let {
                                "${it.roundToInt()} FPS · ${state.refreshRateHz.roundToInt()} Hz"
                            } ?: "${state.refreshRateHz.roundToInt()} Hz"
                            Text(
                                text = "${if (state.tempCelsius > 0f) String.format(Locale.US, "%.1f °C", state.tempCelsius) else "N/D"} · $headerRate · ${state.freeRamMb} MB",
                                color = colors.inkMuted,
                                fontSize = 10.sp,
                                maxLines = 1
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { onChangeDisplayMode(HudDisplayMode.COMPACT) },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(Icons.Rounded.ExpandLess, contentDescription = "Minimizar", tint = colors.ink, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onCloseOverlay, modifier = Modifier.size(28.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cerrar HUD", tint = colors.inkMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    // 3-state mode switcher: Píldora mínima / Compacto / Expandido
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HudModeChip("Mínima", false, colors, Modifier.weight(1f)) {
                            onChangeDisplayMode(HudDisplayMode.MINIMAL)
                        }
                        HudModeChip("Compacto", false, colors, Modifier.weight(1f)) {
                            onChangeDisplayMode(HudDisplayMode.COMPACT)
                        }
                        HudModeChip("Expandido", true, colors, Modifier.weight(1f)) {
                            onChangeDisplayMode(HudDisplayMode.EXPANDED)
                        }
                    }

                    if (!state.thermalWarning.isNullOrBlank()) {
                        Surface(
                            color = colors.warn.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, colors.warn.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = state.thermalWarning,
                                color = colors.ink,
                                fontSize = 10.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        QuickProfileChip(if (state.isBeginner) "Ahorro" else "Ahorro", state.activeProfileLabel.contains("Ahorro"), colors, Modifier.weight(1f)) {
                            onSelectQuickProfile("ahorro")
                        }
                        QuickProfileChip(if (state.isBeginner) "Normal" else "Equilib.", state.activeProfileLabel.contains("Equilibrado") || state.activeProfileLabel.contains("Normal"), colors, Modifier.weight(1f)) {
                            onSelectQuickProfile("equilibrado")
                        }
                        QuickProfileChip(if (state.isBeginner) "Fluidez" else "Juego", state.activeProfileLabel.contains("Rendimiento") || state.activeProfileLabel.contains("Fluidez") || state.activeProfileLabel.contains("Jugar"), colors, Modifier.weight(1f)) {
                            onSelectQuickProfile("rendimiento")
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opacidad", color = colors.inkMuted, fontSize = 10.sp)
                            Text("${(safeOpacity * 100).roundToInt()}%", color = colors.ink, fontSize = 10.sp)
                        }
                        Slider(
                            value = safeOpacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0.45f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = colors.accent, activeTrackColor = colors.accent)
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Tamaño real", color = colors.inkMuted, fontSize = 10.sp)
                            Text("${(safeScale * 100).roundToInt()}%", color = colors.ink, fontSize = 10.sp)
                        }
                        Slider(
                            value = safeScale,
                            onValueChange = onScaleChange,
                            valueRange = HudBoundsCalculator.MIN_SCALE..HudBoundsCalculator.MAX_SCALE,
                            colors = SliderDefaults.colors(thumbColor = colors.ok, activeTrackColor = colors.ok)
                        )
                    }

                    OutlinedButton(
                        onClick = onFreeRamNow,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.5f))
                    ) {
                        Icon(Icons.Rounded.Memory, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isBeginner) "Liberar memoria ahora" else "Liberar RAM ahora", color = colors.ink, fontSize = 11.sp)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (state.isBeginner) "Imán en bordes" else "Efecto imán en bordes", color = colors.ink, fontSize = 11.sp)
                        Switch(checked = state.snapEdges, onCheckedChange = onToggleSnapEdges)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = colors.ok, modifier = Modifier.size(15.dp))
                            Text(if (state.isBeginner) "Red protegida" else "Bloquear red externa", color = colors.ink, fontSize = 11.sp)
                        }
                        Switch(checked = state.firewallActive, onCheckedChange = onToggleFirewall)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.TrackChanges, contentDescription = null, tint = colors.accent, modifier = Modifier.size(15.dp))
                            Text(if (state.isBeginner) "Mira en pantalla" else "Mira (Crosshair)", color = colors.ink, fontSize = 11.sp)
                        }
                        Switch(checked = state.crosshair.enabled, onCheckedChange = onToggleCrosshair)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (state.isBeginner) "Proteger pantalla" else "Protección OLED (±2 px)", color = colors.inkMuted, fontSize = 10.sp)
                        Switch(checked = state.oledPixelShiftEnabled, onCheckedChange = onTogglePixelShift)
                    }

                    Button(
                        onClick = onRollbackAll,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.surfaceAlt, contentColor = colors.ink)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = colors.danger, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.isBeginner) "Restaurar todo" else "Restaurar todo (Rollback)", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HudModeChip(
    label: String,
    selected: Boolean,
    colors: AtlasHudThemeColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(30.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(999.dp),
        color = if (selected) colors.accentSoft else colors.surfaceAlt,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
            Text(
                text = label,
                color = if (selected) colors.accent else colors.inkMuted,
                fontSize = 9.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun QuickProfileChip(
    label: String,
    selected: Boolean,
    colors: AtlasHudThemeColors,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(34.dp)
            .clickable { onClick() },
        shape = RoundedCornerShape(10.dp),
        color = if (selected) colors.accentSoft else colors.surfaceAlt,
        border = BorderStroke(1.dp, if (selected) colors.accent else colors.border)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(4.dp)) {
            Text(
                text = label,
                color = if (selected) colors.accent else colors.ink,
                fontSize = 10.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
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
