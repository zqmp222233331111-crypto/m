package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.localKeysDataStore: DataStore<Preferences> by preferencesDataStore(name = "lia_local_keys")

data class LocalApiKeys(
    val geminiKey: String = "",
    val groqKeys: String = "",
    val elevenLabsKey: String = "",
    val secretStudioUnlocked: Boolean = false,
    val permissionsSetupCompleted: Boolean = false,
    val isLoaded: Boolean = false
)

class LocalKeysStore(context: Context) {
    private val dataStore = context.applicationContext.localKeysDataStore

    private object Keys {
        val GEMINI_KEY = stringPreferencesKey("gemini_key")
        val GROQ_KEYS = stringPreferencesKey("groq_keys")
        val ELEVEN_LABS_KEY = stringPreferencesKey("eleven_labs_key")
        val SECRET_UNLOCKED = booleanPreferencesKey("secret_studio_unlocked")
        val PERMISSIONS_SETUP_COMPLETED = booleanPreferencesKey("permissions_setup_completed")
    }

    val localKeysFlow: Flow<LocalApiKeys> = dataStore.data.map { prefs ->
        LocalApiKeys(
            geminiKey = prefs[Keys.GEMINI_KEY].orEmpty(),
            groqKeys = prefs[Keys.GROQ_KEYS].orEmpty(),
            elevenLabsKey = prefs[Keys.ELEVEN_LABS_KEY].orEmpty(),
            secretStudioUnlocked = prefs[Keys.SECRET_UNLOCKED] ?: false,
            permissionsSetupCompleted = prefs[Keys.PERMISSIONS_SETUP_COMPLETED] ?: false,
            isLoaded = true
        )
    }

    suspend fun saveGeminiKey(key: String) {
        dataStore.edit { it[Keys.GEMINI_KEY] = key.trim() }
    }

    suspend fun saveGroqKeys(keys: String) {
        dataStore.edit { it[Keys.GROQ_KEYS] = keys.trim() }
    }

    suspend fun saveElevenLabsKey(key: String) {
        dataStore.edit { it[Keys.ELEVEN_LABS_KEY] = key.trim() }
    }

    suspend fun setSecretStudioUnlocked(unlocked: Boolean) {
        dataStore.edit { it[Keys.SECRET_UNLOCKED] = unlocked }
    }

    suspend fun setPermissionsSetupCompleted(completed: Boolean) {
        dataStore.edit { it[Keys.PERMISSIONS_SETUP_COMPLETED] = completed }
    }
}
