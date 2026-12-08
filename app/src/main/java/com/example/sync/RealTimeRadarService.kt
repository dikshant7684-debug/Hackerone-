package com.example.sync

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.BountyPulseApplication
import com.example.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class LiveAlertBanner(
    val id: String,
    val title: String,
    val message: String,
    val programHandle: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class RealTimeStatus(
    val isServiceRunning: Boolean = false,
    val isScanningNow: Boolean = false,
    val intervalSeconds: Long = 60L,
    val nextScanAtMillis: Long = 0L,
    val lastLiveCheckMillis: Long = 0L,
    val scansCompleted: Int = 0,
    val lastStatusLine: String = "Standby",
    val latestBanner: LiveAlertBanner? = null
)

object RealTimeStatusHolder {
    private val _status = MutableStateFlow(RealTimeStatus())
    val status: StateFlow<RealTimeStatus> = _status.asStateFlow()

    fun update(transform: (RealTimeStatus) -> RealTimeStatus) {
        _status.update(transform)
    }

    fun dismissBanner() {
        _status.update { it.copy(latestBanner = null) }
    }
}

class RealTimeRadarService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollingJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as BountyPulseApplication
        when (intent?.action) {
            ACTION_STOP -> {
                serviceScope.launch {
                    app.preferencesRepository.setLiveMonitorEnabled(false)
                }
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SCAN_NOW -> {
                serviceScope.launch {
                    runSingleLiveScan(app, forceFull = true)
                }
                return START_STICKY
            }
        }

        val initialInterval = intent?.getLongExtra(EXTRA_INTERVAL_SECONDS, 60L)?.coerceAtLeast(30L) ?: 60L
        startForegroundSafely("Watching HackerOne live…", initialInterval)
        startPollingLoop(app)
        return START_STICKY
    }

    private fun startForegroundSafely(statusText: String, intervalSeconds: Long) {
        val notification = NotificationHelper.buildLiveStatusNotification(
            context = this,
            statusText = statusText,
            intervalSeconds = intervalSeconds
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NotificationHelper.LIVE_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NotificationHelper.LIVE_NOTIFICATION_ID, notification)
        }
        RealTimeStatusHolder.update {
            it.copy(
                isServiceRunning = true,
                intervalSeconds = intervalSeconds,
                lastStatusLine = statusText
            )
        }
    }

    private fun startPollingLoop(app: BountyPulseApplication) {
        pollingJob?.cancel()
        pollingJob = serviceScope.launch {
            while (isActive) {
                val prefs = app.preferencesRepository.getSnapshot()
                val intervalSec = prefs.liveIntervalSeconds.coerceAtLeast(30L)

                runSingleLiveScan(app, forceFull = false)

                val nextAt = System.currentTimeMillis() + intervalSec * 1000L
                RealTimeStatusHolder.update {
                    it.copy(
                        isServiceRunning = true,
                        intervalSeconds = intervalSec,
                        nextScanAtMillis = nextAt
                    )
                }
                delay(intervalSec * 1000L)
            }
        }
    }

    private suspend fun runSingleLiveScan(app: BountyPulseApplication, forceFull: Boolean) {
        val prefs = app.preferencesRepository.getSnapshot()
        val intervalSec = prefs.liveIntervalSeconds.coerceAtLeast(30L)

        RealTimeStatusHolder.update {
            it.copy(
                isScanningNow = true,
                intervalSeconds = intervalSec,
                lastStatusLine = "Scanning HackerOne live feeds…"
            )
        }
        updateOngoingNotification("Scanning HackerOne live feeds…", intervalSec)

        val result = app.repository.syncAll(
            fromBackground = true,
            lightweightCheck = !forceFull
        )

        val now = System.currentTimeMillis()
        result.onSuccess { summary ->
            if (summary.newAlertsToNotify.isNotEmpty()) {
                NotificationHelper.dispatchAlerts(applicationContext, summary.newAlertsToNotify)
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
            val statusLine = when {
                summary.newCompaniesDetected > 0 ->
                    "${summary.newCompaniesDetected} new company detected • ${summary.totalPrograms} tracked"
                summary.newAlertsToNotify.isNotEmpty() ->
                    "${summary.newAlertsToNotify.size} new HackerOne alert(s)"
                summary.skippedFullDownload ->
                    "Live • ${summary.totalPrograms} programs • No new commits yet"
                else ->
                    "Live • ${summary.totalPrograms} programs indexed"
            }
            RealTimeStatusHolder.update {
                it.copy(
                    isScanningNow = false,
                    lastLiveCheckMillis = now,
                    scansCompleted = it.scansCompleted + 1,
                    lastStatusLine = statusLine
                )
            }
            updateOngoingNotification(statusLine, intervalSec)
        }.onFailure { err ->
            val msg = "Retrying live stream (${err.localizedMessage ?: "offline"})"
            RealTimeStatusHolder.update {
                it.copy(
                    isScanningNow = false,
                    lastLiveCheckMillis = now,
                    lastStatusLine = msg
                )
            }
            updateOngoingNotification(msg, intervalSec)
        }
    }

    private fun updateOngoingNotification(statusText: String, intervalSeconds: Long) {
        if (!NotificationHelper.hasNotificationPermission(this)) return
        val notification = NotificationHelper.buildLiveStatusNotification(
            context = this,
            statusText = statusText,
            intervalSeconds = intervalSeconds
        )
        runCatching {
            NotificationManagerCompat.from(this).notify(
                NotificationHelper.LIVE_NOTIFICATION_ID,
                notification
            )
        }
    }

    override fun onDestroy() {
        pollingJob?.cancel()
        serviceScope.cancel()
        RealTimeStatusHolder.update {
            it.copy(
                isServiceRunning = false,
                isScanningNow = false,
                nextScanAtMillis = 0L,
                lastStatusLine = "Live radar paused"
            )
        }
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.example.sync.ACTION_START"
        const val ACTION_STOP = "com.example.sync.ACTION_STOP"
        const val ACTION_SCAN_NOW = "com.example.sync.ACTION_SCAN_NOW"
        const val EXTRA_INTERVAL_SECONDS = "extra_interval_seconds"

        fun start(context: Context, intervalSeconds: Long) {
            val intent = Intent(context, RealTimeRadarService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_INTERVAL_SECONDS, intervalSeconds)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, RealTimeRadarService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
    }
}
