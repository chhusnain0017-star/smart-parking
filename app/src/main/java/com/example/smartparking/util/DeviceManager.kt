package com.example.smartparking.util

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DeviceManager {
    private const val TAG = "DeviceManager"

    private val _isDeviceBlocked = MutableStateFlow(false)
    val isDeviceBlocked: StateFlow<Boolean> = _isDeviceBlocked.asStateFlow()

    private val _closeRequested = MutableStateFlow(false)
    val closeRequested: StateFlow<Boolean> = _closeRequested.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN_DEVICE"
    }

    fun registerAndListenDevice(context: Context) {
        val userId = FirebaseAuth.getInstance().currentUser?.uid
        if (userId == null) {
            Log.e(TAG, "Cannot register device without an authenticated staff account.")
            return
        }

        stopListening()
        val deviceId = getDeviceId(context)
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val appVersion = UpdateChecker.getInstalledVersionName(context)

        val firestore = FirebaseFirestore.getInstance()
        val deviceRef = firestore.collection("devices").document(deviceId)

        val deviceData = hashMapOf(
            "deviceId" to deviceId,
            "deviceModel" to deviceModel,
            "appVersion" to appVersion,
            "lastActive" to System.currentTimeMillis(),
            "ownerUid" to userId
        )

        deviceRef.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                deviceData["isBlocked"] = false
                deviceData["closeRequested"] = false
                deviceRef.set(deviceData)
                    .addOnSuccessListener { attachListener(deviceRef) }
                    .addOnFailureListener { error -> Log.e(TAG, "Could not register device.", error) }
            } else if (snapshot.getString("ownerUid").let { it == null || it == userId }) {
                deviceRef.update(
                    "lastActive", System.currentTimeMillis(),
                    "appVersion", appVersion,
                    "ownerUid", userId
                ).addOnSuccessListener { attachListener(deviceRef) }
                    .addOnFailureListener { error -> Log.e(TAG, "Could not update device status.", error) }
            } else {
                Log.e(TAG, "This device is already registered to a different staff account.")
            }
        }.addOnFailureListener { error ->
            Log.e(TAG, "Could not read device registration.", error)
        }
    }

    private fun attachListener(deviceRef: com.google.firebase.firestore.DocumentReference) {
        listenerRegistration?.remove()
        listenerRegistration = deviceRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Device snapshot error", error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val blocked = snapshot.getBoolean("isBlocked") ?: false
                _isDeviceBlocked.value = blocked
                val closeRequested = snapshot.getBoolean("closeRequested") ?: false
                _closeRequested.value = closeRequested
            }
        }
    }

    fun stopListening() {
        listenerRegistration?.remove()
        listenerRegistration = null
        _isDeviceBlocked.value = false
        _closeRequested.value = false
    }
}