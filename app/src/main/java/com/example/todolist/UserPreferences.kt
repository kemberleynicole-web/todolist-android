package com.example.todolist

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "preferencias_usuario")

class UserPreferences(private val context: Context) {

    companion object {
        private val USER_SESSION_KEY = stringPreferencesKey("user_session")
        private val USER_ROLE_KEY = stringPreferencesKey("user_role")
        private val USER_NAME_KEY = stringPreferencesKey("user_name")
        private val APP_LANGUAGE_KEY = stringPreferencesKey("app_language")
        const val DEFAULT_LANGUAGE = "es"
    }

    suspend fun saveSession(email: String, name: String, role: String) {
        context.dataStore.edit { prefs ->
            prefs[USER_SESSION_KEY] = email
            prefs[USER_NAME_KEY] = name
            prefs[USER_ROLE_KEY] = role
        }
    }

    suspend fun clearSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(USER_SESSION_KEY)
            prefs.remove(USER_NAME_KEY)
            prefs.remove(USER_ROLE_KEY)
        }
    }

    suspend fun saveLanguage(languageCode: String) {
        context.dataStore.edit { prefs ->
            prefs[APP_LANGUAGE_KEY] = languageCode
        }
    }

    suspend fun resetDefaultPreferences() {
        context.dataStore.edit { prefs ->
            prefs[APP_LANGUAGE_KEY] = DEFAULT_LANGUAGE
        }
    }

    val sessionFlow: Flow<String?> = context.dataStore.data.map { it[USER_SESSION_KEY] }
    val languageFlow: Flow<String> = context.dataStore.data.map { it[APP_LANGUAGE_KEY] ?: DEFAULT_LANGUAGE }
}