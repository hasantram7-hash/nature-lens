package com.example.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.natureLensDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "naturelens_preferences"
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val onboardingCompleted: Boolean = false,
    val onlineEnrichmentEnabled: Boolean = false // Off by default for strict offline-first privacy
)

class PreferencesRepository(private val context: Context) {
    val preferences: Flow<AppPreferences> = context.natureLensDataStore.data.map { prefs ->
        AppPreferences(
            themeMode = ThemeMode.fromKey(prefs[KEY_THEME_MODE]),
            onboardingCompleted = prefs[KEY_ONBOARDING_DONE] ?: false,
            onlineEnrichmentEnabled = prefs[KEY_ONLINE_ENRICHMENT] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.natureLensDataStore.edit { it[KEY_THEME_MODE] = mode.storageKey }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.natureLensDataStore.edit { it[KEY_ONBOARDING_DONE] = completed }
    }

    suspend fun setOnlineEnrichmentEnabled(enabled: Boolean) {
        context.natureLensDataStore.edit { it[KEY_ONLINE_ENRICHMENT] = enabled }
    }

    suspend fun resetAll() {
        context.natureLensDataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        private val KEY_ONLINE_ENRICHMENT = booleanPreferencesKey("online_enrichment_enabled")
    }
}
