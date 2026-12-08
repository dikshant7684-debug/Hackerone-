package com.example.ui.navigation

import kotlinx.serialization.Serializable

@Serializable
data object RadarRoute

@Serializable
data object AlertsRoute

@Serializable
data object HacktivityRoute

@Serializable
data object MonitorRoute

@Serializable
data class ProgramDetailRoute(val handle: String)
