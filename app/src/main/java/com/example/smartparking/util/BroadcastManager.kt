package com.example.smartparking.util

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BroadcastManager {
    private const val TAG = "BroadcastManager"

    private val _broadcastMessage = MutableStateFlow<String?>(null)
    val broadcastMessage: StateFlow<String?> = _broadcastMessage.asStateFlow()

    fun startBroadcastListener() {
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.collection("broadcast_alerts")
                .document("current")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        Log.e(TAG, "Broadcast listener error", error)
                        return@addSnapshotListener
                    }

                    if (snapshot != null && snapshot.exists()) {
                        val message = snapshot.getString("message")
                        val active = snapshot.getBoolean("active") ?: true
                        if (active && !message.isNullOrBlank()) {
                            _broadcastMessage.value = message
                        } else {
                            _broadcastMessage.value = null
                        }
                    } else {
                        _broadcastMessage.value = null
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to attach broadcast listener", e)
        }
    }

    fun dismissBroadcast() {
        _broadcastMessage.value = null
    }
}