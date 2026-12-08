package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BountyPulseDao {
    @Query(
        """
        SELECT * FROM programs
        ORDER BY isNew DESC, firstSeenAt DESC, offersBounties DESC, name COLLATE NOCASE ASC
        """
    )
    fun observeAllPrograms(): Flow<List<ProgramEntity>>

    @Query("SELECT * FROM programs")
    suspend fun getAllProgramsSnapshot(): List<ProgramEntity>

    @Query("SELECT * FROM programs WHERE handle = :handle LIMIT 1")
    fun observeProgram(handle: String): Flow<ProgramEntity?>

    @Query("SELECT * FROM programs WHERE handle = :handle LIMIT 1")
    suspend fun getProgram(handle: String): ProgramEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPrograms(programs: List<ProgramEntity>)

    @Query("UPDATE programs SET isWatchlisted = :watchlisted WHERE handle = :handle")
    suspend fun setWatchlisted(handle: String, watchlisted: Boolean)

    @Query("SELECT COUNT(*) FROM programs")
    suspend fun countPrograms(): Int

    @Query("SELECT * FROM notification_alerts ORDER BY createdAt DESC")
    fun observeAlerts(): Flow<List<NotificationAlertEntity>>

    @Query("SELECT COUNT(*) FROM notification_alerts WHERE isRead = 0")
    fun observeUnreadAlertCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAlertsIgnore(alerts: List<NotificationAlertEntity>): List<Long>

    @Query("UPDATE notification_alerts SET isRead = 1 WHERE id = :id")
    suspend fun markAlertRead(id: String)

    @Query("UPDATE notification_alerts SET isRead = 1")
    suspend fun markAllAlertsRead()

    @Query("DELETE FROM notification_alerts")
    suspend fun clearAlerts()

    @Query("SELECT * FROM hacktivity_items ORDER BY disclosedEpoch DESC")
    fun observeHacktivity(): Flow<List<HacktivityEntity>>

    @Query("SELECT id FROM hacktivity_items")
    suspend fun getHacktivityIds(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHacktivity(items: List<HacktivityEntity>)

    @Query("DELETE FROM programs")
    suspend fun clearPrograms()

    @Query("DELETE FROM hacktivity_items")
    suspend fun clearHacktivity()
}
