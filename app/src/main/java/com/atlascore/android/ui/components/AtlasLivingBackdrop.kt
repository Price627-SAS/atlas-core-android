package com.atlascore.android.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.atlascore.android.ui.theme.LocalAtlasColors
import kotlin.math.cos
import kotlin.math.sin

/**
 * Checks whether system animations are disabled via ANIMATOR_DURATION_SCALE == 0f
 * so reduced-motion users never see continuous orbital drift.
 */
@Composable
fun rememberAtlasMotionEnabled(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isVisible by remember { mutableStateOf(true) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isVisible = when (event) {
                Lifecycle.Event.ON_RESUME, Lifecycle.Event.ON_START -> true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> false
                else -> isVisible
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val animatorScale = remember(isVisible) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
        }.getOrDefault(1.0f)
    }

    return isVisible && animatorScale > 0.01f
}

/**
 * Subtle multi-layer tonal living backdrop keyed to the active Atlas palette.
 * Draws GPU-light gradients and orbital geometry with zero background polling;
 * automatically pauses when not visible or when system animator scale is 0.
 */
@Composable
fun AtlasLivingBackdrop(
    modifier: Modifier = Modifier,
    oledBlack: Boolean = false,
    highContrast: Boolean = false
) {
    val ac = LocalAtlasColors.current
    if (oledBlack || highContrast) {
        Box(modifier = modifier.fillMaxSize().background(ac.bg))
        return
    }

    val motionEnabled = rememberAtlasMotionEnabled()
    val phase = if (motionEnabled) {
        val transition = rememberInfiniteTransition(label = "atlas_living_backdrop")
        val animatedPhase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 6.2831855f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "backdrop_phase"
        )
        animatedPhase
    } else 0f

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ac.bg)
        val dx1 = cos(phase) * size.width * 0.04f
        val dy1 = sin(phase) * size.height * 0.03f
        val c1 = Offset(size.width * 0.85f + dx1, size.height * 0.14f + dy1)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ac.accent.copy(alpha = 0.11f), ac.accent.copy(alpha = 0f)),
                center = c1,
                radius = size.minDimension * 0.72f
            ),
            center = c1,
            radius = size.minDimension * 0.72f
        )

        val c2 = Offset(size.width * 0.14f - dx1, size.height * 0.82f - dy1)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(ac.ok.copy(alpha = 0.08f), ac.ok.copy(alpha = 0f)),
                center = c2,
                radius = size.minDimension * 0.58f
            ),
            center = c2,
            radius = size.minDimension * 0.58f
        )

        drawCircle(
            color = ac.accent.copy(alpha = 0.07f),
            radius = size.minDimension * 0.36f,
            center = Offset(size.width * 0.88f, size.height * 0.14f),
            style = Stroke(width = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 16f)))
        )
    }
}

/**
 * Clean honest loading skeleton placeholder used while scanner or diagnostics run.
 */
@Composable
fun AtlasSkeletonBlock(
    rows: Int = 3,
    modifier: Modifier = Modifier
) {
    val ac = LocalAtlasColors.current
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 20.dp))
                    .background(ac.surface)
                    .border(1.dp, ac.border, RoundedCornerShape(topStart = 20.dp, topEnd = 10.dp, bottomStart = 10.dp, bottomEnd = 20.dp))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth(0.45f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(ac.surface2))
                    Box(Modifier.fillMaxWidth(0.78f).height(9.dp).clip(RoundedCornerShape(6.dp)).background(ac.surface2.copy(alpha = 0.7f)))
                }
                Box(Modifier.fillMaxWidth(0.22f).height(24.dp).clip(RoundedCornerShape(10.dp)).background(ac.surface2))
            }
        }
    }
}
