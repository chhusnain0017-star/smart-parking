package com.example.smartparking.util

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DeviceManager {
    private const val TAG = "DeviceManager"

    private val _isDeviceBlocked = MutableStateFlow(false)
    val isDeviceBlocked: StateFlow<Boolean> = _isDeviceBlocked.asStateFlow()

    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN_DEVICE"
    }

    fun registerAndListenDevice(context: Context) {
        val deviceId = getDeviceId(context)
        val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
        val appVersion = UpdateChecker.getInstalledVersionName(context)

        val firestore = FirebaseFirestore.getInstance()
        val deviceRef = firestore.collection("devices").document(deviceId)

        val deviceData = hashMapOf(
            "deviceId" to deviceId,
            "deviceModel" to deviceModel,
            "appVersion" to appVersion,
            "lastActive" to System.currentTimeMillis()
        )

        deviceRef.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                deviceData["isBlocked"] = false
                deviceRef.set(deviceData)
            } else {
                deviceRef.update("lastActive", System.currentTimeMillis(), "appVersion", appVersion)
            }
        }

        deviceRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Device snapshot error", error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val blocked = snapshot.getBoolean("isBlocked") ?: false
                _isDeviceBlocked.value = blocked
            }
        }
    }
}