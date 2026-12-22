package com.atlascore.android

import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.security.Sha256ChainVerifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Sha256ChainVerifierTest {
    private fun entry(seq: Long, id: String, prevHash: String, command: String): JournalEntry {
        val ts = "2026-12-22T00:00:0${seq}Z"
        val hash = Sha256ChainVerifier.computeEntryHash(
            prevHash = prevHash,
            id = id,
            timestampIso = ts,
            command = command,
            status = JournalStatus.OK.name,
            ciphertextBase64 = ""
        )
        return JournalEntry(
            id = id,
            seq = seq,
            timestampIso = ts,
            action = "Test $seq",
            moduleId = "atlas.test",
            command = command,
            risk = RiskLevel.SEGURO,
            status = JournalStatus.OK,
            reversible = true,
            steps = emptyList(),
            prevHash = prevHash,
            hash = hash
        )
    }

    @Test
    fun verifiesValidHashChain() {
        val e1 = entry(1, "tx1", AtlasDefaults.GENESIS_HASH, "settings put global window_animation_scale 0.5")
        val e2 = entry(2, "tx2", e1.hash, "settings put global wifi_scan_throttle_enabled 1")

        val check = Sha256ChainVerifier.verify(listOf(e2, e1))
        assertTrue(check.valid)
        assertEquals(2, check.checked)
    }

    @Test
    fun detectsTamperedEntryHash() {
        val e1 = entry(1, "tx1", AtlasDefaults.GENESIS_HASH, "settings put global window_animation_scale 0.5")
        val tampered = e1.copy(command = "rm -rf /")

        val check = Sha256ChainVerifier.verify(listOf(tampered))
        assertFalse(check.valid)
        assertEquals("tx1", check.brokenAtId)
    }
}
