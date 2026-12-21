package com.example.smartparking

import android.app.Application
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.data.remote.CloudSyncManager
import com.example.smartparking.data.remote.FirebaseSyncManager
import com.example.smartparking.data.repository.ParkingRepository
import com.example.smartparking.util.UpdateChecker
import com.example.smartparking.worker.OverdueCheckWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class SmartParkingApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var repository: ParkingRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = AppDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        repository = ParkingRepository(database, preferencesManager)

        FirebaseSyncManager.initialize(this)
        CloudSyncManager.startRealtimeCloudSync(this)
        setupOverdueWorker()

        CoroutineScope(Dispatchers.IO).launch {
            UpdateChecker.publishUpdateConfigToCloud()
        }
    }

    private fun setupOverdueWorker() {
        try {
            val workRequest = PeriodicWorkRequestBuilder<OverdueCheckWorker>(6, TimeUnit.HOURS)
                .build()

            WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                "OverdueCheckWork",
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    companion object {
        lateinit var instance: SmartParkingApplication
            private set
    }
}