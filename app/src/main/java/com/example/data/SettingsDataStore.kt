package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gameSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "neon_orbit_settings"
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val RELATIVE_CONTROL = booleanPreferencesKey("relative_control")
    }

    val settings: Flow<GameSettings> = context.applicationContext.gameSettingsDataStore.data
        .map { prefs ->
            GameSettings(
                soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
                relativeControl = prefs[Keys.RELATIVE_CONTROL] ?: true
            )
        }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.applicationContext.gameSettingsDataStore.edit { prefs ->
            prefs[Keys.SOUND_ENABLED] = enabled
        }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.applicationContext.gameSettingsDataStore.edit { prefs ->
            prefs[Keys.HAPTICS_ENABLED] = enabled
        }
    }

    suspend fun setRelativeControl(relative: Boolean) {
        context.applicationContext.gameSettingsDataStore.edit { prefs ->
            prefs[Keys.RELATIVE_CONTROL] = relative
        }
    }
}
