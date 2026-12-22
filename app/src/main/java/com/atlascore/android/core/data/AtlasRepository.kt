package com.atlascore.android.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.atlascore.android.core.model.AtlasPersistedState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.atlasDataStore: DataStore<Preferences> by preferencesDataStore(name = "atlas_core_store_v2")

/**
 * Single source of truth persistence layer backed by Jetpack DataStore.
 * Every control persists in the same gesture and survives kill/reopen, reboot, and updates.
 */
class AtlasRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val stateKey = stringPreferencesKey("persisted_state_json")

    val stateFlow: Flow<AtlasPersistedState> = context.atlasDataStore.data.map { prefs ->
        val raw = prefs[stateKey] ?: return@map AtlasPersistedState()
        try {
            json.decodeFromString<AtlasPersistedState>(raw)
        } catch (_: Exception) {
            AtlasPersistedState()
        }
    }

    suspend fun save(state: AtlasPersistedState) {
        context.atlasDataStore.edit { prefs ->
            prefs[stateKey] = json.encodeToString(state)
        }
    }

    suspend fun update(transform: (AtlasPersistedState) -> AtlasPersistedState) {
        context.atlasDataStore.edit { prefs ->
            val current = prefs[stateKey]?.let {
                try {
                    json.decodeFromString<AtlasPersistedState>(it)
                } catch (_: Exception) {
                    AtlasPersistedState()
                }
            } ?: AtlasPersistedState()
            prefs[stateKey] = json.encodeToString(transform(current))
        }
    }
}
