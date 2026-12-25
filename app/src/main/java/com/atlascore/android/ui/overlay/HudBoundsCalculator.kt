package com.atlascore.android.ui.overlay

import kotlin.math.roundToInt

/**
 * Pure Kotlin safe-bounds math for the floating gaming HUD (Module D).
 * Prevents overlapping system status bar, display cutouts/notches, app header/search bar,
 * navigation bar, and bottom floating capsule nav.
 */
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
    val edgeMarginPx: Int = 16
)

object HudBoundsCalculator {
    fun clampOpacity(value: Float): Float {
        if (value.isNaN()) return 0.92f
        return ((value.coerceIn(0.45f, 1.0f)) * 100f).roundToInt() / 100f
    }

    fun clampScale(value: Float): Float {
        if (value.isNaN()) return 1.0f
        return ((value.coerceIn(0.85f, 1.25f)) * 100f).roundToInt() / 100f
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
}
