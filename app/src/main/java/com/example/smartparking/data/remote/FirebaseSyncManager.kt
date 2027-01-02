package com.example.smartparking.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.local.ImageStorageManager
import com.example.smartparking.data.model.ContractorEntity
import com.example.smartparking.data.model.ParkingSessionEntity
import com.example.smartparking.data.model.VehicleEntity
import com.example.smartparking.data.model.VehiclePhotoEntity
import com.example.smartparking.util.VehicleNumberNormalizer
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FirebaseSyncManager {

    private const val TAG = "FirebaseSyncManager"
    private const val COLLECTION_SESSIONS = "parking_sessions"
    private const val COLLECTION_CONTRACTORS = "contractors"

    private var listenerRegistration: ListenerRegistration? = null
    private var contractorListenerRegistration: ListenerRegistration? = null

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

    fun stopRealtimeListener() {
        listenerRegistration?.remove()
        listenerRegistration = null

        contractorListenerRegistration?.remove()
        contractorListenerRegistration = null
    }

    suspend fun uploadPhotoToStorage(localFilePath: String): String? {
        val file = File(localFilePath)
        if (!file.exists()) return null

        return try {
            val storageRef = FirebaseStorage.getInstance().reference
            val photoRef = storageRef.child("vehicle_photos/${System.currentTimeMillis()}_${file.name}")
            val fileUri = Uri.fromFile(file)

            photoRef.putFile(fileUri).await()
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
        photoUrls: List<String>,
        localPhotoPaths: List<String> = emptyList(),
        ownerInfo: String = ""
    ) {
        try {
            val firestore = FirebaseFirestore.getInstance()

            val base64Photos = localPhotoPaths.mapNotNull { path ->
                encodeFileToBase64(path)
            }

            val formattedVehicleNumber = VehicleNumberNormalizer.formatDisplay(rawVehicleNumber)
            val normalizedNum = VehicleNumberNormalizer.normalize(rawVehicleNumber)

            if (status == ParkingSessionEntity.STATUS_PENDING && normalizedNum.isNotBlank()) {
                try {
                    val existingDocs = firestore.collection(COLLECTION_SESSIONS)
                        .whereEqualTo("normalizedNumber", normalizedNum)
                        .whereEqualTo("status", ParkingSessionEntity.STATUS_PENDING)
                        .get()
                        .await()

                    for (oldDoc in existingDocs.documents) {
                        if (oldDoc.id != firestoreId) {
                            firestore.collection(COLLECTION_SESSIONS)
                                .document(oldDoc.id)
                                .update("status", ParkingSessionEntity.STATUS_COMPLETED, "removalDateTime", System.currentTimeMillis())
                                .await()
                            Log.d(TAG, "Anti-duplicate: Closed older pending session ${oldDoc.id} for vehicle $normalizedNum")
                        }
                    }
                } catch (ex: Exception) {
                    Log.e(TAG, "Anti-duplicate query error", ex)
                }
            }

            val sessionData = hashMapOf(
                "firestoreId" to firestoreId,
                "vehicleNumber" to formattedVehicleNumber,
                "normalizedNumber" to normalizedNum,
                "location" to location,
                "slotNumber" to slotNumber,
                "entryDateTime" to entryDateTime,
                "status" to status,
                "notes" to notes,
                "ownerInfo" to ownerInfo,
                "photoUrls" to photoUrls,
                "base64Photos" to base64Photos,
                "lastUpdated" to System.currentTimeMillis()
            )

            firestore.collection(COLLECTION_SESSIONS)
                .document(firestoreId)
                .set(sessionData)
                .await()

            Log.d(TAG, "Session synced to Firestore: $firestoreId with ownerInfo: $ownerInfo")
        } catch (e: Exception) {
            Log.e(TAG, "Firestore sync failed", e)
        }
    }

    suspend fun deleteSessionFromFirestore(firestoreId: String) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.collection(COLLECTION_SESSIONS)
                .document(firestoreId)
                .delete()
                .await()
            Log.d(TAG, "Session deleted permanently from Firestore: $firestoreId")
        } catch (e: Exception) {
            Log.e(TAG, "Firestore delete failed for $firestoreId", e)
        }
    }

    suspend fun syncContractorToFirestore(
        firestoreId: String = System.currentTimeMillis().toString(),
        companyName: String,
        noOfWorkers: Int,
        workDescription: String,
        workLocation: String,
        focalPerson: String,
        contactNumber: String,
        timeIn: Long = System.currentTimeMillis(),
        timeOut: Long? = null,
        status: String = ContractorEntity.STATUS_ACTIVE,
        entryDateStr: String = ""
    ) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            val dateStr = entryDateStr.ifBlank { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timeIn)) }

            val data = hashMapOf(
                "firestoreId" to firestoreId,
                "companyName" to companyName,
                "noOfWorkers" to noOfWorkers,
                "workDescription" to workDescription,
                "workLocation" to workLocation,
                "focalPerson" to focalPerson,
                "contactNumber" to contactNumber,
                "timeIn" to timeIn,
                "timeOut" to timeOut,
                "status" to status,
                "entryDateStr" to dateStr,
                "lastUpdated" to System.currentTimeMillis()
            )

            firestore.collection(COLLECTION_CONTRACTORS)
                .document(firestoreId)
                .set(data)
                .await()

            Log.d(TAG, "Contractor synced to Firestore: $firestoreId")
        } catch (e: Exception) {
            Log.e(TAG, "Contractor sync failed", e)
        }
    }

    suspend fun deleteContractorFromFirestore(firestoreId: String) {
        try {
            val firestore = FirebaseFirestore.getInstance()
            firestore.collection(COLLECTION_CONTRACTORS)
                .document(firestoreId)
                .delete()
                .await()
            Log.d(TAG, "Contractor deleted from Firestore: $firestoreId")
        } catch (e: Exception) {
            Log.e(TAG, "Contractor delete failed for $firestoreId", e)
        }
    }

    private fun startRealtimeListener(context: Context) {
        stopRealtimeListener()

        try {
            val firestore = FirebaseFirestore.getInstance()
            val db = AppDatabase.getInstance(context)

            // 1. Parking Sessions Listener
            listenerRegistration = firestore.collection(COLLECTION_SESSIONS)
                .addSnapshotListener { snapshots, e ->
                    if (e != null) {
                        Log.e(TAG, "Realtime listener error", e)
                        return@addSnapshotListener
                    }

                    if (snapshots != null) {
                        CoroutineScope(Dispatchers.IO).launch {
                            val vehicleDao = db.vehicleDao()
                            val sessionDao = db.parkingSessionDao()
                            val photoDao = db.vehiclePhotoDao()

                            for (change in snapshots.documentChanges) {
                                val doc = change.document
                                val docId = doc.id
                                val firestoreId = doc.getString("firestoreId") ?: docId

                                val rawVehicleNumber = doc.getString("vehicleNumber") ?: doc.getString("normalizedNumber") ?: docId
                                val normalizedNumber = doc.getString("normalizedNumber")
                                    ?.ifBlank { null }
                                    ?: VehicleNumberNormalizer.normalize(rawVehicleNumber)
                                val displayVehicleNumber = doc.getString("vehicleNumber")
                                    ?.ifBlank { null }
                                    ?: VehicleNumberNormalizer.formatDisplay(rawVehicleNumber)

                                val location = doc.getString("location") ?: ""
                                val slotNumber = doc.getString("slotNumber") ?: ""
                                val entryDateTime = doc.getLong("entryDateTime") ?: System.currentTimeMillis()
                                val status = doc.getString("status") ?: ParkingSessionEntity.STATUS_PENDING
                                val notes = doc.getString("notes") ?: ""
                                val ownerInfo = doc.getString("ownerInfo") ?: ""

                                @Suppress("UNCHECKED_CAST")
                                val photoUrls = doc.get("photoUrls") as? List<String> ?: emptyList()
                                @Suppress("UNCHECKED_CAST")
                                val base64Photos = doc.get("base64Photos") as? List<String> ?: emptyList()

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

                                val allSessions = sessionDao.getAllSessionsForVehicle(vehicleId)
                                val activePendingSession = allSessions.firstOrNull { it.session.status == ParkingSessionEntity.STATUS_PENDING }

                                if (change.type == DocumentChange.Type.REMOVED) {
                                    allSessions.forEach { sessionDao.deleteSession(it.session.id) }
                                    continue
                                }

                                if (status == ParkingSessionEntity.STATUS_COMPLETED) {
                                    if (activePendingSession != null) {
                                        val updatedSession = activePendingSession.session.copy(
                                            status = ParkingSessionEntity.STATUS_COMPLETED,
                                            removalDateTime = System.currentTimeMillis(),
                                            notes = notes,
                                            ownerInfo = ownerInfo
                                        )
                                        sessionDao.updateSession(updatedSession)
                                    }
                                } else if (status == ParkingSessionEntity.STATUS_PENDING) {
                                    if (activePendingSession == null) {
                                        val newSession = ParkingSessionEntity(
                                            vehicleId = vehicleId,
                                            parkingLocation = location,
                                            slotNumber = slotNumber,
                                            entryDateTime = entryDateTime,
                                            status = status,
                                            notes = notes,
                                            ownerInfo = ownerInfo
                                        )
                                        val newSessionId = sessionDao.insertSession(newSession)

                                        val photoEntities = mutableListOf<VehiclePhotoEntity>()

                                        for (b64 in base64Photos) {
                                            val bitmap = decodeBase64ToBitmap(b64)
                                            if (bitmap != null) {
                                                val localPath = ImageStorageManager.saveBitmap(context, bitmap)
                                                if (localPath != null) {
                                                    photoEntities.add(
                                                        VehiclePhotoEntity(
                                                            parkingSessionId = newSessionId,
                                                            localImagePath = localPath
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        for (url in photoUrls) {
                                            if ((url.startsWith("http://") || url.startsWith("https://")) &&
                                                photoEntities.none { it.localImagePath == url }
                                            ) {
                                                photoEntities.add(
                                                    VehiclePhotoEntity(
                                                        parkingSessionId = newSessionId,
                                                        localImagePath = url
                                                    )
                                                )
                                            }
                                        }

                                        if (photoEntities.isNotEmpty()) {
                                            photoDao.insertPhotos(photoEntities)
                                        }
                                    } else {
                                        val updatedSession = activePendingSession.session.copy(
                                            parkingLocation = location,
                                            slotNumber = slotNumber,
                                            entryDateTime = entryDateTime,
                                            notes = notes,
                                            ownerInfo = ownerInfo
                                        )
                                        sessionDao.updateSession(updatedSession)
                                    }
                                }
                            }
                        }
                    }
                }

            // 2. Contractors Listener
            contractorListenerRegistration = firestore.collection(COLLECTION_CONTRACTORS)
                .addSnapshotListener { snapshots, e ->
                    if (e != null) {
                        Log.e(TAG, "Contractors listener error", e)
                        return@addSnapshotListener
                    }

                    if (snapshots != null) {
                        CoroutineScope(Dispatchers.IO).launch {
                            val contractorDao = db.contractorDao()
                            for (change in snapshots.documentChanges) {
                                val doc = change.document
                                val firestoreId = doc.id

                                if (change.type == DocumentChange.Type.REMOVED) {
                                    val existing = contractorDao.getContractorByFirestoreId(firestoreId)
                                    if (existing != null) contractorDao.deleteContractor(existing.id)
                                    continue
                                }

                                val companyName = doc.getString("companyName") ?: ""
                                val noOfWorkers = doc.getLong("noOfWorkers")?.toInt() ?: 1
                                val workDescription = doc.getString("workDescription") ?: ""
                                val workLocation = doc.getString("workLocation") ?: ""
                                val focalPerson = doc.getString("focalPerson") ?: ""
                                val contactNumber = doc.getString("contactNumber") ?: ""
                                val timeIn = doc.getLong("timeIn") ?: System.currentTimeMillis()
                                val timeOut = doc.getLong("timeOut")
                                val status = doc.getString("status") ?: ContractorEntity.STATUS_ACTIVE
                                val entryDateStr = doc.getString("entryDateStr") ?: ""

                                val existing = contractorDao.getContractorByFirestoreId(firestoreId)
                                val contractor = ContractorEntity(
                                    id = existing?.id ?: 0,
                                    firestoreId = firestoreId,
                                    companyName = companyName,
                                    noOfWorkers = noOfWorkers,
                                    workDescription = workDescription,
                                    workLocation = workLocation,
                                    focalPerson = focalPerson,
                                    contactNumber = contactNumber,
                                    timeIn = timeIn,
                                    timeOut = timeOut,
                                    status = status,
                                    entryDateStr = entryDateStr
                                )
                                contractorDao.insertContractor(contractor)
                            }
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Error attaching realtime listener", e)
        }
    }

    private fun encodeFileToBase64(filePath: String): String? {
        return try {
            val file = File(filePath)
            if (!file.exists()) return null

            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, options)

            var inSampleSize = 1
            val reqWidth = 400
            val reqHeight = 400
            if (options.outHeight > reqHeight || options.outWidth > reqWidth) {
                val halfHeight = options.outHeight / 2
                val halfWidth = options.outWidth / 2
                while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                    inSampleSize *= 2
                }
            }

            val decodeOptions = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
            }

            val bitmap = BitmapFactory.decodeFile(file.absolutePath, decodeOptions) ?: return null
            val outputStream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 60, outputStream)
            val byteArray = outputStream.toByteArray()
            Base64.encodeToString(byteArray, Base64.NO_WRAP)
        } catch (e: Exception) {
            Log.e(TAG, "Error encoding Base64 photo", e)
            null
        }
    }

    private fun decodeBase64ToBitmap(base64Str: String): Bitmap? {
        return try {
            val decodedBytes = Base64.decode(base64Str, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            Log.e(TAG, "Error decoding Base64 string", e)
            null
        }
    }
}