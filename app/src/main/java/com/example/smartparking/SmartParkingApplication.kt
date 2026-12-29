package com.example.smartparking

import android.app.Application
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.data.remote.FirebaseSyncManager
import com.example.smartparking.data.repository.ParkingRepository
import com.example.smartparking.util.BroadcastManager
import com.example.smartparking.util.DeviceManager
import com.example.smartparking.worker.OverdueCheckWorker
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

class SmartParkingApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var repository: ParkingRepository
        private set

    private var servicesUserId: String? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        try {
            database = AppDatabase.getInstance(this)
            preferencesManager = PreferencesManager(this)
            repository = ParkingRepository(database, preferencesManager)

            setupOverdueWorker()
        } catch (e: Exception) {
            Log.e("SmartParkingApp", "Error during application startup", e)
        }
    }

    fun startAuthenticatedServices() {
        val userId = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (servicesUserId == userId) return
        stopAuthenticatedServices()
        servicesUserId = userId
        FirebaseSyncManager.initialize(this)
        DeviceManager.registerAndListenDevice(this)
        BroadcastManager.startBroadcastListener()
    }

    fun stopAuthenticatedServices() {
        servicesUserId = null
        FirebaseSyncManager.stopRealtimeListener()
        DeviceManager.stopListening()
        BroadcastManager.stopListening()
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
            Log.e("SmartParkingApp", "Error setting up worker", e)
        }
    }

    companion object {
        lateinit var instance: SmartParkingApplication
            private set
    }
}