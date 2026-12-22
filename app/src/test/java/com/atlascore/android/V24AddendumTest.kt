package com.atlascore.android

import com.atlascore.android.core.ai.LocalAiEngine
import com.atlascore.android.core.model.AiNeuralWeights
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.CustomThemeSpec
import com.atlascore.android.core.model.SnapshotSample
import com.atlascore.android.core.model.ThemePreset
import com.atlascore.android.core.security.BackupCrypto
import com.atlascore.android.core.security.ThermalGuard
import com.atlascore.android.core.system.OemCompatibility
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V24AddendumTest {

    @Test
    fun allTenDeclarativeModulesHaveFullContract() {
        val mods = AtlasDefaults.declarativeModules
        assertEquals(10, mods.size)
        val requiredIds = setOf(
            "atlas.lmkd_zram_control",
            "atlas.animation_scale_override",
            "atlas.voice_noise_suppression",
            "atlas.audio_management",
            "atlas.audio_reverb",
            "atlas.telemetry_touch_storage_suite",
            "atlas.autostart_boot_audit",
            "atlas.trigger_engine",
            "atlas.doze_wakelock_control",
            "atlas.permission_sensor_audit"
        )
        assertEquals(requiredIds, mods.map { it.id }.toSet())
        assertTrue(mods.all { it.preconditions.isNotBlank() && it.snapshotKeys.isNotEmpty() && it.rollbackStrategy.isNotBlank() })
    }

    @Test
    fun privacidadAndRendimientoProfilesArePresent() {
        val ids = AtlasDefaults.builtInProfiles.map { it.id }.toSet()
        assertEquals(11, ids.size)
        assertTrue("privacidad" in ids)
        assertTrue("rendimiento" in ids)
    }

    @Test
    fun oemCompatibilityClassifiesAllRequestedVendors() {
        assertEquals("MagicOS", OemCompatibility.classify("HONOR", "HONOR").skin)
        assertEquals("One UI", OemCompatibility.classify("samsung", "samsung").skin)
        assertTrue(OemCompatibility.classify("Xiaomi", "Redmi").skin.contains("HyperOS"))
        assertTrue(OemCompatibility.classify("Google", "google").skin.contains("Pixel"))
        assertTrue(OemCompatibility.classify("Motorola", "motorola").skin.contains("MyUX"))
    }

    @Test
    fun thermalGuardBlocksHeavyAiAtCautionAndCritical() {
        assertTrue(ThermalGuard.checkHeavyAiAllowed(38.0f).allowed)
        assertFalse(ThermalGuard.checkHeavyAiAllowed(39.0f).allowed)
        assertFalse(ThermalGuard.checkHeavyAiAllowed(41.0f).allowed)
        assertFalse(ThermalGuard.checkHeavyAiAllowed(42.5f).allowed)
    }

    @Test
    fun aiTrendAnalysisEstimatesDrainAndStorageFill() {
        val history = listOf(
            SnapshotSample(0L, 80, false, 33f, 3000, 8000, 50, 128),
            SnapshotSample(2 * 3_600_000L, 60, false, 35f, 3400, 8000, 51, 128)
        )
        val report = LocalAiEngine.analyzeTrends(history)
        assertNotNull(report.batteryDrainPctPerHour)
        assertEquals(10.0f, report.batteryDrainPctPerHour!!, 0.2f)
        assertTrue(report.storageFillGbPerDay!! > 0f)
        assertEquals(2.0f, report.tempDeltaC!!, 0.01f)
    }

    @Test
    fun aiUserVotesUpdateWeightsAndCounts() {
        val w0 = AiNeuralWeights()
        val w1 = LocalAiEngine.recordUserVote(w0, helpful = true)
        assertEquals(1, w1.helpfulVotes)
        assertTrue(w1.wSuccessFeedback > w0.wSuccessFeedback)
        val w2 = LocalAiEngine.recordUserVote(w1, helpful = false)
        assertEquals(1, w2.unhelpfulVotes)
    }

    @Test
    fun backupCryptoEncryptsPreviewsAndRejectsWrongPassword() {
        val sampleJson = """{"themePreset":"SINFONIA","activeProfileId":"privacidad"}"""
        val encrypted = BackupCrypto.encryptBackup(sampleJson, "claveSegura123", "2026-12-22T02:00:00Z")
        val okPreview = BackupCrypto.previewAndDecryptBackup(encrypted, "claveSegura123")
        assertTrue(okPreview.valid)
        assertEquals(sampleJson, okPreview.payloadJson)

        val badPreview = BackupCrypto.previewAndDecryptBackup(encrypted, "otraClave")
        assertFalse(badPreview.valid)

        val legacyPreview = BackupCrypto.previewAndDecryptBackup(sampleJson, "")
        assertTrue(legacyPreview.valid)
        assertEquals("legacy-json", legacyPreview.format)
    }

    @Test
    fun themeQrPayloadRoundTripsAndRejectsGarbage() {
        val custom = CustomThemeSpec("t1", "Mi Carbon", ThemePreset.CARBON, true, "#34BFA4", 20, 1.05f)
        val qr = BackupCrypto.encodeThemeQrPayload(custom)
        assertTrue(qr.startsWith(BackupCrypto.THEME_QR_PREFIX))
        val decoded = BackupCrypto.decodeThemeQrPayload(qr)
        assertNotNull(decoded)
        assertEquals("Mi Carbon", decoded!!.name)
        assertEquals(ThemePreset.CARBON, decoded.basePreset)
        assertNull(BackupCrypto.decodeThemeQrPayload("texto-invalido"))
    }
}
