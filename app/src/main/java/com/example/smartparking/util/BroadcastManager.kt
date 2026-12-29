package com.example.smartparking.util

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object BroadcastManager {
    private const val TAG = "BroadcastManager"

    private val _broadcastMessage = MutableStateFlow<String?>(null)
    val broadcastMessage: StateFlow<String?> = _broadcastMessage.asStateFlow()
    private var listenerRegistration: ListenerRegistration? = null

    fun startBroadcastListener() {
        try {
            if (FirebaseAuth.getInstance().currentUser == null) {
                Log.e(TAG, "Cannot listen for broadcasts without an authenticated staff account.")
                return
            }
            stopListening()
            val firestore = FirebaseFirestore.getInstance()
            listenerRegistration = firestore.collection("broadcast_alerts")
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

    fun stopListening() {
        listenerRegistration?.remove()
        listenerRegistration = null
        _broadcastMessage.value = null
    }

    fun dismissBroadcast() {
        _broadcastMessage.value = null
    }
}