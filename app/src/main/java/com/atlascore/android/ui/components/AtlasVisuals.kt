package com.atlascore.android.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.ui.theme.LocalAtlasColors
import kotlin.math.cos
import kotlin.math.sin

val AtlasSculptedHeroShape = RoundedCornerShape(
    topStart = 28.dp,
    topEnd = 14.dp,
    bottomStart = 14.dp,
    bottomEnd = 28.dp
)

val AtlasSculptedCardShape = RoundedCornerShape(
    topStart = 22.dp,
    topEnd = 12.dp,
    bottomStart = 12.dp,
    bottomEnd = 22.dp
)

val AtlasSculptedButtonShape = RoundedCornerShape(
    topStart = 18.dp,
    topEnd = 8.dp,
    bottomStart = 8.dp,
    bottomEnd = 18.dp
)

/**
 * Redesigned Atlas Core v4.4.1 Orbital Core emblem.
 * Central orb ring + energetic singularity + counter-orbit arcs + tilted (-28deg) orbit & satellite node.
 */
@Composable
fun AtlasMark(
    sizeDp: Dp = 28.dp,
    bgColor: Color? = null,
    fgColor: Color? = null,
    ringColor: Color? = null
) {
    val ac = LocalAtlasColors.current
    val resolvedBg = bgColor ?: ac.accent
    val resolvedFg = fgColor ?: ac.accentInk
    val resolvedAccent = ringColor ?: ac.ok
    Canvas(modifier = Modifier.size(sizeDp)) {
        val s = size.minDimension
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(resolvedBg, resolvedBg.copy(alpha = 0.85f)),
                start = Offset.Zero,
                end = Offset(s, s)
            ),
            size = Size(s, s),
            cornerRadius = CornerRadius(s * 0.28f, s * 0.28f)
        )
        drawCircle(
            color = resolvedAccent.copy(alpha = 0.16f),
            radius = s * 0.42f,
            center = Offset(s * 0.50f, s * 0.50f)
        )
        // Counter-orbit arcs
        val arcStroke = Stroke(width = (s * 0.042f).coerceAtLeast(1f), cap = StrokeCap.Round)
        drawArc(
            color = resolvedAccent.copy(alpha = 0.58f),
            startAngle = 195f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(s * 0.18f, s * 0.18f),
            size = Size(s * 0.64f, s * 0.64f),
            style = arcStroke
        )
        drawArc(
            color = resolvedAccent.copy(alpha = 0.58f),
            startAngle = 15f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = Offset(s * 0.18f, s * 0.18f),
            size = Size(s * 0.64f, s * 0.64f),
            style = arcStroke
        )
        // Central orb ring + core dot
        drawCircle(
            color = resolvedFg,
            radius = s * 0.155f,
            center = Offset(s * 0.50f, s * 0.50f),
            style = Stroke(width = (s * 0.062f).coerceAtLeast(1.2f))
        )
        drawCircle(
            color = resolvedAccent,
            radius = s * 0.072f,
            center = Offset(s * 0.50f, s * 0.50f)
        )
        // Tilted orbital loop (-28deg) + satellite node
        rotate(degrees = -28f, pivot = Offset(s * 0.50f, s * 0.50f)) {
            drawArc(
                color = resolvedFg,
                startAngle = 18f,
                sweepAngle = 305f,
                useCenter = false,
                topLeft = Offset(s * 0.13f, s * 0.35f),
                size = Size(s * 0.74f, s * 0.30f),
                style = Stroke(width = (s * 0.056f).coerceAtLeast(1.1f), cap = StrokeCap.Round)
            )
            drawCircle(
                color = resolvedAccent,
                radius = s * 0.065f,
                center = Offset(s * 0.84f, s * 0.43f)
            )
            drawCircle(
                color = resolvedFg,
                radius = s * 0.028f,
                center = Offset(s * 0.84f, s * 0.43f)
            )
        }
    }
}

/**
 * Animated Orbital Core gauge for the Inicio Hero card.
 * Pauses cleanly when lifecycle is not visible or system animations are off.
 */
