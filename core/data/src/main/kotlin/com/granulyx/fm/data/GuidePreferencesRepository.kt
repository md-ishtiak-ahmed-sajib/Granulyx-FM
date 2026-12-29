package com.granulyx.fm.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** Deliberately separate from scientific profiles and the debug preference store. */
interface GuidePreferences {
    suspend fun invitationHandled(): Boolean
    suspend fun setInvitationHandled(handled: Boolean)
}

enum class ScreenTourKind { SETTINGS, CAPTURE }
interface ScreenTourPreferences {
    suspend fun screenTourHandled(kind: ScreenTourKind): Boolean
    suspend fun setScreenTourHandled(kind: ScreenTourKind, handled: Boolean)
}

private val Context.guidePreferences by preferencesDataStore("user_guide")

class GuidePreferencesRepository(context: Context) : GuidePreferences, ScreenTourPreferences {
    private val context = context.applicationContext
    private val handledKey = booleanPreferencesKey("invitation_handled")
    override suspend fun invitationHandled(): Boolean = context.guidePreferences.data.first()[handledKey] ?: false
    override suspend fun setInvitationHandled(handled: Boolean) {
        context.guidePreferences.edit { it[handledKey] = handled }
    }
    private fun screenKey(kind: ScreenTourKind) = booleanPreferencesKey("${kind.name.lowercase()}_screen_tour_v1_handled")
    override suspend fun screenTourHandled(kind: ScreenTourKind): Boolean = context.guidePreferences.data.first()[screenKey(kind)] ?: false
    override suspend fun setScreenTourHandled(kind: ScreenTourKind, handled: Boolean) {
        context.guidePreferences.edit { it[screenKey(kind)] = handled }
    }
}
