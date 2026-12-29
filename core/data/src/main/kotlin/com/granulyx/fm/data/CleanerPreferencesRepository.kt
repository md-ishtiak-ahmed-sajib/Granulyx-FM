package com.granulyx.fm.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.cleanerPreferences by preferencesDataStore("storage_cleaner")
class CleanerPreferencesRepository(private val context: Context) {
    private val folder = stringPreferencesKey("backup_folder")
    suspend fun folder(): String? = context.cleanerPreferences.data.first()[folder]
    suspend fun setFolder(uri: String?) { context.cleanerPreferences.edit { if(uri == null) it.remove(folder) else it[folder] = uri } }
}
