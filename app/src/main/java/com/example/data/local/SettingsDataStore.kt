package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "matrix_app_settings")

enum class AutoBackupFrequency(val label: String) {
    OFF("Manual Only"),
    DAILY("Daily (24h)"),
    WEEKLY("Weekly (7d)")
}

data class AppPreferences(
    val serverBaseUrl: String = DEFAULT_SERVER_URL,
    val darkTheme: Boolean = true,
    val matrixAnimationEnabled: Boolean = true,
    val animationSpeed: Float = 1.0f,
    val animationBrightness: Float = 0.85f,
    val autoBackupFrequency: AutoBackupFrequency = AutoBackupFrequency.OFF,
    val autoSyncEnabled: Boolean = true,
    val lastSyncEpochMs: Long = 0L,
    val deviceId: String = ""
) {
    companion object {
        const val DEFAULT_SERVER_URL = "http://10.0.2.2:3000/"
    }
}

class SettingsDataStore(private val context: Context) {

    companion object {
        private val KEY_SERVER_URL = stringPreferencesKey("server_base_url")
        private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
        private val KEY_MATRIX_ENABLED = booleanPreferencesKey("matrix_animation_enabled")
        private val KEY_ANIM_SPEED = floatPreferencesKey("animation_speed")
        private val KEY_ANIM_BRIGHTNESS = floatPreferencesKey("animation_brightness")
        private val KEY_AUTO_BACKUP_FREQ = stringPreferencesKey("auto_backup_frequency")
        private val KEY_AUTO_SYNC = booleanPreferencesKey("auto_sync_enabled")
        private val KEY_LAST_SYNC = longPreferencesKey("last_sync_epoch_ms")
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")

        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().ifBlank { AppPreferences.DEFAULT_SERVER_URL }
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "https://$trimmed"
            }
            return if (withScheme.endsWith("/")) withScheme else "$withScheme/"
        }
    }

    val preferencesFlow: Flow<AppPreferences> = context.settingsDataStore.data.map { prefs ->
        val freq = runCatching {
            AutoBackupFrequency.valueOf(prefs[KEY_AUTO_BACKUP_FREQ] ?: AutoBackupFrequency.OFF.name)
        }.getOrDefault(AutoBackupFrequency.OFF)

        AppPreferences(
            serverBaseUrl = normalizeBaseUrl(prefs[KEY_SERVER_URL] ?: AppPreferences.DEFAULT_SERVER_URL),
            darkTheme = prefs[KEY_DARK_THEME] ?: true,
            matrixAnimationEnabled = prefs[KEY_MATRIX_ENABLED] ?: true,
            animationSpeed = (prefs[KEY_ANIM_SPEED] ?: 1.0f).coerceIn(0.3f, 2.5f),
            animationBrightness = (prefs[KEY_ANIM_BRIGHTNESS] ?: 0.85f).coerceIn(0.2f, 1.0f),
            autoBackupFrequency = freq,
            autoSyncEnabled = prefs[KEY_AUTO_SYNC] ?: true,
            lastSyncEpochMs = prefs[KEY_LAST_SYNC] ?: 0L,
            deviceId = prefs[KEY_DEVICE_ID].orEmpty()
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.settingsDataStore.data.first()[KEY_DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val generated = UUID.randomUUID().toString()
        context.settingsDataStore.edit { it[KEY_DEVICE_ID] = generated }
        return generated
    }

    suspend fun setServerBaseUrl(url: String) {
        val normalized = normalizeBaseUrl(url)
        context.settingsDataStore.edit { it[KEY_SERVER_URL] = normalized }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_DARK_THEME] = enabled }
    }

    suspend fun setMatrixAnimationEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_MATRIX_ENABLED] = enabled }
    }

    suspend fun setAnimationSpeed(speed: Float) {
        context.settingsDataStore.edit { it[KEY_ANIM_SPEED] = speed.coerceIn(0.3f, 2.5f) }
    }

    suspend fun setAnimationBrightness(brightness: Float) {
        context.settingsDataStore.edit { it[KEY_ANIM_BRIGHTNESS] = brightness.coerceIn(0.2f, 1.0f) }
    }

    suspend fun setAutoBackupFrequency(freq: AutoBackupFrequency) {
        context.settingsDataStore.edit { it[KEY_AUTO_BACKUP_FREQ] = freq.name }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_AUTO_SYNC] = enabled }
    }

    suspend fun updateLastSyncTime(epochMs: Long) {
        context.settingsDataStore.edit { it[KEY_LAST_SYNC] = epochMs }
    }

}
