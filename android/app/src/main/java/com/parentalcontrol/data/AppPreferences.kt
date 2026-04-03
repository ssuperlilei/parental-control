package com.parentalcontrol.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_prefs")

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

    companion object {
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        private val KEY_DEVICE_SECRET = stringPreferencesKey("device_secret")
        private val KEY_SERVER_URL = stringPreferencesKey("server_url")
        private val KEY_UPLOAD_INTERVAL_SECONDS = intPreferencesKey("upload_interval_seconds")
        private val KEY_SCREENSHOT_INTERVAL_SECONDS = intPreferencesKey("screenshot_interval_seconds")
        private val KEY_IS_MONITOR_ENABLED = booleanPreferencesKey("is_monitor_enabled")
        private val KEY_BLOCKLIST = stringPreferencesKey("blocklist")

        const val DEFAULT_UPLOAD_INTERVAL_SECONDS = 30
        const val DEFAULT_SCREENSHOT_INTERVAL_SECONDS = 60
        const val DEFAULT_SERVER_URL = "http://192.168.110.5:3000"
        const val DEFAULT_BLOCKLIST = "[]"
    }

    val deviceId: Flow<String> = dataStore.data.map { it[KEY_DEVICE_ID] ?: "" }

    val deviceSecret: Flow<String> = dataStore.data.map { it[KEY_DEVICE_SECRET] ?: "" }

    val serverUrl: Flow<String> = dataStore.data.map {
        it[KEY_SERVER_URL] ?: DEFAULT_SERVER_URL
    }

    val uploadIntervalSeconds: Flow<Int> = dataStore.data.map {
        it[KEY_UPLOAD_INTERVAL_SECONDS] ?: DEFAULT_UPLOAD_INTERVAL_SECONDS
    }

    val screenshotIntervalSeconds: Flow<Int> = dataStore.data.map {
        it[KEY_SCREENSHOT_INTERVAL_SECONDS] ?: DEFAULT_SCREENSHOT_INTERVAL_SECONDS
    }

    val isMonitorEnabled: Flow<Boolean> = dataStore.data.map {
        it[KEY_IS_MONITOR_ENABLED] ?: false
    }

    val blocklist: Flow<String> = dataStore.data.map {
        it[KEY_BLOCKLIST] ?: DEFAULT_BLOCKLIST
    }

    suspend fun setDeviceId(value: String) {
        dataStore.edit { it[KEY_DEVICE_ID] = value }
    }

    suspend fun setDeviceSecret(value: String) {
        dataStore.edit { it[KEY_DEVICE_SECRET] = value }
    }

    suspend fun setServerUrl(value: String) {
        dataStore.edit { it[KEY_SERVER_URL] = value }
    }

    suspend fun setUploadIntervalSeconds(value: Int) {
        dataStore.edit { it[KEY_UPLOAD_INTERVAL_SECONDS] = value }
    }

    suspend fun setScreenshotIntervalSeconds(value: Int) {
        dataStore.edit { it[KEY_SCREENSHOT_INTERVAL_SECONDS] = value }
    }

    suspend fun setMonitorEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_IS_MONITOR_ENABLED] = enabled }
    }

    suspend fun setBlocklist(json: String) {
        dataStore.edit { it[KEY_BLOCKLIST] = json }
    }
}
