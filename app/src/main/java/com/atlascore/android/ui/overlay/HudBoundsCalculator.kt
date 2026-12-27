package com.atlascore.android.ui.overlay

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure Kotlin safe-bounds math for the floating gaming HUD (Module D / v4.2.9).
 * Prevents overlapping system status bar, display cutouts/notches, app header/search bar,
 * navigation bar, and bottom floating capsule nav. Supports true compact scaling (0.55..1.25)
 * and magnetic snapping to screen edges.
 */
enum class HudDisplayMode(val raw: String, val label: String) {
    MINIMAL("MINIMAL", "Píldora mínima"),
    COMPACT("COMPACT", "Compacto"),
    EXPANDED("EXPANDED", "Expandido");

    companion object {
        fun fromRaw(raw: String?): HudDisplayMode =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: COMPACT
    }
}

data class HudBoundsPx(
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int
)

data class HudPositionPx(
    val x: Int,
    val y: Int
)

data class HudInsetsPx(
    val statusBarPx: Int = 0,
    val navBarPx: Int = 0,
    val cutoutTopPx: Int = 0,
    val cutoutBottomPx: Int = 0,
    val cutoutLeftPx: Int = 0,
    val cutoutRightPx: Int = 0,
    val headerClearancePx: Int = 0,
    val floatingNavClearancePx: Int = 0,
    val edgeMarginPx: Int = 12
)

object HudBoundsCalculator {
    const val MIN_SCALE = 0.55f
    const val MAX_SCALE = 1.25f
    const val DEFAULT_SNAP_THRESHOLD_PX = 28

    fun clampOpacity(value: Float): Float {
        if (value.isNaN()) return 0.92f
        return ((value.coerceIn(0.45f, 1.0f)) * 100f).roundToInt() / 100f
    }

    fun clampScale(value: Float): Float {
        if (value.isNaN()) return 0.85f
        return ((value.coerceIn(MIN_SCALE, MAX_SCALE)) * 100f).roundToInt() / 100f
    }

    fun computeSafeBounds(
        screenWidthPx: Int,
        screenHeightPx: Int,
        hudWidthPx: Int,
        hudHeightPx: Int,
        insets: HudInsetsPx
    ): HudBoundsPx {
        val safeW = screenWidthPx.coerceAtLeast(1)
        val safeH = screenHeightPx.coerceAtLeast(1)
        val maxUsableW = (safeW - insets.cutoutLeftPx - insets.cutoutRightPx - insets.edgeMarginPx * 2).coerceAtLeast(1)
        val effectiveHudW = hudWidthPx.coerceIn(1, maxUsableW)
        val effectiveHudH = hudHeightPx.coerceAtLeast(1)

        val topClearance = maxOf(insets.statusBarPx, insets.cutoutTopPx) + insets.headerClearancePx
        val bottomClearance = maxOf(insets.navBarPx, insets.cutoutBottomPx, insets.floatingNavClearancePx)

        val minX = insets.cutoutLeftPx + insets.edgeMarginPx
        val maxX = (safeW - insets.cutoutRightPx - insets.edgeMarginPx - effectiveHudW).coerceAtLeast(minX)
        val minY = topClearance + insets.edgeMarginPx
        val maxY = (safeH - bottomClearance - insets.edgeMarginPx - effectiveHudH).coerceAtLeast(minY)

        return HudBoundsPx(minX = minX, maxX = maxX, minY = minY, maxY = maxY)
    }

    fun clampPosition(x: Int, y: Int, bounds: HudBoundsPx): HudPositionPx {
        return HudPositionPx(
            x = x.coerceIn(bounds.minX, bounds.maxX),
            y = y.coerceIn(bounds.minY, bounds.maxY)
        )
    }

    /**
     * Magnetic edge snapping: when released near a screen edge (within thresholdPx),
     * snaps cleanly to that edge while staying strictly inside safe bounds.
     * Passing magnetToNearestHorizontal = true forces anchoring to left/right edge when desired.
     */
    fun snapToEdges(
        x: Int,
        y: Int,
        bounds: HudBoundsPx,
        snapThresholdPx: Int = DEFAULT_SNAP_THRESHOLD_PX,
        snapHorizontalAlways: Boolean = false
    ): HudPositionPx {
        val clamped = clampPosition(x, y, bounds)
        val distLeft = abs(clamped.x - bounds.minX)
        val distRight = abs(bounds.maxX - clamped.x)
        val distTop = abs(clamped.y - bounds.minY)
        val distBottom = abs(bounds.maxY - clamped.y)

        val snappedX = when {
            snapHorizontalAlways -> if (distLeft <= distRight) bounds.minX else bounds.maxX
            distLeft <= snapThresholdPx && distLeft <= distRight -> bounds.minX
            distRight <= snapThresholdPx -> bounds.maxX
            else -> clamped.x
        }
        val snappedY = when {
            distTop <= snapThresholdPx && distTop <= distBottom -> bounds.minY
            distBottom <= snapThresholdPx -> bounds.maxY
            else -> clamped.y
        }
        return HudPositionPx(snappedX, snappedY)
    }
}
