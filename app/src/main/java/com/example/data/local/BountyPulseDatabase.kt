package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProgramEntity::class,
        NotificationAlertEntity::class,
        HacktivityEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BountyPulseDatabase : RoomDatabase() {
    abstract fun bountyPulseDao(): BountyPulseDao

    companion object {
        @Volatile
        private var INSTANCE: BountyPulseDatabase? = null

        fun getInstance(context: Context): BountyPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    BountyPulseDatabase::class.java,
                    "bountypulse.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
