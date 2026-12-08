package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BountyPulseApplication
import com.example.data.local.HacktivityEntity
import com.example.data.local.MonitorPreferences
import com.example.data.local.NotificationAlertEntity
import com.example.data.local.ProgramEntity
import com.example.data.remote.ScopeAssetDto
import com.example.notifications.NotificationHelper
import com.example.sync.LiveAlertBanner
import com.example.sync.RealTimeRadarService
import com.example.sync.RealTimeStatus
import com.example.sync.RealTimeStatusHolder
import com.example.worker.HackerOneSyncWorker
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class ProgramFilter {
    NEW_LAUNCHES,
    BOUNTY_ONLY,
    WATCHLIST,
    ALL
}

enum class AlertFilter {
    ALL,
    NEW_COMPANY,
    SCOPE_UPDATE,
    HACKTIVITY
}

sealed interface SyncUiState {
    data object Idle : SyncUiState
    data object Syncing : SyncUiState
    data class Success(val message: String, val warning: String? = null) : SyncUiState
    data class Error(val message: String) : SyncUiState
}

class BountyPulseViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as BountyPulseApplication
    private val repository = app.repository
    private val prefsRepo = app.preferencesRepository

    private val _syncState = MutableStateFlow<SyncUiState>(SyncUiState.Idle)
    val syncState: StateFlow<SyncUiState> = _syncState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _programFilter = MutableStateFlow(ProgramFilter.NEW_LAUNCHES)
    val programFilter: StateFlow<ProgramFilter> = _programFilter.asStateFlow()

    private val _alertFilter = MutableStateFlow(AlertFilter.ALL)
    val alertFilter: StateFlow<AlertFilter> = _alertFilter.asStateFlow()

    private val _hacktivitySeverity = MutableStateFlow("ALL")
    val hacktivitySeverity: StateFlow<String> = _hacktivitySeverity.asStateFlow()

    private val _countdownSeconds = MutableStateFlow(0L)
    val countdownSeconds: StateFlow<Long> = _countdownSeconds.asStateFlow()

    private val _testNotificationMessage = MutableStateFlow<String?>(null)
    val testNotificationMessage: StateFlow<String?> = _testNotificationMessage.asStateFlow()

    val realTimeStatus: StateFlow<RealTimeStatus> = RealTimeStatusHolder.status

    val allPrograms: StateFlow<List<ProgramEntity>> = repository.programsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredPrograms: StateFlow<List<ProgramEntity>> = combine(
        repository.programsFlow,
        _searchQuery,
        _programFilter
    ) { programs, query, filter ->
        val trimmed = query.trim().lowercase()
        val byFilter = when (filter) {
            ProgramFilter.NEW_LAUNCHES -> {
                val newItems = programs.filter { it.isNew }
                newItems.ifEmpty { programs.take(40) }
            }
            ProgramFilter.BOUNTY_ONLY -> programs.filter { it.offersBounties }
            ProgramFilter.WATCHLIST -> programs.filter { it.isWatchlisted }
            ProgramFilter.ALL -> programs
        }
        if (trimmed.isEmpty()) {
            byFilter
        } else {
            byFilter.filter { p ->
                p.name.lowercase().contains(trimmed) ||
                    p.handle.lowercase().contains(trimmed) ||
                    p.inScopeJson.lowercase().contains(trimmed)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val filteredAlerts: StateFlow<List<NotificationAlertEntity>> = combine(
        repository.alertsFlow,
        _alertFilter
    ) { alerts, filter ->
        when (filter) {
            AlertFilter.ALL -> alerts
            AlertFilter.NEW_COMPANY -> alerts.filter { it.type == "NEW_COMPANY" }
            AlertFilter.SCOPE_UPDATE -> alerts.filter { it.type == "SCOPE_UPDATE" }
            AlertFilter.HACKTIVITY -> alerts.filter { it.type == "HACKTIVITY" }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val unreadAlertCount: StateFlow<Int> = repository.unreadAlertCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val filteredHacktivity: StateFlow<List<HacktivityEntity>> = combine(
        repository.hacktivityFlow,
        _hacktivitySeverity
    ) { items, severity ->
        if (severity == "ALL") items else items.filter { it.severityRating.equals(severity, ignoreCase = true) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<MonitorPreferences> = repository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonitorPreferences())

    init {
        startForegroundLiveLoop()
        startCountdownTicker()
    }

    private fun startForegroundLiveLoop() {
        viewModelScope.launch {
            val prefs = prefsRepo.getSnapshot()
            if (prefs.liveMonitorEnabled && !RealTimeStatusHolder.status.value.isServiceRunning) {
                runCatching {
                    RealTimeRadarService.start(app, prefs.liveIntervalSeconds)
                }
            }

            // Continuous in-app real-time polling loop when foreground service isn't already driving scans
            var firstPass = true
            while (isActive) {
                val currentPrefs = prefsRepo.getSnapshot()
                val intervalSec = currentPrefs.liveIntervalSeconds.coerceAtLeast(30L)
                if (!RealTimeStatusHolder.status.value.isServiceRunning) {
                    syncNow(lightweightCheck = !firstPass)
                    firstPass = false
                    RealTimeStatusHolder.update {
                        it.copy(
                            intervalSeconds = intervalSec,
                            nextScanAtMillis = System.currentTimeMillis() + intervalSec * 1000L
                        )
                    }
                }
                delay(intervalSec * 1000L)
            }
        }
    }

    private fun startCountdownTicker() {
        viewModelScope.launch {
            while (isActive) {
                val nextAt = RealTimeStatusHolder.status.value.nextScanAtMillis
                val remaining = if (nextAt > 0L) {
                    ((nextAt - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                } else {
                    0L
                }
                _countdownSeconds.value = remaining
                delay(1000L)
            }
        }
    }

    fun observeProgram(handle: String): Flow<ProgramEntity?> = repository.observeProgram(handle)

    fun parseScopes(json: String): List<ScopeAssetDto> = repository.parseScopes(json)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateProgramFilter(filter: ProgramFilter) {
        _programFilter.value = filter
    }

    fun updateAlertFilter(filter: AlertFilter) {
        _alertFilter.value = filter
    }

    fun updateHacktivitySeverity(severity: String) {
        _hacktivitySeverity.value = severity
    }

    fun dismissLiveBanner() {
        RealTimeStatusHolder.dismissBanner()
    }

    fun clearTestNotificationMessage() {
        _testNotificationMessage.value = null
    }

    fun toggleLiveMonitorService(enabled: Boolean) {
        viewModelScope.launch {
            val prefs = prefsRepo.getSnapshot()
            prefsRepo.setLiveMonitorEnabled(enabled)
            if (enabled) {
                runCatching {
                    RealTimeRadarService.start(app, prefs.liveIntervalSeconds)
                }.onFailure { err ->
                    _syncState.value = SyncUiState.Error(
                        err.localizedMessage ?: "Unable to start Live Radar service"
                    )
                }
            } else {
                RealTimeRadarService.stop(app)
            }
        }
    }

    fun setLiveIntervalSeconds(seconds: Long) {
        viewModelScope.launch {
            val safe = seconds.coerceAtLeast(30L)
            prefsRepo.setLiveIntervalSeconds(safe)
            RealTimeStatusHolder.update {
                it.copy(
                    intervalSeconds = safe,
                    nextScanAtMillis = System.currentTimeMillis() + safe * 1000L
                )
            }
            if (RealTimeStatusHolder.status.value.isServiceRunning) {
                RealTimeRadarService.start(app, safe)
            }
        }
    }

    fun sendTestNotification() {
        val sent = NotificationHelper.dispatchTestNotification(app)
        _testNotificationMessage.value = if (sent) {
            "Instant test notification sent!"
        } else {
            "Allow Android notification permission first to receive instant alerts."
        }
    }

    fun syncNow(lightweightCheck: Boolean = false) {
        if (_syncState.value is SyncUiState.Syncing) return
        viewModelScope.launch {
            _syncState.value = SyncUiState.Syncing
            RealTimeStatusHolder.update { it.copy(isScanningNow = true) }

            val result = repository.syncAll(
                fromBackground = false,
                lightweightCheck = lightweightCheck
            )
            val now = System.currentTimeMillis()
            val intervalSec = prefsRepo.getSnapshot().liveIntervalSeconds.coerceAtLeast(30L)

            _syncState.value = result.fold(
                onSuccess = { summary ->
                    if (summary.newAlertsToNotify.isNotEmpty()) {
                        NotificationHelper.dispatchAlerts(app, summary.newAlertsToNotify)
                        val top = summary.newAlertsToNotify.first()
                        RealTimeStatusHolder.update {
                            it.copy(
                                latestBanner = LiveAlertBanner(
                                    id = top.id,
                                    title = top.title,
                                    message = top.message,
                                    programHandle = top.programHandle
                                )
                            )
                        }
                    }
                    val msg = buildString {
                        append("Live • ${summary.totalPrograms} programs")
                        if (summary.newCompaniesDetected > 0) {
                            append(" • ${summary.newCompaniesDetected} new")
                        }
                    }
                    RealTimeStatusHolder.update {
                        it.copy(
                            isScanningNow = false,
                            lastLiveCheckMillis = now,
                            scansCompleted = it.scansCompleted + 1,
                            nextScanAtMillis = now + intervalSec * 1000L,
                            lastStatusLine = msg
                        )
                    }
                    SyncUiState.Success(msg, summary.hacktivityWarning)
                },
                onFailure = { error ->
                    RealTimeStatusHolder.update {
                        it.copy(
                            isScanningNow = false,
                            lastLiveCheckMillis = now,
                            lastStatusLine = "Offline — retrying automatically"
                        )
                    }
                    SyncUiState.Error(error.localizedMessage ?: "Network error while syncing HackerOne feeds")
                }
            )
        }
    }

    fun resetAndResync() {
        if (_syncState.value is SyncUiState.Syncing) return
        viewModelScope.launch {
            _syncState.value = SyncUiState.Syncing
            val result = repository.resetAndResync()
            _syncState.value = result.fold(
                onSuccess = { summary ->
                    SyncUiState.Success("Re-indexed ${summary.totalPrograms} programs", summary.hacktivityWarning)
                },
                onFailure = { error ->
                    SyncUiState.Error(error.localizedMessage ?: "Reset sync failed")
                }
            )
        }
    }

    fun toggleWatchlist(handle: String) {
        viewModelScope.launch {
            repository.toggleWatchlist(handle)
        }
    }

    fun markAlertRead(id: String) {
        viewModelScope.launch {
            repository.markAlertRead(id)
        }
    }

    fun markAllAlertsRead() {
        viewModelScope.launch {
            repository.markAllAlertsRead()
        }
    }

    fun clearAlerts() {
        viewModelScope.launch {
            repository.clearAlerts()
        }
    }

    fun setPollInterval(minutes: Long) {
        viewModelScope.launch {
            prefsRepo.setPollInterval(minutes)
            HackerOneSyncWorker.schedulePeriodicSync(app, minutes)
        }
    }

    fun setNotifyNewCompanies(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyNewCompanies(enabled) }
    }

    fun setNotifyBountyOnly(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyBountyOnly(enabled) }
    }

    fun setNotifyWatchlistScope(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyWatchlistScope(enabled) }
    }

    fun setNotifyHacktivityHigh(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setNotifyHacktivityHigh(enabled) }
    }
}
