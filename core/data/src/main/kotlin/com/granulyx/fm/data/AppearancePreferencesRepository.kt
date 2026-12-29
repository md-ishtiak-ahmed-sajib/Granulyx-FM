package com.granulyx.fm.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemePreference { SYSTEM, LIGHT, DARK }
data class AppearancePreferences(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false
)
private val Context.appearanceStore by preferencesDataStore("appearance")

/** Presentation preferences never modify scientific profiles or report snapshots. */
class AppearancePreferencesRepository(context: Context) {
    private val context = context.applicationContext
    private val themeKey = stringPreferencesKey("theme")
    private val motionKey = booleanPreferencesKey("reduce_motion")
    private val transparencyKey = booleanPreferencesKey("reduce_transparency")
    val preferences: Flow<AppearancePreferences> = context.appearanceStore.data.map { values ->
        AppearancePreferences(
            ThemePreference.entries.firstOrNull { it.name == values[themeKey] } ?: ThemePreference.SYSTEM,
            values[motionKey] ?: false, values[transparencyKey] ?: false
        )
    }
    suspend fun save(value: AppearancePreferences) {
        context.appearanceStore.edit {
            it[themeKey] = value.theme.name
            it[motionKey] = value.reduceMotion
            it[transparencyKey] = value.reduceTransparency
        }
    }
    suspend fun theme(value: ThemePreference) { context.appearanceStore.edit { it[themeKey] = value.name } }
    suspend fun motion(value: Boolean) { context.appearanceStore.edit { it[motionKey] = value } }
    suspend fun transparency(value: Boolean) { context.appearanceStore.edit { it[transparencyKey] = value } }
}
