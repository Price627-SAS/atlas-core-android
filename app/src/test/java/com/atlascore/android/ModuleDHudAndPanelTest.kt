package com.atlascore.android

import com.atlascore.android.core.system.PanelCheckStatus
import com.atlascore.android.core.system.RealDeviceBenchmark
import com.atlascore.android.core.system.ThermalGuardTier
import com.atlascore.android.core.ui.AntiJargon
import com.atlascore.android.ui.overlay.HudBoundsCalculator
import com.atlascore.android.ui.overlay.HudInsetsPx
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleDHudAndPanelTest {

    @Test
    fun hudBounds_respectHeaderCutoutAndFloatingBottomNav() {
        val insets = HudInsetsPx(
            statusBarPx = 80,
            navBarPx = 64,
            cutoutTopPx = 104,
            cutoutBottomPx = 0,
            cutoutLeftPx = 24,
            cutoutRightPx = 16,
            headerClearancePx = 168,
            floatingNavClearancePx = 220,
            edgeMarginPx = 24
        )
        val bounds = HudBoundsCalculator.computeSafeBounds(
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            hudWidthPx = 420,
            hudHeightPx = 180,
            insets = insets
        )
        // Must clear cutout (104) + header (168) + margin (24) = 296
        assertEquals(296, bounds.minY)
        // Must clear left cutout (24) + margin (24) = 48
        assertEquals(48, bounds.minX)
        // Must not overlap floating bottom nav (220) + margin (24) + height (180)
        assertTrue(bounds.maxY <= 2400 - 220 - 24 - 180)
        assertTrue(bounds.maxX <= 1080 - 16 - 24 - 420)

        val clampedTopLeft = HudBoundsCalculator.clampPosition(-500, -500, bounds)
        assertEquals(bounds.minX, clampedTopLeft.x)
        assertEquals(bounds.minY, clampedTopLeft.y)

        val clampedBottomRight = HudBoundsCalculator.clampPosition(9999, 9999, bounds)
        assertEquals(bounds.maxX, clampedBottomRight.x)
        assertEquals(bounds.maxY, clampedBottomRight.y)
    }

    @Test
    fun hudOpacityAndScale_areClampedSafely() {
        assertEquals(0.45f, HudBoundsCalculator.clampOpacity(0.1f), 0.001f)
        assertEquals(1.0f, HudBoundsCalculator.clampOpacity(1.8f), 0.001f)
        assertEquals(0.92f, HudBoundsCalculator.clampOpacity(Float.NaN), 0.001f)
        assertEquals(0.55f, HudBoundsCalculator.clampScale(0.3f), 0.001f)
        assertEquals(1.25f, HudBoundsCalculator.clampScale(2.5f), 0.001f)
        assertEquals(0.85f, HudBoundsCalculator.clampScale(Float.NaN), 0.001f)
    }

    @Test
    fun antiJargonProfiles_hideHzAndScaleInPrincipiante() {
        val badge = AntiJargon.humanizeProfileBadge("jugar", "0.0", "120 Hz", isBeginner = true)
        val desc = AntiJargon.humanizeProfileDescription("diario", "Animaciones 0.2x y 120 Hz", isBeginner = true)
        assertFalse(badge.contains("Hz", ignoreCase = true))
        assertFalse(badge.contains("0.0x", ignoreCase = true))
        assertFalse(desc.contains("Hz", ignoreCase = true))
        assertFalse(desc.contains("0.2x", ignoreCase = true))

        val advBadge = AntiJargon.humanizeProfileBadge("jugar", "0.0", "120 Hz", isBeginner = false)
        assertTrue(advBadge.contains("120 Hz"))
        assertTrue(advBadge.contains("0.0x"))
    }

    @Test
    fun thermalGuard_matchesDocumentedThresholds() {
        assertEquals(ThermalGuardTier.UNAVAILABLE, RealDeviceBenchmark.evaluateThermalGuard(null).tier)
        assertEquals(ThermalGuardTier.NORMAL, RealDeviceBenchmark.evaluateThermalGuard(37.5f).tier)
        assertFalse(RealDeviceBenchmark.evaluateThermalGuard(38.0f).shouldPauseHeavyTasks)
        assertEquals(ThermalGuardTier.CAUTION, RealDeviceBenchmark.evaluateThermalGuard(39.0f).tier)
        assertTrue(RealDeviceBenchmark.evaluateThermalGuard(40.5f).shouldPauseHeavyTasks)
        assertEquals(ThermalGuardTier.CRITICAL, RealDeviceBenchmark.evaluateThermalGuard(42.0f).tier)
        assertTrue(RealDeviceBenchmark.evaluateThermalGuard(43.2f).shouldPauseHeavyTasks)
    }

    @Test
    fun realBenchmark_isRepeatableAndNeverFabricatesNaN() {
        val first = RealDeviceBenchmark.runRepeatable(freeStorageGb = 64.0)
        val second = RealDeviceBenchmark.runRepeatable(freeStorageGb = 64.0)
        assertTrue(first.cpuMs > 0.0 && !first.cpuMs.isNaN())
        assertTrue(second.cpuMs > 0.0 && !second.cpuMs.isNaN())
        assertTrue(first.cpuCores >= 1)
        assertEquals(64.0, first.freeStorageGb)
    }

    @Test
    fun panelCheckStatuses_exposeHonestLabels() {
        assertEquals("Verificado", PanelCheckStatus.VERIFIED_WITH_PROBE.beginnerLabel)
        assertEquals("Verificado con sonda", PanelCheckStatus.VERIFIED_WITH_PROBE.advancedLabel)
        assertEquals("Sin comprobar", PanelCheckStatus.APPLIED_NO_PROBE.beginnerLabel)
        assertEquals("Sin sonda", PanelCheckStatus.APPLIED_NO_PROBE.advancedLabel)
        assertEquals("No disponible", PanelCheckStatus.UNAVAILABLE.beginnerLabel)
        assertEquals("Aplicado", PanelCheckStatus.APPLIED.beginnerLabel)
        assertEquals("Falló", PanelCheckStatus.FAILED.beginnerLabel)
    }
}
