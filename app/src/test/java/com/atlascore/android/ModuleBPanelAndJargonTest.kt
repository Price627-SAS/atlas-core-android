package com.atlascore.android

import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.StorageProbeStatus
import com.atlascore.android.core.ui.AntiJargon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verificación Módulo B + Panel + Evidencia Honor v4.2.1 (TRIM sin sonda).
 */
class ModuleBPanelAndJargonTest {

    @Test
    fun beginnerModeStripsForbiddenJargon() {
        val raw = "Ciclo P-S-E-V-J con Shizuku UID 2000, WRITE_SECURE_SETTINGS, DNS privado, Blur OFF, FAILED_VERIFICATION, HMAC, AES-256-GCM, SHA-256 y fstrim exit=0"
        val clean = AntiJargon.humanizeForBeginners(raw, isBeginner = true)

        val forbidden = listOf(
            "P-S-E-V-J",
            "Shizuku",
            "UID 2000",
            "WRITE_SECURE_SETTINGS",
            "DNS",
            "Blur",
            "FAILED_VERIFICATION",
            "HMAC",
            "AES",
            "SHA",
            "fstrim",
            "exit=0"
        )
        forbidden.forEach { term ->
            assertFalse("No debe aparecer '$term' en modo Principiante: $clean", clean.contains(term, ignoreCase = true))
        }
    }

    @Test
    fun advancedModePreservesTechnicalText() {
        val raw = "P-S-E-V-J · Shizuku UID 2000 · AES-256-GCM · exit=0"
        val kept = AntiJargon.humanizeForBeginners(raw, isBeginner = false)
        assertEquals(raw, kept)
    }

    @Test
    fun trimWithoutProbeIsNeverMarkedVerified() {
        val info = AntiJargon.formatStorageTrimStatus(StorageProbeStatus.APPLIED_NO_PROBE, isBeginner = true)
        assertFalse(info.verified)
        assertTrue(info.summary.contains("no está verificado", ignoreCase = true))

        val badge = AntiJargon.beginnerJournalStatusLabel(JournalStatus.OK, StorageProbeStatus.APPLIED_NO_PROBE)
        assertEquals("Aplicado sin comprobar", badge)
    }

    @Test
    fun trimWithProbeAndFailedProbeAreDistinct() {
        val verified = AntiJargon.formatStorageTrimStatus(StorageProbeStatus.VERIFIED_WITH_PROBE, isBeginner = false)
        assertTrue(verified.verified)

        val failed = AntiJargon.formatStorageTrimStatus(StorageProbeStatus.PROBE_FAILED, isBeginner = false)
        assertFalse(failed.verified)
    }
}
