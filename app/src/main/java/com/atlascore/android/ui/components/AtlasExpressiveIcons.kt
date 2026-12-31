package com.atlascore.android.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.atlascore.android.ui.theme.LocalAtlasColors

enum class AtlasIconKind {
    HOME,
    CLEAN,
    GAMES,
    SYSTEM,
    CATALOG,
    JOURNAL,
    RAM,
    DISPLAY,
    NETWORK,
    BATTERY,
    THERMAL,
    SHIELD,
    SEARCH,
    DIAGNOSTIC,
    TUNE
}

/**
 * Unified custom rounded expressive dual-tone vector icon set for Atlas Core v4.4.1.
 * Keeps stroke/fill proportions coherent across navigation, Home Bento, Tools, and Settings.
 */
@Composable
fun AtlasExpressiveIcon(
    kind: AtlasIconKind,
    modifier: Modifier = Modifier,
    sizeDp: Dp = 20.dp,
    tint: Color? = null,
    active: Boolean = false
) {
    val ac = LocalAtlasColors.current
    val strokeColor = tint ?: ac.accent
    val softFill = strokeColor.copy(alpha = if (active) 0.24f else 0.13f)

    Canvas(modifier = modifier.size(sizeDp)) {
        val u = size.minDimension / 24f
        val sw = (1.85f * u).coerceAtLeast(1.4f)
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            AtlasIconKind.HOME -> {
                drawCircle(color = softFill, radius = 4.2f * u, center = Offset(12f * u, 12f * u))
                drawCircle(color = strokeColor, radius = 4.2f * u, center = Offset(12f * u, 12f * u), style = stroke)
                drawCircle(color = strokeColor, radius = 1.7f * u, center = Offset(12f * u, 12f * u))
                drawArc(
                    color = strokeColor,
                    startAngle = 165f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(4.5f * u, 4.5f * u),
                    size = Size(15f * u, 15f * u),
                    style = stroke
                )
                drawArc(
                    color = strokeColor,
                    startAngle = 18f,
                    sweepAngle = 105f,
                    useCenter = false,
                    topLeft = Offset(4.5f * u, 4.5f * u),
                    size = Size(15f * u, 15f * u),
                    style = stroke
                )
                drawCircle(color = strokeColor, radius = 1.6f * u, center = Offset(19.2f * u, 9.2f * u))
            }

            AtlasIconKind.CLEAN -> {
                val p = Path().apply {
                    moveTo(5f * u, 13.5f * u)
                    lineTo(13.5f * u, 5f * u)
                    lineTo(19f * u, 10.5f * u)
                    lineTo(10.5f * u, 19f * u)
                    lineTo(6.5f * u, 19f * u)
                    lineTo(5f * u, 17.5f * u)
                    close()
                }
                drawPath(p, color = softFill)
                drawPath(p, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(10.5f * u, 8f * u), Offset(16f * u, 13.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(14f * u, 19f * u), Offset(20f * u, 19f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(strokeColor, radius = 1.4f * u, center = Offset(18.5f * u, 5.5f * u))
            }

            AtlasIconKind.GAMES -> {
                val pad = Path().apply {
                    moveTo(6.8f * u, 8.5f * u)
                    lineTo(17.2f * u, 8.5f * u)
                    lineTo(20.4f * u, 13.6f * u)
                    lineTo(19.6f * u, 17.3f * u)
                    lineTo(16.5f * u, 17.8f * u)
                    lineTo(14.6f * u, 16.2f * u)
                    lineTo(9.4f * u, 16.2f * u)
                    lineTo(7.5f * u, 17.8f * u)
                    lineTo(4.4f * u, 17.3f * u)
                    lineTo(3.6f * u, 13.6f * u)
                    close()
                }
                drawPath(pad, color = softFill)
                drawPath(pad, color = strokeColor, style = stroke)
                drawLine(strokeColor, Offset(8.5f * u, 11.2f * u), Offset(8.5f * u, 14.2f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(7f * u, 12.7f * u), Offset(10f * u, 12.7f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(strokeColor, radius = 1.15f * u, center = Offset(15.3f * u, 11.8f * u))
                drawCircle(strokeColor, radius = 1.15f * u, center = Offset(17.3f * u, 13.5f * u))
            }

            AtlasIconKind.SYSTEM, AtlasIconKind.TUNE -> {
                drawRoundRect(
                    color = softFill,
                    topLeft = Offset(4f * u, 4f * u),
                    size = Size(16f * u, 16f * u),
                    cornerRadius = CornerRadius(6f * u, 6f * u)
                )
                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(4f * u, 4f * u),
                    size = Size(16f * u, 16f * u),
                    cornerRadius = CornerRadius(6f * u, 6f * u),
                    style = stroke
                )
                drawLine(strokeColor, Offset(8f * u, 9.5f * u), Offset(16f * u, 9.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(8f * u, 14.5f * u), Offset(16f * u, 14.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(ac.surface, radius = 1.9f * u, center = Offset(10.5f * u, 9.5f * u))
                drawCircle(strokeColor, radius = 1.9f * u, center = Offset(10.5f * u, 9.5f * u), style = stroke)
                drawCircle(ac.surface, radius = 1.9f * u, center = Offset(14f * u, 14.5f * u))
                drawCircle(strokeColor, radius = 1.9f * u, center = Offset(14f * u, 14.5f * u), style = stroke)
            }

            AtlasIconKind.CATALOG -> {
                drawRoundRect(softFill, Offset(4f * u, 4f * u), Size(7f * u, 7f * u), CornerRadius(2.4f * u))
                drawRoundRect(strokeColor, Offset(4f * u, 4f * u), Size(7f * u, 7f * u), CornerRadius(2.4f * u), style = stroke)
                drawRoundRect(strokeColor, Offset(13f * u, 4f * u), Size(7f * u, 7f * u), CornerRadius(3.5f * u), style = stroke)
                drawRoundRect(strokeColor, Offset(4f * u, 13f * u), Size(7f * u, 7f * u), CornerRadius(2.4f * u), style = stroke)
                drawLine(strokeColor, Offset(16.5f * u, 13.5f * u), Offset(16.5f * u, 19.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(13.5f * u, 16.5f * u), Offset(19.5f * u, 16.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
            }

            AtlasIconKind.JOURNAL -> {
                drawRoundRect(softFill, Offset(5f * u, 4.5f * u), Size(14f * u, 15.5f * u), CornerRadius(3f * u))
                drawRoundRect(strokeColor, Offset(5f * u, 4.5f * u), Size(14f * u, 15.5f * u), CornerRadius(3f * u), style = stroke)
                drawLine(strokeColor, Offset(8.5f * u, 9.5f * u), Offset(15.5f * u, 9.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(8.5f * u, 13f * u), Offset(13.5f * u, 13f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawCircle(strokeColor, radius = 1.4f * u, center = Offset(15f * u, 16.3f * u))
            }

            AtlasIconKind.RAM -> {
                drawRoundRect(softFill, Offset(4.5f * u, 6.5f * u), Size(15f * u, 11f * u), CornerRadius(3.5f * u))
                drawRoundRect(strokeColor, Offset(4.5f * u, 6.5f * u), Size(15f * u, 11f * u), CornerRadius(3.5f * u), style = stroke)
                listOf(8.5f, 12f, 15.5f).forEach { px ->
                    drawLine(strokeColor, Offset(px * u, 10f * u), Offset(px * u, 14f * u), strokeWidth = sw, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(px * u, 4.2f * u), Offset(px * u, 6.5f * u), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                    drawLine(strokeColor, Offset(px * u, 17.5f * u), Offset(px * u, 19.8f * u), strokeWidth = sw * 0.85f, cap = StrokeCap.Round)
                }
            }

            AtlasIconKind.DISPLAY -> {
                drawRoundRect(softFill, Offset(3.5f * u, 5f * u), Size(17f * u, 12f * u), CornerRadius(3.5f * u))
                drawRoundRect(strokeColor, Offset(3.5f * u, 5f * u), Size(17f * u, 12f * u), CornerRadius(3.5f * u), style = stroke)
                drawLine(strokeColor, Offset(8.5f * u, 19.5f * u), Offset(15.5f * u, 19.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(strokeColor, Offset(12f * u, 17f * u), Offset(12f * u, 19.5f * u), strokeWidth = sw, cap = StrokeCap.Round)
                val wave = Path().apply {
                    moveTo(7.8f * u, 12f * u)
                    lineTo(10.6f * u, 9.2f * u)
                    lineTo(13.1f * u, 11.4f * u)
                    lineTo(16.2f * u, 8.6f * u)
                }
                drawPath(wave, strokeColor, style = stroke)
            }

            AtlasIconKind.NETWORK -> {
                drawCircle(strokeColor, radius = 2f * u, center = Offset(12f * u, 17.5f * u))
                drawArc(strokeColor, startAngle = 220f, sweepAngle = 100f, useCenter = false, topLeft = Offset(7f * u, 11.5f * u), size = Size(10f * u, 8f * u), style = stroke)
                drawArc(strokeColor, startAngle = 215f, sweepAngle = 110f, useCenter = false, topLeft = Offset(3.8f * u, 7.5f * u), size = Size(16.4f * u, 12f * u), style = stroke)
                drawCircle(softFill, radius = 2f * u, center = Offset(18.5f * u, 6f * u))
                drawCircle(strokeColor, radius = 2f * u, center = Offset(18.5f * u, 6f * u), style = Stroke(width = sw * 0.85f))
            }

            AtlasIconKind.BATTERY -> {
                drawRoundRect(softFill, Offset(5f * u, 6.5f * u), Size(13.5f * u, 11f * u), CornerRadius(3.5f * u))
                drawRoundRect(strokeColor, Offset(5f * u, 6.5f * u), Size(13.5f * u, 11f * u), CornerRadius(3.5f * u), style = stroke)
                drawLine(strokeColor, Offset(20f * u, 10f * u), Offset(20f * u, 14f * u), strokeWidth = sw * 1.1f, cap = StrokeCap.Round)
                val bolt = Path().apply {
                    moveTo(12.3f * u, 9f * u)
                    lineTo(9.8f * u, 12.2f * u)
                    lineTo(12.4f * u, 12.2f * u)
                    lineTo(11.2f * u, 15f * u)
                    lineTo(14f * u, 11.8f * u)
                    lineTo(11.4f * u, 11.8f * u)
                    close()
                }
                drawPath(bolt, strokeColor)
            }

            AtlasIconKind.THERMAL -> {
                drawRoundRect(softFill, Offset(9.5f * u, 4f * u), Size(5f * u, 11f * u), CornerRadius(2.5f * u))
                drawRoundRect(strokeColor, Offset(9.5f * u, 4f * u), Size(5f * u, 11f * u), CornerRadius(2.5f * u), style = stroke)
                drawCircle(softFill, radius = 4f * u, center = Offset(12f * u, 17.5f * u))
                drawCircle(strokeColor, radius = 4f * u, center = Offset(12f * u, 17.5f * u), style = stroke)
                drawCircle(strokeColor, radius = 1.9f * u, center = Offset(12f * u, 17.5f * u))
                drawLine(strokeColor, Offset(12f * u, 10f * u), Offset(12f * u, 16f * u), strokeWidth = sw, cap = StrokeCap.Round)
            }

            AtlasIconKind.SHIELD -> {
                val shield = Path().apply {
                    moveTo(12f * u, 3.8f * u)
                    lineTo(18.8f * u, 6.6f * u)
                    lineTo(18.8f * u, 12f * u)
                    lineTo(12f * u, 20.4f * u)
                    lineTo(5.2f * u, 12f * u)
                    lineTo(5.2f * u, 6.6f * u)
                    close()
                }
                drawPath(shield, softFill)
                drawPath(shield, strokeColor, style = stroke)
                val check = Path().apply {
                    moveTo(9.2f * u, 12.2f * u)
                    lineTo(11.2f * u, 14.2f * u)
                    lineTo(15f * u, 10f * u)
                }
                drawPath(check, strokeColor, style = stroke)
            }

            AtlasIconKind.SEARCH -> {
                drawCircle(softFill, radius = 6.2f * u, center = Offset(10.8f * u, 10.8f * u))
                drawCircle(strokeColor, radius = 6.2f * u, center = Offset(10.8f * u, 10.8f * u), style = stroke)
                drawLine(strokeColor, Offset(15.6f * u, 15.6f * u), Offset(19.8f * u, 19.8f * u), strokeWidth = sw * 1.1f, cap = StrokeCap.Round)
            }

            AtlasIconKind.DIAGNOSTIC -> {
                drawCircle(softFill, radius = 8.5f * u, center = Offset(12f * u, 12f * u))
                drawCircle(strokeColor, radius = 8.5f * u, center = Offset(12f * u, 12f * u), style = stroke)
                val check = Path().apply {
                    moveTo(8.2f * u, 12.3f * u)
                    lineTo(10.8f * u, 14.8f * u)
                    lineTo(15.8f * u, 9.4f * u)
                }
                drawPath(check, strokeColor, style = stroke)
            }
        }
    }
}
