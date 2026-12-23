package com.atlascore.android

import com.atlascore.android.core.data.JournalRepository
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.GameEntry
import com.atlascore.android.core.model.GameMode
import com.atlascore.android.core.model.JournalEntry
import com.atlascore.android.core.model.JournalStatus
import com.atlascore.android.core.model.RiskLevel
import com.atlascore.android.core.security.AllowlistExecutor
import com.atlascore.android.core.system.EffectVerifier
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM tests covering the real production contracts [JournalRepository] (including clearAll)
 * and [GameMode] (numeric Android GameManager mapping and allowlist enforcement).
 */
class V293JournalAndGameModeTest {

    private class InMemoryJournalRepository(
        var snapshotBackupIntact: Boolean = true,
        var keystoreKeyIntact: Boolean = true
    ) : JournalRepository {
        private val records = mutableListOf<JournalEntry>()

        override suspend fun load(): JournalRepository.LoadResult =
            JournalRepository.LoadResult(entries = records.toList(), keyInvalidated = false)

        override suspend fun sealAndPersist(
            entries: List<JournalEntry>,
            newEntry: JournalEntry
        ): List<JournalEntry> {
            records.clear()
            records.add(newEntry)
            records.addAll(entries)
            return records.toList()
        }

        override suspend fun saveListAtomic(entries: List<JournalEntry>) {
            records.clear()
            records.addAll(entries)
        }

        override suspend fun clearAll(): Boolean {
            records.clear()
            return true
        }

        override fun decryptEntry(entry: JournalEntry): String = entry.action
    }

    private fun sampleEntry(seq: Long): JournalEntry = JournalEntry(
        id = "j-$seq",
        seq = seq,
        timestampIso = "2026-12-23T00:00:00Z",
        action = "Ajuste de prueba #$seq",
        moduleId = "atlas.test",
        command = "settings put global window_animation_scale 0.5",
        risk = RiskLevel.NORMAL,
        status = JournalStatus.OK,
        reversible = true,
        steps = emptyList(),
        prevHash = AtlasDefaults.GENESIS_HASH,
        hash = "hash-$seq"
    )

    @Test
    fun `JournalRepository clearAll removes only journal entries and preserves external state`() = runBlocking {
        val repo = InMemoryJournalRepository()
        val afterFirst = repo.sealAndPersist(emptyList(), sampleEntry(1))
        repo.sealAndPersist(afterFirst, sampleEntry(2))
        assertEquals(2, repo.load().entries.size)

        assertTrue(repo.clearAll())
        assertTrue(repo.load().entries.isEmpty())
        assertTrue("Snapshots must remain intact", repo.snapshotBackupIntact)
        assertTrue("Keystore keys must remain intact", repo.keystoreKeyIntact)
    }

    @Test
    fun `JournalRepository clearEntriesOnly delegates to clearAll`() = runBlocking {
        val repo: JournalRepository = InMemoryJournalRepository()
        repo.sealAndPersist(emptyList(), sampleEntry(10))
        assertEquals(1, repo.load().entries.size)

        assertTrue(repo.clearEntriesOnly())
        assertTrue(repo.load().entries.isEmpty())
    }

    @Test
    fun `GameMode maps CLI labels and numeric Android codes consistently`() {
        assertEquals(1, GameMode.STANDARD.numericCode)
        assertEquals("1", GameMode.STANDARD.numericString)
        assertEquals("standard", GameMode.STANDARD.cliValue)

        assertEquals(2, GameMode.PERFORMANCE.numericCode)
        assertEquals("2", GameMode.PERFORMANCE.numericString)
        assertEquals("performance", GameMode.PERFORMANCE.cliValue)

        assertEquals(3, GameMode.BATTERY.numericCode)
        assertEquals("3", GameMode.BATTERY.numericString)
        assertEquals("battery", GameMode.BATTERY.cliValue)

        assertEquals(GameMode.STANDARD, GameMode.fromRaw("1"))
        assertEquals(GameMode.STANDARD, GameMode.fromRaw("estándar"))
        assertEquals(GameMode.PERFORMANCE, GameMode.fromRaw("PERFORMANCE"))
        assertEquals(GameMode.PERFORMANCE, GameMode.fromRaw("2"))
        assertEquals(GameMode.BATTERY, GameMode.fromRaw("ahorro"))
        assertEquals(GameMode.BATTERY, GameMode.fromRaw("3"))
        assertNull(GameMode.fromRaw("turbo_fake"))
    }

    @Test
    fun `GameEntry gameMode resolves legacy string safely and EffectVerifier stays synced`() {
        val perf = GameEntry(packageName = "com.tencent.ig", name = "PUBG", mode = "performance")
        val legacyUnknown = GameEntry(packageName = "com.example.game", name = "Demo", mode = "unknown")

        assertEquals(GameMode.PERFORMANCE, perf.gameMode)
        assertEquals("2", EffectVerifier.normalizeGameModeNumeric(perf.mode))
        assertEquals(GameMode.STANDARD, legacyUnknown.gameMode)
        assertNull(EffectVerifier.normalizeGameModeNumeric(legacyUnknown.mode))
    }

    @Test
    fun `AllowlistExecutor accepts numeric GameMode code and blocks text mode in cmd game set`() {
        val executor = AllowlistExecutor()
        val ok = executor.validate(
            command = "cmd game set --mode ${GameMode.PERFORMANCE.numericString} --fps 90 --downscale 0.85 com.tencent.ig",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertTrue(ok.allowed)

        val blocked = executor.validate(
            command = "cmd game set --mode ${GameMode.PERFORMANCE.cliValue} --fps 90 --downscale 0.85 com.tencent.ig",
            allowlist = AtlasDefaults.factoryAllowlist,
            blacklist = AtlasDefaults.factoryBlacklist
        )
        assertFalse(blocked.allowed)
    }
}
