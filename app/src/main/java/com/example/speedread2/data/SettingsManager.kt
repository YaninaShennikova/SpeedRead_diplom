package com.example.speedread2.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsManager(private val context: Context) {

    companion object {
        private val SELECTED_AVATAR_KEY = stringPreferencesKey("selected_avatar_key")
        private val SELECTED_THEME_ID_KEY = intPreferencesKey("selected_theme_id")
    }

    val selectedAvatarKey: Flow<String> = context.dataStore.data.map { 
        it[SELECTED_AVATAR_KEY] ?: "stickman_face" 
    }
    
    val selectedThemeId: Flow<Int> = context.dataStore.data.map { 
        it[SELECTED_THEME_ID_KEY] ?: 1 // Default theme ID
    }

    suspend fun setSelectedTheme(id: Int) {
        context.dataStore.edit { settings ->
            settings[SELECTED_THEME_ID_KEY] = id
        }
    }

    suspend fun setSelectedAvatar(avatarKey: String) {
        context.dataStore.edit { settings ->
            settings[SELECTED_AVATAR_KEY] = avatarKey
        }
    }
}
