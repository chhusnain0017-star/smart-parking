package com.example.smartparking.data.remote

sealed interface SyncState {
    object Idle : SyncState
    object Syncing : SyncState
    data class Success(val message: String, val timestamp: Long = System.currentTimeMillis()) : SyncState
    data class Error(val errorMessage: String, val timestamp: Long = System.currentTimeMillis()) : SyncState
}