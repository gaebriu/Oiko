package com.gaebriu.oiko.data

import android.app.LocaleManager
import android.app.UiModeManager
import android.content.Context
import android.os.LocaleList
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class Settings(val theme: ThemeMode, val lockEnabled: Boolean)

private val Context.dataStore by preferencesDataStore("settings")

class SettingsStore(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val themeIsOursKey = booleanPreferencesKey("theme_is_ours")
    private val lockKey = booleanPreferencesKey("lock")

    val settings: Flow<Settings> = context.dataStore.data.map { prefs ->
        Settings(
            theme = prefs[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
            lockEnabled = prefs[lockKey] ?: false,
        )
    }

    // Not UiModeManager.setApplicationNightMode: with it, Android forgets the app's language when the phone restarts.
    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[themeKey] = mode.name; it[themeIsOursKey] = true }

    /**
     * Version 0.6.0 did use it. This takes the theme back from Android, once, and leaves the language as it was:
     * Android only drops what it kept about the app while there is no language either.
     */
    suspend fun takeThemeBack() {
        val prefs = context.dataStore.data.first()
        if (themeKey !in prefs || themeIsOursKey in prefs) return
        val languages = context.getSystemService(LocaleManager::class.java)
        val chosen = languages.applicationLocales
        languages.applicationLocales = LocaleList.getEmptyLocaleList()
        context.getSystemService(UiModeManager::class.java).setApplicationNightMode(UiModeManager.MODE_NIGHT_AUTO)
        languages.applicationLocales = chosen
        context.dataStore.edit { it[themeIsOursKey] = true }
    }

    suspend fun setLockEnabled(enabled: Boolean) = context.dataStore.edit { it[lockKey] = enabled }
}
