package com.example.smartparking.util

import android.content.Context
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.example.smartparking.data.local.PreferencesManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object DeviceManager {
    private const val TAG = "DeviceManager"

    private val _isDeviceBlocked = MutableStateFlow(false)
    val isDeviceBlocked: StateFlow<Boolean> = _isDeviceBlocked.asStateFlow()

    private val _allowParking = MutableStateFlow(true)
    val allowParking: StateFlow<Boolean> = _allowParking.asStateFlow()

    private val _allowContractor = MutableStateFlow(true)
    val allowContractor: StateFlow<Boolean> = _allowContractor.asStateFlow()

    private val _closeRequested = MutableStateFlow(false)
    val closeRequested: StateFlow<Boolean> = _closeRequested.asStateFlow()

    private var listenerRegistration: ListenerRegistration? = null

    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "UNKNOWN_DEVICE"
    }

    fun registerAndListenDevice(context: Context, userName: String = "", staffId: String = "") {
        val prefs = PreferencesManager(context)
        val finalName = userName.ifBlank { prefs.staffName }
        val finalStaffId = staffId.ifBlank { prefs.staffId }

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
            "userName" to finalName,
            "staffId" to finalStaffId,
            "lastActive" to System.currentTimeMillis()
        )

        deviceRef.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                deviceData["isBlocked"] = false
                deviceData["allowParking"] = true
                deviceData["allowContractor"] = true
                deviceData["closeRequested"] = false
                deviceRef.set(deviceData)
                    .addOnSuccessListener { attachListener(deviceRef) }
                    .addOnFailureListener { error -> Log.e(TAG, "Could not register device.", error) }
            } else {
                deviceRef.update(
                    "lastActive", System.currentTimeMillis(),
                    "appVersion", appVersion,
                    "userName", finalName,
                    "staffId", finalStaffId
                ).addOnSuccessListener { attachListener(deviceRef) }
                    .addOnFailureListener { error -> Log.e(TAG, "Could not update device status.", error) }
            }
        }.addOnFailureListener { error ->
            Log.e(TAG, "Could not read device registration.", error)
        }
    }

    private fun attachListener(deviceRef: DocumentReference) {
        listenerRegistration?.remove()
        listenerRegistration = deviceRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Device snapshot error", error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val blocked = snapshot.getBoolean("isBlocked") ?: false
                _isDeviceBlocked.value = blocked

                val allowP = snapshot.getBoolean("allowParking") ?: true
                _allowParking.value = allowP

                val allowC = snapshot.getBoolean("allowContractor") ?: true
                _allowContractor.value = allowC

                val closeRequested = snapshot.getBoolean("closeRequested") ?: false
                _closeRequested.value = closeRequested
            }
        }
    }

    fun stopListening() {
        listenerRegistration?.remove()
        listenerRegistration = null
        _isDeviceBlocked.value = false
        _allowParking.value = true
        _allowContractor.value = true
        _closeRequested.value = false
    }
}