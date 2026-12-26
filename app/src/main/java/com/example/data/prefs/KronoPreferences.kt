package com.example.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.kronoDataStore by preferencesDataStore(name = "kronofiles_v4_prefs")

data class KronoPrefsState(
    val isDarkTheme: Boolean = false,
    val allowHeavyAnimations: Boolean = true,
    val wifiOnlyDrive: Boolean = true,
    val languageCode: String = "en",
    val recentSearches: List<String> = emptyList()
)

class KronoPreferences(private val context: Context) {
    private object Keys {
        val IS_DARK = booleanPreferencesKey("is_dark_theme")
        val HEAVY_ANIM = booleanPreferencesKey("allow_heavy_animations")
        val WIFI_ONLY_DRIVE = booleanPreferencesKey("wifi_only_drive")
        val LANG_CODE = stringPreferencesKey("language_code")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches_csv")
    }

    val prefsFlow: Flow<KronoPrefsState> = context.kronoDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_SEARCHES].orEmpty()
        val recent = if (raw.isBlank()) emptyList() else raw.split("\n").filter { it.isNotBlank() }
        KronoPrefsState(
            isDarkTheme = prefs[Keys.IS_DARK] ?: false,
            allowHeavyAnimations = prefs[Keys.HEAVY_ANIM] ?: true,
            wifiOnlyDrive = prefs[Keys.WIFI_ONLY_DRIVE] ?: true,
            languageCode = prefs[Keys.LANG_CODE] ?: "en",
            recentSearches = recent
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.kronoDataStore.edit { it[Keys.IS_DARK] = enabled }
    }

    suspend fun setHeavyAnimations(enabled: Boolean) {
        context.kronoDataStore.edit { it[Keys.HEAVY_ANIM] = enabled }
    }

    suspend fun setWifiOnlyDrive(enabled: Boolean) {
        context.kronoDataStore.edit { it[Keys.WIFI_ONLY_DRIVE] = enabled }
    }

    suspend fun setLanguageCode(code: String) {
        context.kronoDataStore.edit { it[Keys.LANG_CODE] = code }
    }

    suspend fun addRecentSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        context.kronoDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES].orEmpty()
                .split("\n")
                .filter { it.isNotBlank() && !it.equals(trimmed, ignoreCase = true) }
            val updated = (listOf(trimmed) + current).take(10)
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("\n")
        }
    }

    suspend fun removeRecentSearch(query: String) {
        context.kronoDataStore.edit { prefs ->
            val updated = prefs[Keys.RECENT_SEARCHES].orEmpty()
                .split("\n")
                .filter { it.isNotBlank() && it != query }
            prefs[Keys.RECENT_SEARCHES] = updated.joinToString("\n")
        }
    }

    suspend fun clearRecentSearches() {
        context.kronoDataStore.edit { it.remove(Keys.RECENT_SEARCHES) }
    }
}
