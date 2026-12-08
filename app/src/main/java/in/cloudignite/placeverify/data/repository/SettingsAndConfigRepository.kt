package `in`.cloudignite.placeverify.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import `in`.cloudignite.placeverify.R
import `in`.cloudignite.placeverify.data.ai.NoticePrompt
import `in`.cloudignite.placeverify.domain.model.ThemePreference
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore by preferencesDataStore(name = "placeverify_settings")

class SettingsRepository(context: Context) {
    private val appContext = context.applicationContext

    private val keyTheme = stringPreferencesKey("theme_preference")
    private val keyRecentSearches = stringPreferencesKey("recent_searches_json")
    private val keyNotifNudgeDismissed = booleanPreferencesKey("notif_nudge_dismissed")

    val themePreference: Flow<ThemePreference> = appContext.dataStore.data.map { prefs ->
        val raw = prefs[keyTheme]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    val recentSearches: Flow<List<String>> = appContext.dataStore.data.map { prefs ->
        val raw = prefs[keyRecentSearches] ?: return@map emptyList()
        try {
            Json.decodeFromString<List<String>>(raw)
        } catch (_: Exception) {
            emptyList()
        }
    }

    val isNotificationNudgeDismissed: Flow<Boolean> = appContext.dataStore.data.map { prefs ->
        prefs[keyNotifNudgeDismissed] ?: false
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        appContext.dataStore.edit { prefs ->
            prefs[keyTheme] = preference.name
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().take(80)
        if (clean.length < 2) return
        appContext.dataStore.edit { prefs ->
            val current = try {
                prefs[keyRecentSearches]?.let { Json.decodeFromString<List<String>>(it) } ?: emptyList()
            } catch (_: Exception) {
                emptyList()
            }
            val updated = (listOf(clean) + current.filterNot { it.equals(clean, ignoreCase = true) }).take(8)
            prefs[keyRecentSearches] = Json.encodeToString(updated)
        }
    }

    suspend fun clearRecentSearches() {
        appContext.dataStore.edit { prefs ->
            prefs.remove(keyRecentSearches)
        }
    }

    suspend fun setNotificationNudgeDismissed(dismissed: Boolean) {
        appContext.dataStore.edit { prefs ->
            prefs[keyNotifNudgeDismissed] = dismissed
        }
    }
}

class RemoteConfigRepository {
    fun initAndFetchAsync() {
        try {
            val rc = Firebase.remoteConfig
            val configSettings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = 3600L
            }
            rc.setConfigSettingsAsync(configSettings)
            rc.setDefaultsAsync(R.xml.remote_config_defaults)
            rc.fetchAndActivate()
        } catch (_: Exception) {
        }
    }

    suspend fun fetchLatestConfig(): Boolean {
        return try {
            Firebase.remoteConfig.fetchAndActivate().await()
        } catch (_: Exception) {
            false
        }
    }

    fun getAiModelName(): String {
        return try {
            NoticePrompt.resolveFreeModelName(
                Firebase.remoteConfig.getString("ai_model_name")
            )
        } catch (_: Exception) {
            NoticePrompt.DEFAULT_AI_MODEL_NAME
        }
    }

    fun getMinSupportedVersionCode(): Int {
        return try {
            val v = Firebase.remoteConfig.getLong("min_supported_version_code").toInt()
            if (v > 0) v else 1
        } catch (_: Exception) {
            1
        }
    }
}
