package com.bikenav.storage

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.bikenav.core.RiderSettings
import com.bikenav.core.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "rider_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val muted = booleanPreferencesKey("muted")
        val avoidHighways = booleanPreferencesKey("avoid_highways")
        val avoidTolls = booleanPreferencesKey("avoid_tolls")
        val theme = stringPreferencesKey("theme")
        val keepAwake = booleanPreferencesKey("keep_awake")
    }

    val settings: Flow<RiderSettings> = context.settingsDataStore.data.map { preferences ->
        RiderSettings(
            muted = preferences[Keys.muted] ?: false,
            avoidHighways = preferences[Keys.avoidHighways] ?: false,
            avoidTolls = preferences[Keys.avoidTolls] ?: false,
            theme = preferences[Keys.theme]?.let(::runCatchingTheme) ?: ThemePreference.AUTO,
            keepAwake = preferences[Keys.keepAwake] ?: true,
        )
    }

    suspend fun setMuted(value: Boolean) = update(Keys.muted, value)
    suspend fun setAvoidHighways(value: Boolean) = update(Keys.avoidHighways, value)
    suspend fun setAvoidTolls(value: Boolean) = update(Keys.avoidTolls, value)
    suspend fun setKeepAwake(value: Boolean) = update(Keys.keepAwake, value)

    suspend fun setTheme(value: ThemePreference) {
        context.settingsDataStore.edit { it[Keys.theme] = value.name }
    }

    private suspend fun update(key: androidx.datastore.preferences.core.Preferences.Key<Boolean>, value: Boolean) {
        context.settingsDataStore.edit { it[key] = value }
    }

    private companion object {
        fun runCatchingTheme(value: String): ThemePreference = try {
            ThemePreference.valueOf(value)
        } catch (_: IllegalArgumentException) {
            ThemePreference.AUTO
        }
    }
}
