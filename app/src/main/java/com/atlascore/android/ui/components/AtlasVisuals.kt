package com.atlascore.android.ui.components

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.atlascore.android.ui.theme.LocalAtlasColors

/**
 * Exact 1:1 Compose port of the web AtlasMark SVG emblem.
 */
@Composable
fun AtlasMark(sizeDp: Dp = 28.dp) {
    val ac = LocalAtlasColors.current
    Canvas(modifier = Modifier.size(sizeDp)) {
        val s = size.minDimension
        drawRoundRect(
            color = ac.accent,
            size = Size(s, s),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(s * 0.28f, s * 0.28f)
        )
        val path = Path().apply {
            moveTo(s * 0.50f, s * 0.23f)
            lineTo(s * 0.75f, s * 0.73f)
            lineTo(s * 0.62f, s * 0.73f)
            lineTo(s * 0.50f, s * 0.47f)
            lineTo(s * 0.38f, s * 0.73f)
            lineTo(s * 0.25f, s * 0.73f)
            close()
        }
        drawPath(path = path, color = ac.accentInk)
        drawCircle(
            color = ac.accentInk,
            radius = s * 0.057f,
            center = Offset(s * 0.50f, s * 0.70f)
        )
    }
}

/**
 * Web-mirrored circular Health Score ring (0..100) using semantic ok/warn/danger strokes.
 */
@Composable
fun HealthScoreRing(
    score: Int,
    sizeDp: Dp = 112.dp
) {
    val ac = LocalAtlasColors.current
    val strokeColor = when {
        score >= 85 -> ac.ok
        score >= 65 -> ac.warn
        else -> ac.danger
    }
    val clamped = score.coerceIn(0, 100)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(sizeDp)
    ) {
        Canvas(modifier = Modifier.size(sizeDp)) {
            val strokePx = 10.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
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
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$clamped",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = ac.ink
            )
            Text(
                text = "de 100",
                fontSize = 11.sp,
                color = ac.inkMuted
            )
        }
    }
}

/**
 * Web-mirrored `.ac-surface` rounded dark card with crisp 1dp border.
 */
@Composable
fun AtlasCard(
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val ac = LocalAtlasColors.current
    val containerColor = if (highlighted) ac.accentSoft else ac.surface
    val border = BorderStroke(1.dp, if (highlighted) ac.accent else ac.border)
    val shape = MaterialTheme.shapes.medium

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

/**
 * Web-mirrored 2-column hardware metric tile matching InicioView.tsx.
 */
@Composable
fun AtlasMetricTile(
    label: String,
    value: String,
    subtext: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    subtextColor: Color? = null,
    action: (@Composable () -> Unit)? = null
) {
    val ac = LocalAtlasColors.current
    AtlasCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = ac.inkMuted)
            Icon(icon, contentDescription = null, tint = ac.inkMuted, modifier = Modifier.size(16.dp))
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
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

/**
 * Small rounded badge matching the web muted containers.
 */
@Composable
fun AtlasPillLabel(
    text: String,
    color: Color? = null,
    bgColor: Color? = null
) {
    val ac = LocalAtlasColors.current
    Box(
        modifier = Modifier
            .background(bgColor ?: ac.surface2, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = color ?: ac.inkMuted
        )
    }
}
