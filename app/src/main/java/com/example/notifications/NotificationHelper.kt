package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.NotificationAlertEntity
import com.example.sync.RealTimeRadarService

object NotificationHelper {
    const val CHANNEL_ID = "hackerone_alerts"
    const val LIVE_STATUS_CHANNEL_ID = "hackerone_live_monitor"
    const val LIVE_NOTIFICATION_ID = 4201
    const val EXTRA_PROGRAM_HANDLE = "extra_program_handle"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_ALERTS = "alerts"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val alertChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
                enableVibration(true)
                enableLights(true)
            }

            val liveChannel = NotificationChannel(
                LIVE_STATUS_CHANNEL_ID,
                context.getString(R.string.live_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.live_channel_desc)
                setShowBadge(false)
            }

            manager.createNotificationChannel(alertChannel)
            manager.createNotificationChannel(liveChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun buildLiveStatusNotification(
        context: Context,
        statusText: String,
        intervalSeconds: Long
    ): Notification {
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            4200,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, RealTimeRadarService::class.java).apply {
            action = RealTimeRadarService.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            4202,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val scanNowIntent = Intent(context, RealTimeRadarService::class.java).apply {
            action = RealTimeRadarService.ACTION_SCAN_NOW
        }
        val scanPendingIntent = PendingIntent.getService(
            context,
            4203,
            scanNowIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, LIVE_STATUS_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_radar)
            .setContentTitle("BountyPulse Live Radar (${intervalSeconds}s)")
            .setContentText(statusText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Scan Now", scanPendingIntent)
            .addAction(0, "Stop Live", stopPendingIntent)
            .build()
    }

    fun dispatchTestNotification(context: Context): Boolean {
        if (!hasNotificationPermission(context)) return false
        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return false

        val testAlert = NotificationAlertEntity(
            id = "test:${System.currentTimeMillis()}",
            type = "NEW_COMPANY",
            title = "Real-Time Radar Ready",
            message = "Instant notifications are active. You'll be alerted immediately when new companies launch on HackerOne.",
            programHandle = "",
            programName = "BountyPulse",
            severity = "bounty",
            targetUrl = "https://hackerone.com/directory/programs",
            createdAt = System.currentTimeMillis(),
            isRead = false
        )
        postSingleNotification(context, manager, testAlert, offset = 77)
        return true
    }

    fun dispatchAlerts(context: Context, alerts: List<NotificationAlertEntity>) {
        if (alerts.isEmpty() || !hasNotificationPermission(context)) return

        val notificationManager = NotificationManagerCompat.from(context)
        if (!notificationManager.areNotificationsEnabled()) return

        if (alerts.size == 1) {
            postSingleNotification(context, notificationManager, alerts.first())
        } else {
            alerts.take(4).forEachIndexed { idx, alert ->
                postSingleNotification(context, notificationManager, alert, offset = idx + 1)
            }
            val summaryIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TAB, TAB_ALERTS)
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                9000,
                summaryIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val summary = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification_radar)
                .setContentTitle("${alerts.size} real-time HackerOne alerts")
                .setContentText(alerts.take(3).joinToString(" • ") { it.programName })
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setGroup("bountypulse_group")
                .setGroupSummary(true)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()
            notificationManager.notify(9000, summary)
        }
    }

    private fun postSingleNotification(
        context: Context,
        manager: NotificationManagerCompat,
        alert: NotificationAlertEntity,
        offset: Int = 1
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_ALERTS)
            if (alert.programHandle.isNotBlank()) {
                putExtra(EXTRA_PROGRAM_HANDLE, alert.programHandle)
            }
        }
        val requestCode = (alert.id.hashCode() and 0x0FFFFFFF) + offset
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_radar)
            .setContentTitle(alert.title)
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setGroup("bountypulse_group")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(requestCode, notification)
    }
}
