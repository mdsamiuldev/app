package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.localization.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "studio_sync_preferences"
)

class PreferencesStore(private val context: Context) {
    private val languageKey = stringPreferencesKey("app_language")

    val languageFlow: Flow<AppLanguage> = context.studioPrefsDataStore.data.map { prefs ->
        val raw = prefs[languageKey]
        AppLanguage.entries.firstOrNull { it.code == raw } ?: AppLanguage.BENGALI
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.studioPrefsDataStore.edit { prefs ->
            prefs[languageKey] = language.code
        }
    }
}
