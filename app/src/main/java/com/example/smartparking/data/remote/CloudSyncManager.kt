package com.example.smartparking.data.remote

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object CloudSyncManager {

    private const val TAG = "CloudSyncManager"

    private val _syncStatus = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncStatus: StateFlow<SyncState> = _syncStatus.asStateFlow()

    fun startRealtimeCloudSync(context: Context) {
        try {
            FirebaseSyncManager.initialize(context)
            _syncStatus.value = SyncState.Success("Cloud Sync Active")
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing cloud sync", e)
            _syncStatus.value = SyncState.Error("Sync Init Error")
        }
    }

    suspend fun forceSync(context: Context) {
        try {
            _syncStatus.value = SyncState.Syncing
            FirebaseSyncManager.initialize(context)
            _syncStatus.value = SyncState.Success("Cloud Synced")
        } catch (e: Exception) {
            Log.e(TAG, "Force sync error", e)
            _syncStatus.value = SyncState.Error("Force Sync Error")
        }
    }

    suspend fun pushSessionToCloud(
        sessionId: Long,
        rawVehicleNumber: String,
        location: String,
        slotNumber: String,
        entryDateTime: Long,
        status: String,
        notes: String,
        photoPaths: List<String>
    ) {
        try {
            _syncStatus.value = SyncState.Syncing
            FirebaseSyncManager.syncSessionToFirestore(
                firestoreId = sessionId.toString(),
                rawVehicleNumber = rawVehicleNumber,
                location = location,
                slotNumber = slotNumber,
                entryDateTime = entryDateTime,
                status = status,
                notes = notes,
                photoUrls = photoPaths,
                localPhotoPaths = photoPaths
            )
            _syncStatus.value = SyncState.Success("Cloud Synced")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to push session to cloud", e)
            _syncStatus.value = SyncState.Error("Push error")
        }
    }
}