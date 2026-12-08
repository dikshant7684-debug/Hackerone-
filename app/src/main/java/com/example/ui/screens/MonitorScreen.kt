package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MonitorPreferences
import com.example.notifications.NotificationHelper
import com.example.sync.RealTimeStatus
import com.example.ui.SyncUiState
import com.example.ui.components.NotificationPermissionBanner
import com.example.ui.components.formatCountdown
import com.example.ui.theme.LocalRadarColors

@Composable
fun MonitorScreen(
    preferences: MonitorPreferences,
    realTimeStatus: RealTimeStatus,
    countdownSeconds: Long,
    syncState: SyncUiState,
    testNotificationMessage: String?,
    onToggleLiveService: (Boolean) -> Unit,
    onSetLiveIntervalSeconds: (Long) -> Unit,
    onSendTestNotification: () -> Unit,
    onSetPollInterval: (Long) -> Unit,
    onSetNotifyNewCompanies: (Boolean) -> Unit,
    onSetNotifyBountyOnly: (Boolean) -> Unit,
    onSetNotifyWatchlistScope: (Boolean) -> Unit,
    onSetNotifyHacktivityHigh: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onForceResync: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(NotificationHelper.hasNotificationPermission(context))
    }
    var permissionDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        permissionDenied = !granted
    }

    val isLive = realTimeStatus.isServiceRunning

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "monitor_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.monitor_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.monitor_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item(key = "monitor_permission") {
                    NotificationPermissionBanner(
                        wasDenied = permissionDenied,
                        onRequestPermission = {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }
            }

            item(key = "realtime_engine_card") {
                val borderBrush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = if (isLive) 0.8f else 0.35f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
                    )
                )
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.3.dp, borderBrush)
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Bolt,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = stringResource(R.string.section_realtime),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isLive) {
                                                "ACTIVE • Next scan in ${formatCountdown(countdownSeconds)}"
                                            } else {
                                                "In-app live only • Tap switch for 24/7 background"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isLive) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                }

                                Switch(
                                    checked = isLive || preferences.liveMonitorEnabled,
                                    onCheckedChange = { enabled ->
                                        if (enabled && !hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        onToggleLiveService(enabled)
                                    },
                                    modifier = Modifier.testTag("switch_live_engine")
                                )
                            }

                            Text(
                                text = stringResource(R.string.realtime_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = stringResource(R.string.live_interval_label),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    val cadences = listOf(
                                        30L to "30s",
                                        60L to "60s",
                                        120L to "2m",
                                        300L to "5m"
                                    )
                                    cadences.forEach { (sec, label) ->
                                        FilterChip(
                                            selected = preferences.liveIntervalSeconds == sec,
                                            onClick = { onSetLiveIntervalSeconds(sec) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("live_cadence_$sec")
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        onSendTestNotification()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("send_test_alert_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.test_alert_btn))
                            }

                            if (!testNotificationMessage.isNullOrBlank()) {
                                Text(
                                    text = testNotificationMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            item(key = "polling_section") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalRadarColors.current.border)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.section_polling),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val intervals = listOf(
                                15L to "15m",
                                60L to "1h",
                                360L to "6h",
                                720L to "12h"
                            )
                            intervals.forEach { (minutes, label) ->
                                FilterChip(
                                    selected = preferences.pollIntervalMinutes == minutes,
                                    onClick = { onSetPollInterval(minutes) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("poll_interval_$minutes")
                                )
                            }
                        }
                        if (preferences.lastSyncSummary.isNotBlank()) {
                            Text(
                                text = "Last run: ${preferences.lastSyncSummary}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item(key = "triggers_section") {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalRadarColors.current.border)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.section_triggers),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TriggerSwitchRow(
                            title = stringResource(R.string.trigger_new_companies),
                            description = stringResource(R.string.trigger_new_companies_desc),
                            checked = preferences.notifyNewCompanies,
                            onCheckedChange = onSetNotifyNewCompanies,
                            testTag = "switch_new_companies"
                        )
                        HorizontalDivider(color = LocalRadarColors.current.border)
                        TriggerSwitchRow(
                            title = stringResource(R.string.trigger_bounty_only),
                            description = stringResource(R.string.trigger_bounty_only_desc),
                            checked = preferences.notifyBountyOnly,
                            onCheckedChange = onSetNotifyBountyOnly,
                            testTag = "switch_bounty_only"
                        )
                        HorizontalDivider(color = LocalRadarColors.current.border)
                        TriggerSwitchRow(
                            title = stringResource(R.string.trigger_watchlist_scope),
                            description = stringResource(R.string.trigger_watchlist_scope_desc),
                            checked = preferences.notifyWatchlistScope,
                            onCheckedChange = onSetNotifyWatchlistScope,
                            testTag = "switch_watchlist_scope"
                        )
                        HorizontalDivider(color = LocalRadarColors.current.border)
                        TriggerSwitchRow(
                            title = stringResource(R.string.trigger_hacktivity_high),
                            description = stringResource(R.string.trigger_hacktivity_high_desc),
                            checked = preferences.notifyHacktivityHigh,
                            onCheckedChange = onSetNotifyHacktivityHigh,
                            testTag = "switch_hacktivity_high"
                        )
                    }
                }
            }

            item(key = "maintenance_section") {
                val isSyncing = syncState is SyncUiState.Syncing
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, LocalRadarColors.current.border)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.section_maintenance),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onSyncNow,
                                enabled = !isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("monitor_sync_now")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.sync_now))
                            }
                            OutlinedButton(
                                onClick = onForceResync,
                                enabled = !isSyncing,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("monitor_force_resync")
                            ) {
                                Text(stringResource(R.string.force_resync))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TriggerSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}
