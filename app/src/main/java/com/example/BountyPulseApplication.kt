package com.example

import android.app.Application
import com.example.data.local.BountyPulseDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.repository.HackerOneRepository
import com.example.notifications.NotificationHelper
import com.example.worker.HackerOneSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BountyPulseApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: BountyPulseDatabase by lazy {
        BountyPulseDatabase.getInstance(this)
    }

    val preferencesRepository: PreferencesRepository by lazy {
        PreferencesRepository(this)
    }

    val repository: HackerOneRepository by lazy {
        HackerOneRepository(database.bountyPulseDao(), preferencesRepository)
    }

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannel(this)
        appScope.launch {
            val prefs = preferencesRepository.getSnapshot()
            HackerOneSyncWorker.schedulePeriodicSync(this@BountyPulseApplication, prefs.pollIntervalMinutes)
        }
    }
}
