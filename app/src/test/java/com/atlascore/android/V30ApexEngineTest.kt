package com.atlascore.android

import com.atlascore.android.core.automation.ApexSessionCoordinator
import com.atlascore.android.core.model.ApexEngineConfig
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.CrosshairConfig
import com.atlascore.android.core.model.CrosshairStyle
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.model.ResolutionScalePreset
import com.atlascore.android.core.model.ThermalZone
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.security.ApexThermalAction
import com.atlascore.android.core.security.ThermalGuard
import com.atlascore.android.core.system.EffectVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V30ApexEngineTest {

    private val executor = AllowlistExecutor()

    @Test
    fun proportionalDisplayScalingComputesEvenDimensionsAndExactRollback() {
        val plan75 = AtlasDefaults.calculateProportionalScale(
            physicalWidth = 1200,
            physicalHeight = 2640,
            physicalDpi = 480,
            percent = 75
        )
        assertEquals(900, plan75.targetWidth)
        assertEquals(1980, plan75.targetHeight)
        assertEquals(360, plan75.targetDpi)
        assertEquals("wm size 900x1980", plan75.wmSizeCommand)
        assertEquals("wm density 360", plan75.wmDensityCommand)

        val plan85 = AtlasDefaults.calculateProportionalScale(
            physicalWidth = 1080,
            physicalHeight = 2400,
            physicalDpi = 440,
            percent = 85
        )
        assertEquals(0, plan85.targetWidth % 2)
        assertEquals(0, plan85.targetHeight % 2)
        assertEquals(374, plan85.targetDpi)
        assertTrue(executor.validate(plan85.wmSizeCommand, AtlasDefaults.factoryAllowlist, AtlasDefaults.factoryBlacklist).allowed)
        assertTrue(executor.validate(plan85.wmDensityCommand, AtlasDefaults.factoryAllowlist, AtlasDefaults.factoryBlacklist).allowed)

        val resetPlan = AtlasDefaults.calculateProportionalScale(1200, 2640, 480, 100)
        assertEquals("wm size reset", resetPlan.wmSizeCommand)
        assertEquals("wm density reset", resetPlan.wmDensityCommand)
        assertTrue(executor.validate(resetPlan.wmSizeCommand, AtlasDefaults.factoryAllowlist, AtlasDefaults.factoryBlacklist).allowed)
        assertTrue(executor.validate(resetPlan.wmDensityCommand, AtlasDefaults.factoryAllowlist, AtlasDefaults.factoryBlacklist).allowed)
    }

    @Test
    fun displayOverrideParsingRestoresExistingCustomValuesInsteadOfResettingThem() {
        assertEquals(
            "900x2000",
            EffectVerifier.parseWmSizeOverride("Physical size: 1080x2400\nOverride size: 900x2000")
        )
        assertEquals(null, EffectVerifier.parseWmSizeOverride("Physical size: 1080x2400"))
        assertEquals(420, EffectVerifier.parseWmDensityOverride("Physical density: 440\nOverride density: 420"))
        assertEquals(null, EffectVerifier.parseWmDensityOverride("Physical density: 440"))
        assertEquals(null, EffectVerifier.parseWmDensityOverride("Override density: 90"))
        assertEquals(1080 to 2400, EffectVerifier.parseWmPhysicalSize("Physical size: 1080x2400\nOverride size: 900x2000"))
        assertEquals(440, EffectVerifier.parseWmPhysicalDensity("Physical density: 440\nOverride density: 420"))
    }

    @Test
    fun thermalGuardEscalatesReactiveThresholdsAndPreservesLegacyZones() {
        assertEquals(38.0f, ThermalGuard.NORMAL_MAX_CELSIUS, 0.01f)
        assertEquals(42.0f, ThermalGuard.CRITICAL_MIN_CELSIUS, 0.01f)
        assertEquals(41.0f, ThermalGuard.APEX_DEGRADE_MIN_CELSIUS, 0.01f)
        assertEquals(44.0f, ThermalGuard.APEX_ROLLBACK_MIN_CELSIUS, 0.01f)

        val optimal = ThermalGuard.evaluateApexSessionThermal(39.5f)
        assertEquals(ApexThermalAction.OPTIMAL, optimal.action)
        assertEquals(ThermalZone.CAUTION, optimal.zone)

        val degrade = ThermalGuard.evaluateApexSessionThermal(41.5f)
        assertEquals(ApexThermalAction.DEGRADE_TO_BALANCED, degrade.action)

        val rollback = ThermalGuard.evaluateApexSessionThermal(44.6f)
        assertEquals(ApexThermalAction.FORCE_ROLLBACK, rollback.action)
        assertEquals(ThermalZone.CRITICAL, rollback.zone)
    }

    @Test
    fun allowlistValidatesSafeHibernationAndRejectsCriticalPackages() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist

        assertTrue(executor.validate("am force-stop com.instagram.android", al, bl).allowed)
        assertTrue(executor.validate("am force-stop com.spotify.music", al, bl).allowed)

        assertFalse(executor.validate("am force-stop com.android.systemui", al, bl).allowed)
        assertFalse(executor.validate("am force-stop moe.shizuku.privileged.api", al, bl).allowed)
        assertFalse(executor.validate("am force-stop com.atlascore.android", al, bl).allowed)
        assertFalse(executor.validate("am force-stop com.android.settings", al, bl).allowed)
        assertFalse(executor.validate("am force-stop com.whatsapp; reboot", al, bl).allowed)

        assertTrue(executor.validate("wm size 540x1200", al, bl).allowed)
        assertTrue(executor.validate("wm density 180", al, bl).allowed)
        assertFalse(executor.validate("wm size 100x200", al, bl).allowed)
        assertFalse(executor.validate("wm density 90", al, bl).allowed)

        assertTrue(executor.validate("cmd game set --mode 2 --fps 90 --downscale 0.75 com.tencent.ig", al, bl).allowed)
        assertTrue(executor.validate("cmd game set --mode 1 --fps 0 --downscale 1.0 com.tencent.ig", al, bl).allowed)
        assertFalse(executor.validate("cmd game set --mode performance com.tencent.ig", al, bl).allowed)
    }

    @Test
    fun foregroundFilterAndV30SchemaDefaultsPreserveBackwardCompatibility() {
        assertTrue(ApexSessionCoordinator.shouldIgnoreForegroundPackage("com.android.systemui"))
        assertTrue(ApexSessionCoordinator.shouldIgnoreForegroundPackage("com.google.android.inputmethod.latin"))
        assertTrue(ApexSessionCoordinator.shouldIgnoreForegroundPackage("com.atlascore.android"))
        assertFalse(ApexSessionCoordinator.shouldIgnoreForegroundPackage("com.activision.callofduty.shooter"))

        val state = AtlasPersistedState()
        assertEquals(29, state.schemaVersion)
        assertEquals(6, AtlasDefaults.parityMatrixV300.size)
        assertEquals(CrosshairStyle.CROSS, CrosshairConfig().style)
        assertEquals(ResolutionScalePreset.APEX_75, ResolutionScalePreset.fromPercent(75))

        val game = GameEntry(packageName = "com.dts.freefireth", name = "Free Fire")
        assertEquals(100, game.resolutionPercent)
        assertEquals(GameMode.PERFORMANCE, game.gameMode)
        assertFalse(game.autoOverlay)
        assertFalse(game.autoFirewall)

        val snapshot = GameSessionSnapshot(active = true, packageName = game.packageName)
        assertFalse(snapshot.thermalDegraded)
        assertFalse(ApexEngineConfig().zeroTouchEnabled)
    }
}
