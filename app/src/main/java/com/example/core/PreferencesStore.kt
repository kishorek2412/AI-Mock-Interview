package com.example.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "preppulse_prefs")

data class LocalUiSettings(
    val autoReadQuestions: Boolean = true,
    val questionTimerSeconds: Int = 120
)

class PreferencesStore(private val context: Context) {
    private object Keys {
        val AUTO_READ = booleanPreferencesKey("auto_read_questions")
        val TIMER_SECONDS = intPreferencesKey("question_timer_seconds")
    }

    val settingsFlow: Flow<LocalUiSettings> = context.dataStore.data.map { prefs ->
        LocalUiSettings(
            autoReadQuestions = prefs[Keys.AUTO_READ] ?: true,
            questionTimerSeconds = prefs[Keys.TIMER_SECONDS] ?: 120
        )
    }

    suspend fun setAutoReadQuestions(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_READ] = enabled }
    }

    suspend fun setQuestionTimerSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.TIMER_SECONDS] = seconds.coerceIn(60, 300) }
    }
}
