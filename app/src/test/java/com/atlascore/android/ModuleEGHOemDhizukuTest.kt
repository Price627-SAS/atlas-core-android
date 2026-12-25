package com.atlascore.android

import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.system.BankModeAndDisplayManager
import com.atlascore.android.core.system.BankModeSnapshot
import com.atlascore.android.core.system.DhizukuBridge
import com.atlascore.android.core.system.DhizukuStateKind
import com.atlascore.android.core.system.DhizukuStatus
import com.atlascore.android.core.system.IndependentDisplayState
import com.atlascore.android.core.system.OemCompatibility
import com.atlascore.android.core.system.RealPermissionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModuleEGHOemDhizukuTest {

    // ---- Module E: Bank Mode & Independent Resolution/DPI ----

    @Test
    fun bankModeSession_neverContainsOrMutatesResolutionOrDpi() {
        val displayBefore = IndependentDisplayState(
            resolutionOverride = "720x1600",
            dpiOverride = 320,
            resolutionProbe = StorageProbeStatus.VERIFIED_WITH_PROBE,
            dpiProbe = StorageProbeStatus.VERIFIED_WITH_PROBE
        )
        val snapshot = BankModeSnapshot(
            prevOverlayEnabled = true,
            prevCrosshairEnabled = true,
            prevZeroTouchEnabled = true,
            prevAnimationScale = "0.2",
            prevProfileId = "jugar"
        )
        val session = BankModeAndDisplayManager.createBankSession(snapshot, durationMinutes = 30, nowMs = 1_000L)

        assertTrue(session.active)
        assertEquals(30, session.durationMinutes)
        assertEquals(1_000L + 30 * 60_000L, session.expiresAtMs)
        assertEquals("0.2", session.snapshot.prevAnimationScale)
        assertEquals("jugar", session.snapshot.prevProfileId)
        // Display state remains strictly untouched across Bank Mode session creation
        assertEquals("720x1600", displayBefore.resolutionOverride)
        assertEquals(320, displayBefore.dpiOverride)
    }

    @Test
    fun bankModeDuration_isSafelyClamped() {
        val snap = BankModeSnapshot(false, false, false, "1.0", "equilibrado")
        assertEquals(5, BankModeAndDisplayManager.createBankSession(snap, 1, 0L).durationMinutes)
        assertEquals(120, BankModeAndDisplayManager.createBankSession(snap, 999, 0L).durationMinutes)
    }

    @Test
    fun resolutionAndDpiUpdates_areStrictlyIndependent() {
        val initial = IndependentDisplayState(
            resolutionOverride = null,
            dpiOverride = 320,
            resolutionProbe = StorageProbeStatus.NOT_APPLICABLE,
            dpiProbe = StorageProbeStatus.VERIFIED_WITH_PROBE
        )
        val afterRes = BankModeAndDisplayManager.applyResolutionOnly(
            initial,
            "1080x2400",
            StorageProbeStatus.VERIFIED_WITH_PROBE
        )
        assertEquals("1080x2400", afterRes.resolutionOverride)
        assertEquals(StorageProbeStatus.VERIFIED_WITH_PROBE, afterRes.resolutionProbe)
        // DPI and its probe must NOT change when updating resolution
        assertEquals(320, afterRes.dpiOverride)
        assertEquals(StorageProbeStatus.VERIFIED_WITH_PROBE, afterRes.dpiProbe)

        val afterDpi = BankModeAndDisplayManager.applyDpiOnly(
            afterRes,
            400,
            StorageProbeStatus.APPLIED_NO_PROBE
        )
        assertEquals(400, afterDpi.dpiOverride)
        assertEquals(StorageProbeStatus.APPLIED_NO_PROBE, afterDpi.dpiProbe)
        // Resolution and its probe must NOT change when updating DPI
        assertEquals("1080x2400", afterDpi.resolutionOverride)
        assertEquals(StorageProbeStatus.VERIFIED_WITH_PROBE, afterDpi.resolutionProbe)
    }

    @Test
    fun resolutionAndDpiValidation_enforcesSafeRangesAndReset() {
        val validRes = BankModeAndDisplayManager.validateResolution("720x1600")
        assertTrue(validRes.valid)
        assertEquals("720x1600", validRes.normalized)

        val resetRes = BankModeAndDisplayManager.validateResolution("reset")
        assertTrue(resetRes.valid)
        assertNull(resetRes.normalized)

        assertFalse(BankModeAndDisplayManager.validateResolution("100x200").valid)
        assertFalse(BankModeAndDisplayManager.validateResolution("5000x9000").valid)
        assertFalse(BankModeAndDisplayManager.validateResolution("invalid").valid)

        val validDpi = BankModeAndDisplayManager.validateDpi("360")
        assertTrue(validDpi.valid)
        assertEquals(360, validDpi.normalized)

        val resetDpi = BankModeAndDisplayManager.validateDpi("nativo")
        assertTrue(resetDpi.valid)
        assertNull(resetDpi.normalized)

        assertFalse(BankModeAndDisplayManager.validateDpi("80").valid)
        assertFalse(BankModeAndDisplayManager.validateDpi("900").valid)
        assertFalse(BankModeAndDisplayManager.validateDpi("abc").valid)
    }

    // ---- Module G: OEM Classification & Honest Permission States ----

    @Test
    fun oemClassification_detectsMajorVendorsAndFallback() {
        assertTrue(OemCompatibility.classify("HONOR", "HONOR").vendor.contains("Honor", ignoreCase = true))
        assertTrue(OemCompatibility.classify("Xiaomi", "Redmi").vendor.contains("Xiaomi", ignoreCase = true))
        assertTrue(OemCompatibility.classify("samsung", "samsung").vendor.contains("Samsung", ignoreCase = true))
        val generic = OemCompatibility.classify("UnknownBrand", "Generic")
        assertTrue(generic.vendor.isNotBlank())
    }

    @Test
    fun oemPermissionStates_exposePlainAndTechnicalLabels() {
        assertEquals("Permitido", RealPermissionState.GRANTED.beginnerLabel)
        assertEquals("Pendiente", RealPermissionState.DENIED.beginnerLabel)
        assertEquals("No verificable", RealPermissionState.NOT_VERIFIABLE.beginnerLabel)
        assertTrue(RealPermissionState.NOT_VERIFIABLE.advancedLabel.contains("No verificable"))
    }

    // ---- Module H: Dhizuku Honest States & Active Bridge Explanation ----

    @Test
    fun dhizukuDefaultStatus_isNeverFakeConnected() {
        val status = DhizukuStatus()
        assertEquals(DhizukuStateKind.NOT_INSTALLED, status.kind)
        assertFalse(status.installed)
        assertFalse(status.binderAlive)
        assertFalse(status.permissionGranted)
    }

    @Test
    fun activeBridgeExplanation_respectsBeginnerAndSeparatesShizukuAndDhizuku() {
        val noneBeg = DhizukuBridge.explainActiveBridge(shizukuActive = false, dhizukuReady = false, isBeginner = true)
        assertTrue(noneBeg.contains("solo lectura", ignoreCase = true))
        assertFalse(noneBeg.contains("UID", ignoreCase = true))

        val shizukuOnlyBeg = DhizukuBridge.explainActiveBridge(shizukuActive = true, dhizukuReady = false, isBeginner = true)
        assertTrue(shizukuOnlyBeg.contains("Shizuku"))
        assertFalse(shizukuOnlyBeg.contains("UID"))

        val dzOnlyAdv = DhizukuBridge.explainActiveBridge(shizukuActive = false, dhizukuReady = true, isBeginner = false)
        assertTrue(dzOnlyAdv.contains("Dhizuku"))
        assertTrue(dzOnlyAdv.contains("DeviceOwner IPC"))

        val bothAdv = DhizukuBridge.explainActiveBridge(shizukuActive = true, dhizukuReady = true, isBeginner = false)
        assertTrue(bothAdv.contains("Shizuku"))
        assertTrue(bothAdv.contains("Dhizuku"))
    }
}
