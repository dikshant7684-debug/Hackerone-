package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "bountypulse_prefs")

data class MonitorPreferences(
    val pollIntervalMinutes: Long = 60L,
    val liveMonitorEnabled: Boolean = false,
    val liveIntervalSeconds: Long = 60L,
    val notifyNewCompanies: Boolean = true,
    val notifyBountyOnly: Boolean = false,
    val notifyWatchlistScope: Boolean = true,
    val notifyHacktivityHigh: Boolean = true,
    val lastSyncTimestamp: Long = 0L,
    val lastSyncSummary: String = "",
    val lastCommitSha: String = ""
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val POLL_INTERVAL_MINUTES = longPreferencesKey("poll_interval_minutes")
        val LIVE_MONITOR_ENABLED = booleanPreferencesKey("live_monitor_enabled")
        val LIVE_INTERVAL_SECONDS = longPreferencesKey("live_interval_seconds")
        val NOTIFY_NEW_COMPANIES = booleanPreferencesKey("notify_new_companies")
        val NOTIFY_BOUNTY_ONLY = booleanPreferencesKey("notify_bounty_only")
        val NOTIFY_WATCHLIST_SCOPE = booleanPreferencesKey("notify_watchlist_scope")
        val NOTIFY_HACKTIVITY_HIGH = booleanPreferencesKey("notify_hacktivity_high")
        val LAST_SYNC_TIMESTAMP = longPreferencesKey("last_sync_timestamp")
        val LAST_SYNC_SUMMARY = stringPreferencesKey("last_sync_summary")
        val LAST_COMMIT_SHA = stringPreferencesKey("last_commit_sha")
    }

    val preferencesFlow: Flow<MonitorPreferences> = context.dataStore.data.map { prefs ->
        MonitorPreferences(
            pollIntervalMinutes = prefs[Keys.POLL_INTERVAL_MINUTES] ?: 60L,
            liveMonitorEnabled = prefs[Keys.LIVE_MONITOR_ENABLED] ?: false,
            liveIntervalSeconds = prefs[Keys.LIVE_INTERVAL_SECONDS] ?: 60L,
            notifyNewCompanies = prefs[Keys.NOTIFY_NEW_COMPANIES] ?: true,
            notifyBountyOnly = prefs[Keys.NOTIFY_BOUNTY_ONLY] ?: false,
            notifyWatchlistScope = prefs[Keys.NOTIFY_WATCHLIST_SCOPE] ?: true,
            notifyHacktivityHigh = prefs[Keys.NOTIFY_HACKTIVITY_HIGH] ?: true,
            lastSyncTimestamp = prefs[Keys.LAST_SYNC_TIMESTAMP] ?: 0L,
            lastSyncSummary = prefs[Keys.LAST_SYNC_SUMMARY] ?: "",
            lastCommitSha = prefs[Keys.LAST_COMMIT_SHA] ?: ""
        )
    }

    suspend fun getSnapshot(): MonitorPreferences = preferencesFlow.first()

    suspend fun setPollInterval(minutes: Long) {
        context.dataStore.edit { it[Keys.POLL_INTERVAL_MINUTES] = minutes }
    }

    suspend fun setLiveMonitorEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LIVE_MONITOR_ENABLED] = enabled }
    }

    suspend fun setLiveIntervalSeconds(seconds: Long) {
        context.dataStore.edit { it[Keys.LIVE_INTERVAL_SECONDS] = seconds }
    }

    suspend fun setNotifyNewCompanies(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_NEW_COMPANIES] = enabled }
    }

    suspend fun setNotifyBountyOnly(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_BOUNTY_ONLY] = enabled }
    }

    suspend fun setNotifyWatchlistScope(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_WATCHLIST_SCOPE] = enabled }
    }

    suspend fun setNotifyHacktivityHigh(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFY_HACKTIVITY_HIGH] = enabled }
    }

    suspend fun updateSyncMetadata(timestamp: Long, summary: String, commitSha: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_TIMESTAMP] = timestamp
            prefs[Keys.LAST_SYNC_SUMMARY] = summary
            if (commitSha.isNotBlank()) {
                prefs[Keys.LAST_COMMIT_SHA] = commitSha
            }
        }
    }
}
