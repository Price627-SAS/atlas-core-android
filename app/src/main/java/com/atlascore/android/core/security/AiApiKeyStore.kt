package com.atlascore.android.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.atlascore.android.core.model.EncryptedEnvelope
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.Instant

private val Context.aiSecretsDataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_ai_secrets_v1")

/**
 * Isolated encrypted storage for user-supplied AI provider API keys.
 * Uses Android Keystore AES-256-GCM (`atlas_core_ai_key_aes256_v1`) in a dedicated DataStore
 * excluded from JSON backups, diagnostics, and journal exports.
 */
object AiApiKeyVaultHelper {
    fun maskApiKey(rawKey: String?): String {
        val clean = rawKey?.trim().orEmpty()
        if (clean.isEmpty()) return "Sin clave guardada"
        val tail = if (clean.length > 6) clean.takeLast(4) else ""
        return if (tail.isNotEmpty()) "•••• •••• $tail" else "••••••"
    }

    fun sanitizeInputKey(rawKey: String): String = rawKey.trim().replace("\n", "").replace("\r", "")
}

class AiApiKeyStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val crypto = KeystoreCrypto(
        keyAlias = "atlas_core_ai_key_aes256_v1",
        packageManager = context.packageManager
    )

    private fun prefKey(providerId: String) = stringPreferencesKey("enc_key_${providerId.lowercase()}")

    suspend fun saveKey(providerId: String, rawApiKey: String) {
        val clean = AiApiKeyVaultHelper.sanitizeInputKey(rawApiKey)
        if (clean.isEmpty()) {
            deleteKey(providerId)
            return
        }
        val now = Instant.now().toString()
        val envelope = crypto.encrypt(clean, "ai_key_$providerId", now)
        val encoded = json.encodeToString(envelope)
        context.aiSecretsDataStore.edit { prefs ->
            prefs[prefKey(providerId)] = encoded
        }
    }

    suspend fun loadKey(providerId: String): String? {
        val prefs = context.aiSecretsDataStore.data.first()
        val raw = prefs[prefKey(providerId)] ?: return null
        return runCatching {
            val envelope = json.decodeFromString<EncryptedEnvelope>(raw)
            crypto.decrypt(envelope).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun hasKey(providerId: String): Boolean = loadKey(providerId) != null

    suspend fun deleteKey(providerId: String) {
        context.aiSecretsDataStore.edit { prefs ->
            prefs.remove(prefKey(providerId))
        }
    }

    suspend fun clearAllKeys() {
        context.aiSecretsDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
