package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MonitorPreferences
import com.example.data.local.ProgramEntity
import com.example.sync.RealTimeStatus
import com.example.ui.ProgramFilter
import com.example.ui.SyncUiState
import com.example.ui.components.EmptyStateView
import com.example.ui.components.ProgramCard
import com.example.ui.components.RadarHeroBanner
import com.example.ui.components.SpotlightLaunchCard

@Composable
fun RadarScreen(
    programs: List<ProgramEntity>,
    spotlightNewPrograms: List<ProgramEntity>,
    allProgramsCount: Int,
    newCount: Int,
    watchedCount: Int,
    preferences: MonitorPreferences,
    realTimeStatus: RealTimeStatus,
    countdownSeconds: Long,
    syncState: SyncUiState,
    searchQuery: String,
    selectedFilter: ProgramFilter,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (ProgramFilter) -> Unit,
    onSyncNow: () -> Unit,
    onToggleLiveService: (Boolean) -> Unit,
    onProgramClick: (String) -> Unit,
    onToggleWatchlist: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.radar_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = stringResource(R.string.radar_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item(key = "hero") {
                RadarHeroBanner(
                    totalPrograms = allProgramsCount,
                    newCount = newCount,
                    watchedCount = watchedCount,
                    lastSyncTimestamp = preferences.lastSyncTimestamp,
                    countdownSeconds = countdownSeconds,
                    realTimeStatus = realTimeStatus,
                    syncState = syncState,
                    onSyncNow = onSyncNow,
                    onToggleLiveService = onToggleLiveService
                )
            }

            if (spotlightNewPrograms.isNotEmpty() && searchQuery.isBlank()) {
                item(key = "spotlight_section") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.just_launched_section),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${spotlightNewPrograms.size} detected",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = spotlightNewPrograms.take(12),
                                key = { "spot_${it.handle}" }
                            ) { program ->
                                SpotlightLaunchCard(
                                    program = program,
                                    onClick = { onProgramClick(program.handle) },
                                    onToggleWatchlist = { onToggleWatchlist(program.handle) }
                                )
                            }
                        }
                    }
                }
            }

            item(key = "search_and_filters") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.all_programs_section),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.search_programs_hint)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_search_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear search"
                                    )
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("program_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val filters = listOf(
                            ProgramFilter.NEW_LAUNCHES to stringResource(R.string.filter_new_launches),
                            ProgramFilter.BOUNTY_ONLY to stringResource(R.string.filter_bounty_only),
                            ProgramFilter.WATCHLIST to stringResource(R.string.filter_watchlist),
                            ProgramFilter.ALL to stringResource(R.string.filter_all)
                        )
                        filters.forEach { (filter, label) ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (programs.isEmpty()) {
                item(key = "empty") {
                    EmptyStateView(
                        icon = Icons.Outlined.Radar,
                        title = stringResource(R.string.empty_radar_title),
                        subtitle = stringResource(R.string.empty_radar_subtitle)
                    )
                }
            } else {
                items(
                    items = programs,
                    key = { it.handle }
                ) { program ->
                    ProgramCard(
                        program = program,
                        onClick = { onProgramClick(program.handle) },
                        onToggleWatchlist = { onToggleWatchlist(program.handle) }
                    )
                }
            }
        }
    }
}
