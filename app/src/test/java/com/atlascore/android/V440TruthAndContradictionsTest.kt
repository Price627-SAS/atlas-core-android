package com.atlascore.android

import com.atlascore.android.core.model.ThermalZone
import com.atlascore.android.core.security.ThermalGuard
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.BatteryFlowState
import com.atlascore.android.core.system.RealDeviceBenchmark
import com.atlascore.android.core.system.ShizukuHealthState
import com.atlascore.android.core.system.ThermalGuardTier
import com.atlascore.android.core.system.TrafficLightStatus
import com.atlascore.android.core.system.TruthEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class V440TruthAndContradictionsTest {

    @Test
    fun shizukuSingleSourceOfTruth_activeBinderNeverReportsNotReady() {
        val truth = TruthEngine.deriveShizukuTruth(
            installed = false, // Simulates Android 11+ visibility miss while Binder is alive
            binderAlive = true,
            permissionGranted = true,
            uid = 2000
        )
        assertEquals(ShizukuHealthState.ACTIVE_UID2000, truth.state)
        assertTrue(truth.ready)
        assertEquals(TrafficLightStatus.VERIFIED_GREEN, truth.trafficLight)
        assertFalse(truth.shortBadge.contains("No", ignoreCase = true))
    }

    @Test
    fun shizukuDenied_neverFallsBackOrShowsGreen() {
        val truth = TruthEngine.deriveShizukuTruth(
            installed = true,
            binderAlive = true,
            permissionGranted = false,
            permissionDeniedByUser = true
        )
        assertEquals(ShizukuHealthState.PERMISSION_DENIED, truth.state)
        assertFalse(truth.ready)
        assertEquals(TrafficLightStatus.FAILED_RED, truth.trafficLight)
    }

    @Test
    fun thermalAt29C_isNeverPausedEvenIfPersistedFlagWasStaleTrue() {
        val truth = TruthEngine.deriveThermalTruth(29.0f)
        assertEquals(ThermalZone.NORMAL, truth.zone)
        assertFalse(truth.shouldPauseHeavyTasks)
        assertEquals(TrafficLightStatus.VERIFIED_GREEN, truth.trafficLight)

        val effectivePause = ThermalGuard.resolveEffectiveThermalPause(
            tempCelsius = 29.0f,
            persistedPausedByThermal = true,
            manualUserPause = false
        )
        assertFalse("29 °C must clear stale thermal pause", effectivePause)

        val manualPause = ThermalGuard.resolveEffectiveThermalPause(
            tempCelsius = 29.0f,
            persistedPausedByThermal = false,
            manualUserPause = true
        )
        assertTrue("Manual user pause must be respected", manualPause)
    }

    @Test
    fun thermalGuardAndBenchmark_shareIdenticalThresholdsAt38_5C() {
        val guardZone = ThermalGuard.classify(38.5f)
        val benchState = RealDeviceBenchmark.evaluateThermalGuard(38.5f)
        assertEquals(ThermalZone.CAUTION, guardZone)
        assertEquals(ThermalGuardTier.CAUTION, benchState.tier)
        assertTrue(benchState.shouldPauseHeavyTasks)
    }

    @Test
    fun batteryTruth_returnsSingleCoherentStateNeverBothEnUsoAndEnDescarga() {
        val discharging = TruthEngine.deriveBatteryTruth(percent = 64, isCharging = false)
        assertEquals(BatteryFlowState.DISCHARGING, discharging.state)
        assertEquals("En descarga", discharging.statusLabel)

        val charging = TruthEngine.deriveBatteryTruth(percent = 64, isCharging = true)
        assertEquals(BatteryFlowState.CHARGING, charging.state)
        assertEquals("Cargando", charging.statusLabel)

        val unknown = TruthEngine.deriveBatteryTruth(percent = null, isCharging = false)
        assertEquals(BatteryFlowState.UNKNOWN, unknown.state)
        assertEquals("No disponible", unknown.statusLabel)
    }

    @Test
    fun displayTruth_coherentlyRelatesResolutionDpiAndSmallestWidth() {
        val truth = BankModeAndDisplayManager.describeDisplayCoherence(
            widthPx = 1200,
            heightPx = 2664,
            dpi = 409,
            resolutionOverride = null,
            dpiOverride = 409
        )
        assertEquals("1200×2664", truth.resolutionLabel)
        assertEquals(409, truth.dpi)
        assertEquals(469, truth.smallestWidthDp)
        assertTrue(truth.coherenceExplanation.contains("469 dp"))
        assertTrue(truth.coherenceExplanation.contains("409 dpi"))
    }

    @Test
    fun trafficLight_neverPromotesUnverifiedToGreen() {
        val unverified = TrafficLightStatus.fromProbe(applied = true, readBackConfirmed = false)
        assertEquals(TrafficLightStatus.UNVERIFIED_YELLOW, unverified)
        assertFalse(unverified.countsAsVerified)

        val verified = TrafficLightStatus.fromProbe(applied = true, readBackConfirmed = true)
        assertEquals(TrafficLightStatus.VERIFIED_GREEN, verified)
        assertTrue(verified.countsAsVerified)

        val unavailable = TrafficLightStatus.fromProbe(applied = false, readBackConfirmed = false, available = false)
        assertEquals(TrafficLightStatus.UNAVAILABLE_GRAY, unavailable)
        assertFalse(unavailable.countsAsVerified)
    }

    @Test
    fun oemCompatMatrix_coversFiveRequiredVendors() {
        val ids = TruthEngine.OEM_COMPAT_MATRIX_V44.map { it.id }.toSet()
        assertTrue(ids.containsAll(setOf("honor", "samsung", "xiaomi", "pixel", "motorola")))
    }
}
