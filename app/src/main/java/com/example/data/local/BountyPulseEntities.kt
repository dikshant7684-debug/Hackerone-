package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "programs")
data class ProgramEntity(
    @PrimaryKey val handle: String,
    val programId: Long,
    val name: String,
    val url: String,
    val website: String,
    val submissionState: String,
    val offersBounties: Boolean,
    val offersSwag: Boolean,
    val managedProgram: Boolean,
    val responseEfficiency: Int?,
    val avgFirstResponseSeconds: Double?,
    val avgBountyAwardedSeconds: Double?,
    val inScopeCount: Int,
    val outOfScopeCount: Int,
    val inScopeJson: String,
    val outOfScopeJson: String,
    val firstSeenAt: Long,
    val isNew: Boolean,
    val isWatchlisted: Boolean,
    val lastUpdatedAt: Long
)

@Entity(tableName = "notification_alerts")
data class NotificationAlertEntity(
    @PrimaryKey val id: String,
    val type: String, // NEW_COMPANY, SCOPE_UPDATE, HACKTIVITY
    val title: String,
    val message: String,
    val programHandle: String,
    val programName: String,
    val severity: String?,
    val targetUrl: String,
    val createdAt: Long,
    val isRead: Boolean
)

@Entity(tableName = "hacktivity_items")
data class HacktivityEntity(
    @PrimaryKey val id: String,
    val title: String,
    val teamHandle: String,
    val teamName: String,
    val severityRating: String,
    val substate: String,
    val url: String,
    val disclosedAt: String,
    val disclosedEpoch: Long
)
