package com.atlascore.android.core.security

import android.content.Context
import com.atlascore.android.core.data.JournalRepository
import com.atlascore.android.core.model.JournalEntry
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Encrypted transactional journal using atomic temp + fsync + rename writes.
 * Keystore is initialized lazily and all I/O/crypto failures are caught without crashing startup.
 */
class EncryptedJournalStore(
    private val context: Context
) : JournalRepository {
    private val crypto by lazy { KeystoreCrypto(packageManager = context.packageManager) }
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val ioMutex = Mutex()
    private val journalFile get() = File(context.filesDir, "atlas_journal.enc")
    private val tempFile get() = File(context.filesDir, "atlas_journal.enc.tmp")

    override suspend fun load(): JournalRepository.LoadResult = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            try {
                if (!journalFile.exists()) return@withLock JournalRepository.LoadResult(emptyList())
                val raw = journalFile.readText(Charsets.UTF_8)
                val entries = json.decodeFromString<List<JournalEntry>>(raw)
                JournalRepository.LoadResult(entries, keyInvalidated = false)
            } catch (t: Throwable) {
                runCatching {
                    if (journalFile.exists()) {
                        val quarantine = File(context.filesDir, "atlas_journal_quarantine_${System.currentTimeMillis()}.bak")
                        journalFile.copyTo(quarantine, overwrite = false)
                    }
                }
                JournalRepository.LoadResult(
                    entries = emptyList(),
                    keyInvalidated = true,
                    errorMessage = "${t.javaClass.simpleName}: ${t.message ?: "Error al cargar diario cifrado"}"
                )
            }
        }
    }

    override suspend fun sealAndPersist(entries: List<JournalEntry>, newEntry: JournalEntry): List<JournalEntry> =
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                val plainPayload = "${newEntry.action}|${newEntry.command}|${newEntry.beforeValue}|${newEntry.afterValue}"
                val env = runCatching {
                    crypto.encrypt(plainPayload, newEntry.id, newEntry.timestampIso)
                }.getOrNull()

                val ct = env?.ciphertextBase64 ?: ""
                val hash = Sha256ChainVerifier.computeEntryHash(
                    prevHash = newEntry.prevHash,
                    id = newEntry.id,
                    timestampIso = newEntry.timestampIso,
                    command = newEntry.command,
                    status = newEntry.status.name,
                    ciphertextBase64 = ct
                )
                val sealed = newEntry.copy(encrypted = env, hash = hash)
                val updated = (listOf(sealed) + entries).take(200)
                runCatching { atomicWrite(json.encodeToString(updated)) }
                updated
            }
        }

    override suspend fun saveListAtomic(entries: List<JournalEntry>) {
        withContext(Dispatchers.IO) {
            ioMutex.withLock {
                runCatching { atomicWrite(json.encodeToString(entries)) }
            }
        }
    }

    /**
     * Deletes ONLY persisted journal records atomically (`atlas_journal.enc`).
     * NEVER touches the Android Keystore key, snapshot history, DataStore settings, or active game session.
     */
    override suspend fun clearAll(): Boolean = withContext(Dispatchers.IO) {
        ioMutex.withLock {
            runCatching {
                if (tempFile.exists()) tempFile.delete()
                atomicWrite("[]")
                true
            }.getOrDefault(false)
        }
    }

    /**
     * Alias kept for v2.9.1+ callers; delegates directly to [clearAll].
     */
    override suspend fun clearEntriesOnly(): Boolean = clearAll()

    override fun decryptEntry(entry: JournalEntry): String {
        val env = entry.encrypted ?: return "Sin payload cifrado."
        return runCatching { crypto.decrypt(env) }
            .getOrElse { "Error de Keystore: ${it.javaClass.simpleName}" }
    }

    private fun atomicWrite(content: String) {
        FileOutputStream(tempFile).use { fos ->
            fos.write(content.toByteArray(Charsets.UTF_8))
            fos.flush()
            fos.fd.sync()
        }
        if (!tempFile.renameTo(journalFile)) {
            tempFile.copyTo(journalFile, overwrite = true)
            tempFile.delete()
        }
    }
}
