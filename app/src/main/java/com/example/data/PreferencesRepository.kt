package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.game.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.smallMagicDataStore: DataStore<Preferences> by preferencesDataStore(name = "small_magic_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val CINEMATIC_CASTS = booleanPreferencesKey("cinematic_casts")
        val LOOK_SENSITIVITY = floatPreferencesKey("look_sensitivity")
        val INVERT_Y = booleanPreferencesKey("invert_y")
        val DUEL_WINS = intPreferencesKey("duel_wins")
        val DUEL_MATCHES = intPreferencesKey("duel_matches")
    }

    val settingsFlow: Flow<UserSettings> = context.smallMagicDataStore.data.map { prefs ->
        UserSettings(
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            cinematicCastsEnabled = prefs[Keys.CINEMATIC_CASTS] ?: true,
            lookSensitivity = prefs[Keys.LOOK_SENSITIVITY] ?: 1.0f,
            invertY = prefs[Keys.INVERT_Y] ?: false,
            duelWins = prefs[Keys.DUEL_WINS] ?: 0,
            duelMatches = prefs[Keys.DUEL_MATCHES] ?: 0
        )
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.smallMagicDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.smallMagicDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setCinematicCastsEnabled(enabled: Boolean) {
        context.smallMagicDataStore.edit { it[Keys.CINEMATIC_CASTS] = enabled }
    }

    suspend fun setLookSensitivity(value: Float) {
        context.smallMagicDataStore.edit { it[Keys.LOOK_SENSITIVITY] = value.coerceIn(0.4f, 2.2f) }
    }

    suspend fun setInvertY(invert: Boolean) {
        context.smallMagicDataStore.edit { it[Keys.INVERT_Y] = invert }
    }

    suspend fun recordDuelResult(playerWon: Boolean) {
        context.smallMagicDataStore.edit { prefs ->
            prefs[Keys.DUEL_MATCHES] = (prefs[Keys.DUEL_MATCHES] ?: 0) + 1
            if (playerWon) {
                prefs[Keys.DUEL_WINS] = (prefs[Keys.DUEL_WINS] ?: 0) + 1
            }
        }
    }
}
