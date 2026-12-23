package com.atlascore.android.core.data

import com.atlascore.android.core.model.JournalEntry

/**
 * Production contract for the encrypted transactional journal store.
 * Implemented by [com.atlascore.android.core.security.EncryptedJournalStore].
 */
interface JournalRepository {

    data class LoadResult(
        val entries: List<JournalEntry>,
        val keyInvalidated: Boolean = false,
        val errorMessage: String? = null
    )

    suspend fun load(): LoadResult

    suspend fun sealAndPersist(entries: List<JournalEntry>, newEntry: JournalEntry): List<JournalEntry>

    suspend fun saveListAtomic(entries: List<JournalEntry>)

    /**
     * Deletes ONLY persisted journal records.
     * Must never remove Keystore keys, snapshots, DataStore settings, or active game sessions.
     */
    suspend fun clearAll(): Boolean

    /**
     * Alias kept for v2.9.1+ callers; defaults to [clearAll].
     */
    suspend fun clearEntriesOnly(): Boolean = clearAll()

    fun decryptEntry(entry: JournalEntry): String
}