@Composable
fun AtlasOrbitalHeroGauge(
    score: Int,
    tempCelsius: Float,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 114.dp
) {
    val ac = LocalAtlasColors.current
    val motionEnabled = rememberAtlasMotionEnabled()
    val orbitDeg = if (motionEnabled) {
        val t = rememberInfiniteTransition(label = "hero_orbit")
        val angle by t.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbit_deg"
        )
        angle
    } else 24f

    val strokeColor = when {
        score >= 85 -> ac.ok
        score >= 65 -> ac.warn
        else -> ac.danger
    }
    val clamped = score.coerceIn(0, 100)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(sizeDp)
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val w = size.minDimension
            val center = Offset(w / 2f, w / 2f)
            val strokePx = 7.dp.toPx()
            val inset = strokePx + 6.dp.toPx()
            val arcSize = Size(w - inset * 2f, w - inset * 2f)

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(ac.accent.copy(alpha = 0.20f), Color.Transparent),
                    center = center,
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = center
            )
            drawArc(
                color = ac.surface2,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = strokeColor,
                startAngle = -90f,
                sweepAngle = 360f * (clamped / 100f),
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            rotate(degrees = orbitDeg - 28f, pivot = center) {
                drawArc(
                    color = ac.accent.copy(alpha = 0.55f),
                    startAngle = 25f,
                    sweepAngle = 285f,
                    useCenter = false,
                    topLeft = Offset(w * 0.05f, w * 0.30f),
                    size = Size(w * 0.90f, w * 0.40f),
                    style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            val rad = Math.toRadians(orbitDeg.toDouble())
            val satX = center.x + (w * 0.43f) * cos(rad).toFloat()
            val satY = center.y + (w * 0.43f) * sin(rad).toFloat()
            drawCircle(color = ac.accent, radius = 3.5.dp.toPx(), center = Offset(satX, satY))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = ac.ink
            )
            Text(
                text = if (tempCelsius > 0f) "${String.format(java.util.Locale.US, "%.0f", tempCelsius)}°C" else "de 100",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = ac.accent
            )
        }
    }
}

@Composable
fun AtlasSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val ac = LocalAtlasColors.current
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        thumbContent = {
            if (checked) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    val p = Path().apply {
                        moveTo(size.width * 0.16f, size.height * 0.52f)
                        lineTo(size.width * 0.40f, size.height * 0.76f)
                        lineTo(size.width * 0.84f, size.height * 0.24f)
                    }
                    drawPath(
                        path = p,
                        color = ac.accent,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
            }
        },
        colors = androidx.compose.material3.SwitchDefaults.colors(
            checkedThumbColor = ac.accentInk,
            checkedTrackColor = ac.accent,
            checkedBorderColor = ac.accent,
            uncheckedThumbColor = ac.inkMuted,
            uncheckedTrackColor = ac.surface2,
            uncheckedBorderColor = ac.borderStrong
        )
    )
}

@Composable
fun HealthScoreRing(
    score: Int,
    sizeDp: Dp = 112.dp
) {
    AtlasOrbitalHeroGauge(score = score, tempCelsius = 0f, sizeDp = sizeDp)
}

@Composable
fun AtlasCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    sculpted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ac = LocalAtlasColors.current
    val containerColor = if (highlighted) ac.accentSoft else ac.surface
    val border = BorderStroke(if (highlighted) 1.5.dp else 1.dp, if (highlighted) ac.accent else ac.border)
    val shape = if (sculpted) AtlasSculptedCardShape else MaterialTheme.shapes.medium

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            border = border
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
        }
    }
}

@Composable
fun AtlasMetricTile(
    label: String,
    value: String,
    subtext: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtextColor: Color? = null,
    expressiveKind: AtlasIconKind? = null,
    action: (@Composable () -> Unit)? = null
) {
    val ac = LocalAtlasColors.current
    AtlasCard(modifier = modifier, sculpted = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = ac.inkMuted)
            if (expressiveKind != null) {
                AtlasExpressiveIcon(kind = expressiveKind, sizeDp = 18.dp, tint = ac.accent)
            } else {
                Icon(icon, contentDescription = null, tint = ac.accent, modifier = Modifier.size(16.dp))
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = ac.ink,
            maxLines = 1
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = subtextColor ?: ac.inkMuted,
                modifier = Modifier.weight(1f)
            )
            action?.invoke()
        }
    }
}

@Composable
fun AtlasPillLabel(
    text: String,
    color: Color? = null,
    bgColor: Color? = null
) {
    val ac = LocalAtlasColors.current
    Box(
        modifier = Modifier
            .background(
                bgColor ?: ac.surface2,
                RoundedCornerShape(topStart = 10.dp, topEnd = 4.dp, bottomStart = 4.dp, bottomEnd = 10.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = color ?: ac.inkMuted
        )
    }
}
