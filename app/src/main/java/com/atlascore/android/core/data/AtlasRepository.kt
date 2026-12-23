package com.atlascore.android.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.atlascore.android.core.model.AtlasDefaults
import com.atlascore.android.core.model.AtlasPersistedState
import com.atlascore.android.core.security.AllowlistExecutor
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.atlasDataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_core_store_v2")

/**
 * Single source of truth persistence layer backed by Jetpack DataStore.
 * Hardened against corrupted JSON, I/O errors, and stale allowlist schemas.
 */
class AtlasRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val stateKey = stringPreferencesKey("persisted_state_json")
    private val allowlistExecutor = AllowlistExecutor()

    private fun migrate(state: AtlasPersistedState): AtlasPersistedState {
        val mergedAllowlist = allowlistExecutor.mergeFactoryRules(
            existing = state.allowlist,
            factory = AtlasDefaults.factoryAllowlist
        )
        val mergedBlacklist = if (state.blacklist.isEmpty()) {
            AtlasDefaults.factoryBlacklist
        } else {
            val existingIds = state.blacklist.map { it.id }.toSet()
            state.blacklist + AtlasDefaults.factoryBlacklist.filter { it.id !in existingIds }
        }
        val migrated = state.copy(
            allowlist = mergedAllowlist,
            blacklist = mergedBlacklist
        )
        return when {
            migrated.schemaVersion < 26 -> migrated.copy(
                schemaVersion = 27,
                themePreset = com.atlascore.android.core.model.ThemePreset.CARBON,
                darkModeOverride = true
            )
            migrated.schemaVersion < 27 -> migrated.copy(schemaVersion = 27)
            else -> migrated
        }
    }

    val stateFlow: Flow<AtlasPersistedState> = context.atlasDataStore.data
        .catch {
            emit(androidx.datastore.preferences.core.emptyPreferences())
        }
        .map { prefs ->
            val raw = prefs[stateKey] ?: return@map migrate(AtlasPersistedState())
            val decoded = runCatching { json.decodeFromString<AtlasPersistedState>(raw) }
                .getOrElse { AtlasPersistedState() }
            migrate(decoded)
        }

    suspend fun save(state: AtlasPersistedState): Result<Unit> = runCatching {
        val migrated = migrate(state)
        context.atlasDataStore.edit { prefs ->
            prefs[stateKey] = json.encodeToString(migrated)
        }
    }

    suspend fun update(transform: (AtlasPersistedState) -> AtlasPersistedState): Result<Unit> = runCatching {
        context.atlasDataStore.edit { prefs ->
            val current = prefs[stateKey]?.let {
                runCatching { json.decodeFromString<AtlasPersistedState>(it) }
                    .getOrElse { AtlasPersistedState() }
            } ?: AtlasPersistedState()
            val updated = migrate(transform(migrate(current)))
            prefs[stateKey] = json.encodeToString(updated)
        }
    }
}
