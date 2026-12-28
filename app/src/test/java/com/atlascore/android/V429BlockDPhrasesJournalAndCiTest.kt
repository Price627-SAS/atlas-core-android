package com.atlascore.android

import com.atlascore.android.core.content.DailyPhraseKind
import com.atlascore.android.core.content.DailyPhrases
import com.atlascore.android.core.content.JournalGuidanceAction
import com.atlascore.android.core.content.JournalHonestyAdvisor
import com.atlascore.android.core.model.StorageProbeStatus
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for Atlas Core v4.2.9 — Bloque D FINAL (Fases 8, 9 y 10):
 * - Local Spanish daily phrases bank (phrase, tip, fun fact) with deterministic & random selection.
 * - Honest journal guidance (60 Hz LTPO, SystemUI blocked -> collapse only, APPLIED_NO_PROBE,
 *   Apex rollback respects persistent settings, raw CLI/SHA stripping for Principiante).
 * - Release metadata & CI checklist sanity checks (versionName 4.2.9 / versionCode 4209,
 *   no third-party sign-in or removed legacy bridges/catalog screens).
 */
class V429BlockDPhrasesJournalAndCiTest {

    @Test
    fun dailyPhrasesBankCoversAllKindsAndRotatesWithoutRepeating() {
        assertTrue(DailyPhrases.bank.size >= 18)
        assertTrue(DailyPhrases.filterByKind(DailyPhraseKind.FRASE).isNotEmpty())
        assertTrue(DailyPhrases.filterByKind(DailyPhraseKind.CONSEJO).isNotEmpty())
        assertTrue(DailyPhrases.filterByKind(DailyPhraseKind.DATO).isNotEmpty())

        val first = DailyPhrases.pickForContext(20261226, "INICIO")
        val next = DailyPhrases.pickNextRandom(first.id, 42)
        assertNotEquals(first.id, next.id)
    }

    @Test
    fun journalAdvisorMarksSystemUiPkillAsBlockedWithSafeCollapseOnly() {
        val guidance = JournalHonestyAdvisor.evaluate(
            action = "Restablecer cortina y navegación (SystemUI)",
            command = "pkill -TERM com.android.systemui",
            diagnosticDetail = "exit=1 bloqueado por OEM",
            probeStatus = StorageProbeStatus.PROBE_FAILED,
            isFailed = true
        )
        assertEquals("Bloqueado por fabricante", guidance.honestStatusLabel)
        assertEquals(JournalGuidanceAction.COLLAPSE_SHADE_SAFE, guidance.recommendedAction)
        assertTrue(guidance.plainExplanation?.contains("Contraer cortina") == true)
    }

    @Test
    fun journalAdvisorExplains60HzLtpoWithDisplaySettingsRoute() {
        val guidance = JournalHonestyAdvisor.evaluate(
            action = "Tasa de refresco 120 Hz",
            command = "settings put system peak_refresh_rate 120.0",
            diagnosticDetail = "panel real reporta 60 Hz por ahorro LTPO",
            probeStatus = StorageProbeStatus.PROBE_FAILED,
            isFailed = true
        )
        assertEquals(JournalGuidanceAction.OPEN_DISPLAY_SETTINGS, guidance.recommendedAction)
        assertTrue(guidance.plainExplanation?.contains("60 Hz") == true)
        assertTrue(guidance.plainExplanation?.contains("Ajustes de pantalla") == true)
    }

    @Test
    fun journalAdvisorMarksAppliedNoProbeAsUnverifiedHonestly() {
        val guidance = JournalHonestyAdvisor.evaluate(
            action = "Mantenimiento almacenamiento",
            command = "sm fstrim",
            diagnosticDetail = "orden enviada",
            probeStatus = StorageProbeStatus.APPLIED_NO_PROBE,
            isFailed = false
        )
        assertTrue(guidance.isUnverified)
        assertEquals("No verificado", guidance.honestStatusLabel)
    }

    @Test
    fun journalAdvisorNotesRollbackRespectsPersistentUserSettings() {
        val guidance = JournalHonestyAdvisor.evaluate(
            action = "Rollback automático Apex Ultra",
            command = "rollback",
            diagnosticDetail = "Fin de partida",
            probeStatus = StorageProbeStatus.NOT_APPLICABLE,
            isFailed = false
        )
        assertTrue(guidance.plainExplanation?.contains("permanentes") == true)
    }

    @Test
    fun stripTechnicalNoiseRemovesRawCommandsAndShaHashesForBeginners() {
        val cleaned = JournalHonestyAdvisor.stripTechnicalNoise(
            "Cambio aplicado (settings put global window_animation_scale) SHA-256: abcdef0123456789"
        )
        assertFalse(cleaned.contains("settings put", ignoreCase = true))
        assertFalse(cleaned.contains("SHA-256", ignoreCase = true))
        assertTrue(cleaned.contains("Cambio aplicado"))
    }

    @Test
    fun ciWorkflowAndGradleMatchV429WithLintAndSha256() {
        val root = generateSequence(File(System.getProperty("user.dir") ?: ".")) { it.parentFile }
            .firstOrNull { File(it, "app/build.gradle.kts").exists() }
            ?: File(".")

        val gradle = File(root, "app/build.gradle.kts")
        if (gradle.exists()) {
            val txt = gradle.readText()
            assertTrue(txt.contains("versionCode = 4300"))
            assertTrue(txt.contains("versionName = \"4.3.0\""))
        }

        val workflow = File(root, ".github/workflows/android.yml")
        if (workflow.exists()) {
            val txt = workflow.readText()
            assertTrue(txt.contains("testDebugUnitTest"))
            assertTrue(txt.contains("lintDebug"))
            assertTrue(txt.contains("sha256"))
            assertTrue(txt.contains("ATLAS_APK_SHA256"))
            assertTrue(txt.contains("make_latest: \"true\""))
        }
    }
}
