package com.atlascore.android.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.atlascore.android.core.model.AtlasPersistedState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.atlasDataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_core_store_v2")

/**
 * Single source of truth persistence layer backed by Jetpack DataStore.
 * Hardened against corrupted JSON or I/O errors so startup never crashes.
 */
class AtlasRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }
    private val stateKey = stringPreferencesKey("persisted_state_json")

    val stateFlow: Flow<AtlasPersistedState> = context.atlasDataStore.data
        .catch {
            emit(androidx.datastore.preferences.core.emptyPreferences())
        }
        .map { prefs ->
            val raw = prefs[stateKey] ?: return@map AtlasPersistedState()
            runCatching { json.decodeFromString<AtlasPersistedState>(raw) }
                .getOrElse { AtlasPersistedState() }
        }

    suspend fun save(state: AtlasPersistedState): Result<Unit> = runCatching {
        context.atlasDataStore.edit { prefs ->
            prefs[stateKey] = json.encodeToString(state)
        }
    }

    suspend fun update(transform: (AtlasPersistedState) -> AtlasPersistedState): Result<Unit> = runCatching {
        context.atlasDataStore.edit { prefs ->
            val current = prefs[stateKey]?.let {
                runCatching { json.decodeFromString<AtlasPersistedState>(it) }
                    .getOrElse { AtlasPersistedState() }
            } ?: AtlasPersistedState()
            prefs[stateKey] = json.encodeToString(transform(current))
        }
    }
}
