package com.example.smartparking.data.remote

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.model.ParkingSessionEntity
import com.example.smartparking.data.model.VehicleEntity
import com.example.smartparking.data.model.VehiclePhotoEntity
import com.example.smartparking.util.VehicleNumberNormalizer
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.File

object FirebaseSyncManager {

    private const val TAG = "FirebaseSyncManager"
    private const val COLLECTION_SESSIONS = "parking_sessions"

    private var listenerRegistration: ListenerRegistration? = null

    fun initialize(context: Context) {
        try {
            val auth = FirebaseAuth.getInstance()
            if (auth.currentUser == null) {
                auth.signInAnonymously()
                    .addOnSuccessListener {
                        Log.d(TAG, "Firebase Anonymous Auth Success: ${it.user?.uid}")
                        startRealtimeListener(context)
                    }
                    .addOnFailureListener { e ->
                        Log.e(TAG, "Firebase Anonymous Auth Failed", e)
                        startRealtimeListener(context)
                    }
            } else {
                startRealtimeListener(context)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Init Exception", e)
            startRealtimeListener(context)
        }
    }

    suspend fun uploadPhotoToStorage(localFilePath: String): String? {
        val file = File(localFilePath)
        if (!file.exists()) return null

        return try {
            val storageRef = FirebaseStorage.getInstance().reference
            val photoRef = storageRef.child("vehicle_photos/${System.currentTimeMillis()}_${file.name}")
            val fileUri = Uri.fromFile(file)

            val uploadTask = photoRef.putFile(fileUri).await()
            val downloadUrl = photoRef.downloadUrl.await().toString()
            Log.d(TAG, "Photo Uploaded Successfully: $downloadUrl")
            downloadUrl
        } catch (e: Exception) {
            Log.e(TAG, "Photo Upload Failed", e)
            null
        }
    }

    suspend fun syncSessionToFirestore(
        firestoreId: String = System.currentTimeMillis().toString(),
        rawVehicleNumber: String,
        location: String,
        slotNumber: String,
        entryDateTime: Long,
        status: String,
        notes: String,
        photoUrls: List<String>
    ) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val sessionData = hashMapOf(
                "firestoreId" to firestoreId,
                "vehicleNumber" to VehicleNumberNormalizer.formatDisplay(rawVehicleNumber),
                "normalizedNumber" to VehicleNumberNormalizer.normalize(rawVehicleNumber),
                "location" to location,
                "slotNumber" to slotNumber,
                "entryDateTime" to entryDateTime,
                "status" to status,
                "notes" to notes,
                "photoUrls" to photoUrls,
                "lastUpdated" to System.currentTimeMillis()
            )

            firestore.collection(COLLECTION_SESSIONS)
                .document(firestoreId)
                .set(sessionData)
                .await()

            Log.d(TAG, "Session synced to Firestore: $firestoreId")
        } catch (e: Exception) {
            Log.e(TAG, "Firestore sync failed", e)
        }
    }

    private fun startRealtimeListener(context: Context) {
        if (listenerRegistration != null) return

        try {
            val firestore = FirebaseFirestore.getInstance()
            val db = AppDatabase.getInstance(context)

            listenerRegistration = firestore.collection(COLLECTION_SESSIONS)
                .addSnapshotListener { snapshots, e ->
                    if (e != null) {
                        Log.e(TAG, "Realtime listener error", e)
                        return@addSnapshotListener
                    }

                    if (snapshots != null && !snapshots.isEmpty) {
                        CoroutineScope(Dispatchers.IO).launch {
                            val vehicleDao = db.vehicleDao()
                            val sessionDao = db.parkingSessionDao()
                            val photoDao = db.vehiclePhotoDao()

                            for (doc in snapshots.documents) {
                                val normalizedNumber = doc.getString("normalizedNumber") ?: continue
                                val displayVehicleNumber = doc.getString("vehicleNumber") ?: normalizedNumber
                                val location = doc.getString("location") ?: ""
                                val slotNumber = doc.getString("slotNumber") ?: ""
                                val entryDateTime = doc.getLong("entryDateTime") ?: System.currentTimeMillis()
                                val status = doc.getString("status") ?: ParkingSessionEntity.STATUS_PENDING
                                val notes = doc.getString("notes") ?: ""
                                @Suppress("UNCHECKED_CAST")
                                val photoUrls = doc.get("photoUrls") as? List<String> ?: emptyList()

                                // Get or insert vehicle locally
                                var vehicle = vehicleDao.getVehicleByNormalizedNumber(normalizedNumber)
                                val vehicleId = if (vehicle != null) {
                                    vehicle.id
                                } else {
                                    val newVehicle = VehicleEntity(
                                        normalizedVehicleNumber = normalizedNumber,
                                        displayVehicleNumber = displayVehicleNumber
                                    )
                                    vehicleDao.insertVehicle(newVehicle)
                                }

                                // Check if active session exists locally
                                val activeSession = sessionDao.getActivePendingSessionForVehicle(vehicleId)
                                if (status == ParkingSessionEntity.STATUS_PENDING) {
                                    if (activeSession == null) {
                                        val newSession = ParkingSessionEntity(
                                            vehicleId = vehicleId,
                                            parkingLocation = location,
                                            slotNumber = slotNumber,
                                            entryDateTime = entryDateTime,
                                            status = status,
                                            notes = notes
                                        )
                                        val newSessionId = sessionDao.insertSession(newSession)

                                        if (photoUrls.isNotEmpty()) {
                                            val photoEntities = photoUrls.map { url ->
                                                VehiclePhotoEntity(
                                                    parkingSessionId = newSessionId,
                                                    localImagePath = url
                                                )
                                            }
                                            photoDao.insertPhotos(photoEntities)
                                        }
                                    } else {
                                        // Update active session details
                                        val updatedSession = activeSession.session.copy(
                                            parkingLocation = location,
                                            slotNumber = slotNumber,
                                            entryDateTime = entryDateTime,
                                            notes = notes
                                        )
                                        sessionDao.updateSession(updatedSession)
                                    }
                                } else if (status == ParkingSessionEntity.STATUS_COMPLETED && activeSession != null) {
                                    val updatedSession = activeSession.session.copy(
                                        status = ParkingSessionEntity.STATUS_COMPLETED,
                                        removalDateTime = System.currentTimeMillis(),
                                        notes = notes
                                    )
                                    sessionDao.updateSession(updatedSession)
                                }
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error attaching realtime listener", e)
        }
    }
}