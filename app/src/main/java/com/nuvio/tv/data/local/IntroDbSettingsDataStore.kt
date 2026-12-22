package com.nuvio.tv.data.local

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.nuvio.tv.core.profile.ProfileManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class IntroDbSettingsDataStore @Inject constructor(
    private val factory: ProfileDataStoreFactory,
    private val profileManager: ProfileManager
) {
    companion object {
        private const val FEATURE = "introdb_settings"
    }

    private fun store() = factory.get(profileManager.activeProfileId.value, FEATURE)

    private val submitEnabledKey = booleanPreferencesKey("introdb_submit_enabled")
    private val apiKeyKey = stringPreferencesKey("introdb_api_key")

    val submitEnabled: Flow<Boolean> = profileManager.activeProfileId.flatMapLatest { pid ->
        factory.get(pid, FEATURE).data.map { it[submitEnabledKey] ?: false }
    }

    val apiKey: Flow<String> = profileManager.activeProfileId.flatMapLatest { pid ->
        factory.get(pid, FEATURE).data.map { it[apiKeyKey] ?: "" }
    }

    suspend fun setSubmitEnabled(enabled: Boolean) {
        store().edit { it[submitEnabledKey] = enabled }
    }

    suspend fun setApiKey(apiKey: String) {
        store().edit { it[apiKeyKey] = apiKey.trim() }
    }
}
