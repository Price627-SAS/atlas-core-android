package com.atlascore.android

import android.app.NotificationManager
import com.atlascore.android.core.automation.NotificationPolicyController
import com.atlascore.android.core.model.ApexEngineConfig
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameSessionSnapshot
import com.atlascore.android.core.network.NetworkLatencyController
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.EffectVerifier
import com.atlascore.android.core.system.SurfaceFlingerFpsProbe
import com.atlascore.android.ui.overlay.PixelShiftCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V31ApexUltraTest {

    private val executor = AllowlistExecutor()

    @Test
    fun surfaceFlingerTimeStatsParsesAverageFpsHistogramAndDegradesCleanly() {
        val sampleAverage = """
            layerName=SurfaceView[com.activision.callofduty.shooter/com.codm.GameActivity]#0
            totalFrames=2400 averageFPS=89.42
        """.trimIndent()
        val parsedAvg = SurfaceFlingerFpsProbe.parseTimestatsOutput(
            raw = sampleAverage,
            packageName = "com.activision.callofduty.shooter"
        )
        assertEquals(89.42f, parsedAvg ?: 0f, 0.05f)

        val sampleHistogram = """
            layerName=SurfaceView[com.tencent.ig/com.epicgames.ue4.GameActivity]#1
            presentToPresent=11ms:45 12ms:55
        """.trimIndent()
        val parsedHist = SurfaceFlingerFpsProbe.parseTimestatsOutput(
            raw = sampleHistogram,
            packageName = "com.tencent.ig"
        )
        // Weighted average = (11*45 + 12*55) / 100 = 11.55 ms => ~86.58 FPS
        assertEquals(86.58f, parsedHist ?: 0f, 0.6f)

        assertNull(SurfaceFlingerFpsProbe.parseTimestatsOutput("", "com.tencent.ig"))
        assertNull(SurfaceFlingerFpsProbe.parseTimestatsOutput("TimeStats disabled by OEM", "com.tencent.ig"))
    }

    @Test
    fun gameOverlayAllowlistCommandAndVerificationFallbackWorkCleanly() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist
        val pkg = "com.miHoYo.GenshinImpact"

        val putCmd = EffectVerifier.buildGameOverlayPutCommand(pkg, percent = 75, targetFps = 90)
        val delCmd = EffectVerifier.buildGameOverlayDeleteCommand(pkg)

        assertTrue(putCmd.contains("device_config put game_overlay $pkg"))
        assertTrue(putCmd.contains("downscaleFactor=0.75"))
        assertTrue(putCmd.contains("fps=90"))
        assertEquals("device_config delete game_overlay $pkg", delCmd)

        assertTrue(executor.validate(putCmd, al, bl).allowed)
        assertTrue(executor.validate(delCmd, al, bl).allowed)
        assertFalse(executor.validate("device_config put game_overlay badpkg mode=2", al, bl).allowed)
        assertFalse(executor.validate("device_config put game_overlay $pkg mode=performance", al, bl).allowed)
        assertFalse(executor.validate("device_config put game_overlay $pkg mode=2;reboot", al, bl).allowed)

        val verifiedOk = EffectVerifier.verifyGameOverlayConfig(
            packageName = pkg,
            expectedDownscale = "0.75",
            expectedFps = 90,
            dumpsysGameOut = "$pkg mode=2 downscaleFactor=0.75 fps=90"
        )
        assertTrue(verifiedOk.ok)

        val oemIgnored = EffectVerifier.verifyGameOverlayConfig(
            packageName = pkg,
            expectedDownscale = "0.75",
            expectedFps = 90,
            dumpsysGameOut = "GameManagerService: no overlays registered"
        )
        assertFalse(oemIgnored.ok)
    }

    @Test
    fun aotCompileAndSurfaceFlingerAndSoftHibernationAllowlistRulesValidateStrictly() {
        val al = AtlasDefaults.factoryAllowlist
        val bl = AtlasDefaults.factoryBlacklist

        assertTrue(executor.validate("dumpsys SurfaceFlinger --timestats -clear -enable", al, bl).allowed)
        assertTrue(executor.validate("dumpsys SurfaceFlinger --timestats -dump", al, bl).allowed)
        assertTrue(executor.validate("dumpsys SurfaceFlinger --timestats -disable", al, bl).allowed)
        assertFalse(executor.validate("dumpsys SurfaceFlinger --timestats -erase", al, bl).allowed)

        assertTrue(executor.validate("cmd package compile -m speed-profile com.dts.freefireth", al, bl).allowed)
        assertTrue(executor.validate("cmd package compile -m speed-profile -f com.dts.freefireth", al, bl).allowed)
        assertTrue(executor.validate("cmd package compile -m everything -f com.dts.freefireth", al, bl).allowed)
        assertFalse(executor.validate("cmd package compile -m quiche -f com.dts.freefireth", al, bl).allowed)

        assertTrue(executor.validate("cmd appops set com.instagram.android RUN_ANY_IN_BACKGROUND ignore", al, bl).allowed)
        assertTrue(executor.validate("cmd appops set com.instagram.android RUN_ANY_IN_BACKGROUND allow", al, bl).allowed)
        assertTrue(executor.validate("cmd appops get com.instagram.android RUN_ANY_IN_BACKGROUND", al, bl).allowed)
    }

    @Test
    fun pixelShiftCalculatorCyclesFourQuadrantsOnFortyFiveSecondInterval() {
        assertEquals(45_000L, PixelShiftCalculator.SHIFT_INTERVAL_MS)
        assertEquals(-2 to 0, PixelShiftCalculator.offsetForStep(0))
        assertEquals(0 to -2, PixelShiftCalculator.offsetForStep(1))
        assertEquals(2 to 0, PixelShiftCalculator.offsetForStep(2))
        assertEquals(0 to 2, PixelShiftCalculator.offsetForStep(3))
        assertEquals(-2 to 0, PixelShiftCalculator.offsetForStep(4))

        // Transition from (0,0) -> step 0 is (-2,0); then step 0 -> step 1 delta is (+2,-2)
        assertEquals(-2 to 0, PixelShiftCalculator.deltaBetween(0 to 0, 0))
        assertEquals(2 to -2, PixelShiftCalculator.deltaBetween(-2 to 0, 1))
    }

    @Test
    fun notificationPolicyAndWifiLowLatencyControllersComputeExactRollbackTransitions() {
        val denied = NotificationPolicyController.computeApplyTransition(
            policyGranted = false,
            currentFilter = NotificationManager.INTERRUPTION_FILTER_ALL
        )
        assertFalse(denied.applied)
        assertTrue(denied.needsPolicyAccess)

        val applied = NotificationPolicyController.computeApplyTransition(
            policyGranted = true,
            currentFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            alarmsOnly = false
        )
        assertTrue(applied.applied)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, applied.prevFilter)
        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, applied.activeFilter)

        val restored = NotificationPolicyController.computeRestoreFilter(
            policyGranted = true,
            savedPrevFilter = applied.prevFilter
        )
        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, restored)

        val wifiAcquired = NetworkLatencyController.evaluateTransition(
            wifiConnected = true,
            alreadyHeld = false,
            requestAcquire = true
        )
        assertTrue(wifiAcquired.acquired)
        assertTrue(wifiAcquired.held)

        val wifiReleased = NetworkLatencyController.evaluateTransition(
            wifiConnected = true,
            alreadyHeld = true,
            requestAcquire = false
        )
        assertFalse(wifiReleased.held)
    }

    @Test
    fun v31SchemaDefaultsAndParityMatrixPreserveSchemaVersion29() {
        val persisted = AtlasPersistedState()
        assertEquals(29, persisted.schemaVersion)
        assertEquals(6, AtlasDefaults.parityMatrixV310.size)

        val cfg = ApexEngineConfig()
        assertTrue(cfg.oledPixelShiftEnabled)
        assertTrue(cfg.wifiLowLatencyEnabled)
        assertTrue(cfg.dndPolicyInGameEnabled)
        assertTrue(cfg.preferNativeGameOverlay)

        val game = GameEntry(packageName = "com.tencent.ig", name = "PUBG Mobile")
        assertTrue(game.useGameOverlay)
        assertNull(game.aotCompiledMode)

        val snap = GameSessionSnapshot(active = true, packageName = game.packageName)
        assertNull(snap.prevInterruptionFilter)
        assertFalse(snap.usedGameOverlay)
        assertTrue(snap.softHibernatedBuckets.isEmpty())
        assertFalse(snap.wifiLockHeld)
    }
}
