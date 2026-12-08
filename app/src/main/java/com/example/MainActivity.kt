package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.notifications.NotificationHelper
import com.example.ui.BountyPulseViewModel
import com.example.ui.components.LiveAlertFloatingBanner
import com.example.ui.navigation.AlertsRoute
import com.example.ui.navigation.HacktivityRoute
import com.example.ui.navigation.MonitorRoute
import com.example.ui.navigation.ProgramDetailRoute
import com.example.ui.navigation.RadarRoute
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.HacktivityScreen
import com.example.ui.screens.MonitorScreen
import com.example.ui.screens.ProgramDetailScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.theme.BountyPulseTheme
import com.example.ui.theme.LocalRadarColors

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val initialTab = intent?.getStringExtra(NotificationHelper.EXTRA_OPEN_TAB)
        val initialProgramHandle = intent?.getStringExtra(NotificationHelper.EXTRA_PROGRAM_HANDLE)

        setContent {
            BountyPulseTheme {
                BountyPulseApp(
                    initialTab = initialTab,
                    initialProgramHandle = initialProgramHandle
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
    }
}

private data class TopLevelNavItem(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val route: Any,
    val testTag: String
)

@Composable
private fun BountyPulseApp(
    initialTab: String?,
    initialProgramHandle: String?,
    viewModel: BountyPulseViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    val allPrograms by viewModel.allPrograms.collectAsStateWithLifecycle()
    val filteredPrograms by viewModel.filteredPrograms.collectAsStateWithLifecycle()
    val alerts by viewModel.filteredAlerts.collectAsStateWithLifecycle()
    val unreadAlerts by viewModel.unreadAlertCount.collectAsStateWithLifecycle()
    val hacktivity by viewModel.filteredHacktivity.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val realTimeStatus by viewModel.realTimeStatus.collectAsStateWithLifecycle()
    val countdownSeconds by viewModel.countdownSeconds.collectAsStateWithLifecycle()
    val syncState by viewModel.syncState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val programFilter by viewModel.programFilter.collectAsStateWithLifecycle()
    val alertFilter by viewModel.alertFilter.collectAsStateWithLifecycle()
    val hacktivitySeverity by viewModel.hacktivitySeverity.collectAsStateWithLifecycle()
    val testNotificationMessage by viewModel.testNotificationMessage.collectAsStateWithLifecycle()

    LaunchedEffect(initialTab, initialProgramHandle) {
        if (!initialProgramHandle.isNullOrBlank()) {
            navController.navigate(ProgramDetailRoute(initialProgramHandle))
        } else if (initialTab == NotificationHelper.TAB_ALERTS) {
            navController.navigate(AlertsRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val topLevelItems = listOf(
        TopLevelNavItem(R.string.nav_radar, Icons.Filled.Radar, Icons.Outlined.Radar, RadarRoute, "nav_radar"),
        TopLevelNavItem(R.string.nav_alerts, Icons.Filled.Notifications, Icons.Outlined.Notifications, AlertsRoute, "nav_alerts"),
        TopLevelNavItem(R.string.nav_hacktivity, Icons.Filled.BugReport, Icons.Outlined.BugReport, HacktivityRoute, "nav_hacktivity"),
        TopLevelNavItem(R.string.nav_monitor, Icons.Filled.Tune, Icons.Outlined.Tune, MonitorRoute, "nav_monitor")
    )

    val isDetailScreen = currentDestination?.hasRoute<ProgramDetailRoute>() == true
    val glowPrimary = MaterialTheme.colorScheme.primary
    val glowSecondary = MaterialTheme.colorScheme.secondary
    val bgColor = MaterialTheme.colorScheme.background

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = bgColor)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowPrimary.copy(alpha = 0.11f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.06f),
                        radius = size.width * 0.75f
                    )
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glowSecondary.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.12f, size.height * 0.18f),
                        radius = size.width * 0.6f
                    )
                )
            }
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail && !isDetailScreen) {
                    Column {
                        HorizontalDivider(color = LocalRadarColors.current.border.copy(alpha = 0.7f))
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 0.dp
                        ) {
                            topLevelItems.forEach { item ->
                                val selected = when (item.route) {
                                    is RadarRoute -> currentDestination?.hasRoute<RadarRoute>() == true
                                    is AlertsRoute -> currentDestination?.hasRoute<AlertsRoute>() == true
                                    is HacktivityRoute -> currentDestination?.hasRoute<HacktivityRoute>() == true
                                    is MonitorRoute -> currentDestination?.hasRoute<MonitorRoute>() == true
                                    else -> false
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        NavItemIcon(
                                            icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                            label = stringResource(item.labelRes),
                                            badgeCount = if (item.route is AlertsRoute) unreadAlerts else 0
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail && !isDetailScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                        ) {
                            topLevelItems.forEach { item ->
                                val selected = when (item.route) {
                                    is RadarRoute -> currentDestination?.hasRoute<RadarRoute>() == true
                                    is AlertsRoute -> currentDestination?.hasRoute<AlertsRoute>() == true
                                    is HacktivityRoute -> currentDestination?.hasRoute<HacktivityRoute>() == true
                                    is MonitorRoute -> currentDestination?.hasRoute<MonitorRoute>() == true
                                    else -> false
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(item.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        NavItemIcon(
                                            icon = if (selected) item.selectedIcon else item.unselectedIcon,
                                            label = stringResource(item.labelRes),
                                            badgeCount = if (item.route is AlertsRoute) unreadAlerts else 0
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = RadarRoute,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<RadarRoute> {
                            RadarScreen(
                                programs = filteredPrograms,
                                spotlightNewPrograms = allPrograms.filter { it.isNew },
                                allProgramsCount = allPrograms.size,
                                newCount = allPrograms.count { it.isNew },
                                watchedCount = allPrograms.count { it.isWatchlisted },
                                preferences = preferences,
                                realTimeStatus = realTimeStatus,
                                countdownSeconds = countdownSeconds,
                                syncState = syncState,
                                searchQuery = searchQuery,
                                selectedFilter = programFilter,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::updateProgramFilter,
                                onSyncNow = { viewModel.syncNow(lightweightCheck = false) },
                                onToggleLiveService = viewModel::toggleLiveMonitorService,
                                onProgramClick = { handle ->
                                    navController.navigate(ProgramDetailRoute(handle))
                                },
                                onToggleWatchlist = viewModel::toggleWatchlist
                            )
                        }

                        composable<AlertsRoute> {
                            AlertsScreen(
                                alerts = alerts,
                                selectedFilter = alertFilter,
                                onSelectFilter = viewModel::updateAlertFilter,
                                onMarkRead = viewModel::markAlertRead,
                                onMarkAllRead = viewModel::markAllAlertsRead,
                                onClearAll = viewModel::clearAlerts,
                                onOpenProgram = { handle ->
                                    navController.navigate(ProgramDetailRoute(handle))
                                }
                            )
                        }

                        composable<HacktivityRoute> {
                            HacktivityScreen(
                                items = hacktivity,
                                selectedSeverity = hacktivitySeverity,
                                onSelectSeverity = viewModel::updateHacktivitySeverity,
                                onProgramClick = { handle ->
                                    navController.navigate(ProgramDetailRoute(handle))
                                }
                            )
                        }

                        composable<MonitorRoute> {
                            MonitorScreen(
                                preferences = preferences,
                                realTimeStatus = realTimeStatus,
                                countdownSeconds = countdownSeconds,
                                syncState = syncState,
                                testNotificationMessage = testNotificationMessage,
                                onToggleLiveService = viewModel::toggleLiveMonitorService,
                                onSetLiveIntervalSeconds = viewModel::setLiveIntervalSeconds,
                                onSendTestNotification = viewModel::sendTestNotification,
                                onSetPollInterval = viewModel::setPollInterval,
                                onSetNotifyNewCompanies = viewModel::setNotifyNewCompanies,
                                onSetNotifyBountyOnly = viewModel::setNotifyBountyOnly,
                                onSetNotifyWatchlistScope = viewModel::setNotifyWatchlistScope,
                                onSetNotifyHacktivityHigh = viewModel::setNotifyHacktivityHigh,
                                onSyncNow = { viewModel.syncNow(lightweightCheck = false) },
                                onForceResync = viewModel::resetAndResync
                            )
                        }

                        composable<ProgramDetailRoute> { entry ->
                            val route: ProgramDetailRoute = entry.toRoute()
                            val program by viewModel.observeProgram(route.handle)
                                .collectAsStateWithLifecycle(initialValue = null)
                            val inScope = program?.let { viewModel.parseScopes(it.inScopeJson) }.orEmpty()
                            val outOfScope = program?.let { viewModel.parseScopes(it.outOfScopeJson) }.orEmpty()

                            ProgramDetailScreen(
                                program = program,
                                inScopeAssets = inScope,
                                outOfScopeAssets = outOfScope,
                                onBack = { navController.popBackStack() },
                                onToggleWatchlist = { viewModel.toggleWatchlist(route.handle) }
                            )
                        }
                    }
                }

                LiveAlertFloatingBanner(
                    banner = realTimeStatus.latestBanner,
                    onOpen = { banner ->
                        viewModel.dismissLiveBanner()
                        if (banner.programHandle.isNotBlank()) {
                            navController.navigate(ProgramDetailRoute(banner.programHandle))
                        } else {
                            navController.navigate(AlertsRoute)
                        }
                    },
                    onDismiss = viewModel::dismissLiveBanner,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
private fun NavItemIcon(
    icon: ImageVector,
    label: String,
    badgeCount: Int
) {
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = label)
        }
    } else {
        Icon(imageVector = icon, contentDescription = label)
    }
}
