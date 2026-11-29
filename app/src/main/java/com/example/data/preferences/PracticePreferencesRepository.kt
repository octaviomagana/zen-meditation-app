package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.practiceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "zazen_practice_prefs"
)

data class PracticePreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val defaultSettleInSeconds: Int = 10,
    val keepScreenAwake: Boolean = false,
    val selectedPresetId: Long = 0L
)

class PracticePreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val DEFAULT_SETTLE_SECONDS = intPreferencesKey("default_settle_seconds")
        val KEEP_SCREEN_AWAKE = booleanPreferencesKey("keep_screen_awake")
        val SELECTED_PRESET_ID = longPreferencesKey("selected_preset_id")
    }

    val preferencesFlow: Flow<PracticePreferences> = context.practiceDataStore.data.map { prefs ->
        PracticePreferences(
            themePreference = ThemePreference.fromId(prefs[Keys.THEME]),
            defaultSettleInSeconds = prefs[Keys.DEFAULT_SETTLE_SECONDS] ?: 10,
            keepScreenAwake = prefs[Keys.KEEP_SCREEN_AWAKE] ?: false,
            selectedPresetId = prefs[Keys.SELECTED_PRESET_ID] ?: 0L
        )
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.practiceDataStore.edit { it[Keys.THEME] = theme.id }
    }

    suspend fun setDefaultSettleInSeconds(seconds: Int) {
        context.practiceDataStore.edit { it[Keys.DEFAULT_SETTLE_SECONDS] = seconds }
    }

    suspend fun setKeepScreenAwake(keepAwake: Boolean) {
        context.practiceDataStore.edit { it[Keys.KEEP_SCREEN_AWAKE] = keepAwake }
    }

    suspend fun setSelectedPresetId(presetId: Long) {
        context.practiceDataStore.edit { it[Keys.SELECTED_PRESET_ID] = presetId }
    }
}
