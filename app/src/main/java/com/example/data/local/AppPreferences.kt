package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dhiigHelDataStore: DataStore<Preferences> by preferencesDataStore(name = "dhiig_hel_prefs")

class AppPreferences(private val context: Context) {
    private val keyLanguage = stringPreferencesKey("language_code")
    private val keyDarkMode = booleanPreferencesKey("dark_mode")

    val languageFlow: Flow<AppLanguage> = context.dhiigHelDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[keyLanguage] ?: AppLanguage.SOMALI.code)
    }

    val darkModeFlow: Flow<Boolean> = context.dhiigHelDataStore.data.map { prefs ->
        prefs[keyDarkMode] ?: false
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dhiigHelDataStore.edit { prefs ->
            prefs[keyLanguage] = language.code
        }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dhiigHelDataStore.edit { prefs ->
            prefs[keyDarkMode] = enabled
        }
    }
}
