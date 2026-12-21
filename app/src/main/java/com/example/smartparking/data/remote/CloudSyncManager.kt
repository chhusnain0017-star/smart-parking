package com.example.smartparking.data.remote

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.local.ImageStorageManager
import com.example.smartparking.data.model.ParkingSessionEntity
import com.example.smartparking.data.model.VehicleEntity
import com.example.smartparking.data.model.VehiclePhotoEntity
import com.example.smartparking.util.VehicleNumberNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

object CloudSyncManager {

    private const val TAG = "CloudSyncManager"
    private const val SYNC_ENDPOINT = "https://reqres.in/api/collections/sessions/records"
    private const val API_KEY = "pro_2d47475b1144c74a4e812894f7cfdf86fa7835aca1078eb4ff2724395c6a6dd8"

    private val _syncStatus = MutableStateFlow<SyncState>(SyncState.Idle)
    val syncStatus: StateFlow<SyncState> = _syncStatus.asStateFlow()

    private val recordIdMap = ConcurrentHashMap<String, String>() // normalizedNumber -> recordId
    private var isSyncLoopRunning = false

    fun startRealtimeCloudSync(context: Context) {
        if (isSyncLoopRunning) return
        isSyncLoopRunning = true

        CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    pullLatestFromCloud(context)
                } catch (e: Exception) {
                    Log.e(TAG, "Cloud sync loop error", e)
                }
                delay(3000) // Polls every 3 seconds for instant multi-phone live updates
            }
        }
    }

    suspend fun forceSync(context: Context) {
        withContext(Dispatchers.IO) {
            try {
                _syncStatus.value = SyncState.Syncing
                pullLatestFromCloud(context)
            } catch (e: Exception) {
                Log.e(TAG, "Force sync error", e)
            }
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
        withContext(Dispatchers.IO) {
            try {
                _syncStatus.value = SyncState.Syncing

                val normalized = VehicleNumberNormalizer.normalize(rawVehicleNumber)
                val display = VehicleNumberNormalizer.formatDisplay(rawVehicleNumber)

                val base64Photos = photoPaths.mapNotNull { path ->
                    encodeFileToBase64(path)
                }

                val innerData = JSONObject().apply {
                    put("sessionId", sessionId)
                    put("normalizedNumber", normalized)
                    put("displayNumber", display)
                    put("location", location)
                    put("slotNumber", slotNumber)
                    put("entryDateTime", entryDateTime)
                    put("status", status)
                    put("notes", notes)
                    put("photos", JSONArray(base64Photos))
                    put("updatedAt", System.currentTimeMillis())
                }

                val payload = JSONObject().apply {
                    put("data", innerData)
                }

                // If record ID is not in memory cache, query remote list to find if record already exists
                var existingRecordId = recordIdMap[normalized]
                if (existingRecordId.isNullOrBlank()) {
                    existingRecordId = findRemoteRecordIdByNormalized(normalized)
                }

                if (!existingRecordId.isNullOrBlank()) {
                    recordIdMap[normalized] = existingRecordId
                    val url = URL("$SYNC_ENDPOINT/$existingRecordId")
                    val connection = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "PUT"
                        setRequestProperty("x-api-key", API_KEY)
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        doOutput = true
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    OutputStreamWriter(connection.outputStream, "UTF-8").use {
                        it.write(payload.toString())
                        it.flush()
                    }
                    val code = connection.responseCode
                    Log.d(TAG, "PUT record $existingRecordId response code: $code")
                    connection.disconnect()
                    _syncStatus.value = SyncState.Success("Cloud Synced (Vehicle $display)")
                } else {
                    val url = URL(SYNC_ENDPOINT)
                    val connection = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        setRequestProperty("x-api-key", API_KEY)
                        setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                        doOutput = true
                        connectTimeout = 8000
                        readTimeout = 8000
                    }
                    OutputStreamWriter(connection.outputStream, "UTF-8").use {
                        it.write(payload.toString())
                        it.flush()
                    }

                    val code = connection.responseCode
                    if (code == 200 || code == 201) {
                        val responseStr = InputStreamReader(connection.inputStream, "UTF-8").use { it.readText() }
                        val rootObj = JSONObject(responseStr)
                        val createdData = rootObj.optJSONObject("data")
                        val newRecordId = createdData?.optString("id") ?: rootObj.optString("id")
                        if (newRecordId.isNotBlank()) {
                            recordIdMap[normalized] = newRecordId
                        }
                        _syncStatus.value = SyncState.Success("Cloud Synced (Vehicle $display)")
                    } else {
                        _syncStatus.value = SyncState.Error("Cloud response HTTP $code")
                    }
                    connection.disconnect()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to push session to cloud", e)
                _syncStatus.value = SyncState.Error("Push error: ${e.localizedMessage ?: "Network error"}")
            }
        }
    }

    private fun findRemoteRecordIdByNormalized(normalized: String): String? {
        return try {
            val url = URL(SYNC_ENDPOINT)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("x-api-key", API_KEY)
                connectTimeout = 6000
                readTimeout = 6000
            }

            if (connection.responseCode == 200) {
                val responseText = InputStreamReader(connection.inputStream, "UTF-8").use { it.readText() }
                connection.disconnect()

                if (responseText.isNotBlank() && responseText != "null") {
                    val rootObj = JSONObject(responseText)
                    val recordsArray = rootObj.optJSONArray("data") ?: JSONArray()

                    for (i in 0 until recordsArray.length()) {
                        val recordObj = recordsArray.optJSONObject(i) ?: continue
                        val recId = recordObj.optString("id")
                        val dataObj = recordObj.optJSONObject("data") ?: continue
                        val norm = dataObj.optString("normalizedNumber")

                        if (norm == normalized && recId.isNotBlank()) {
                            return recId
                        }
                    }
                }
            } else {
                connection.disconnect()
            }
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private suspend fun pullLatestFromCloud(context: Context) {
        val url = URL(SYNC_ENDPOINT)
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            setRequestProperty("x-api-key", API_KEY)
            connectTimeout = 8000
            readTimeout = 8000
        }

        val responseCode = connection.responseCode
        if (responseCode == 200) {
            val responseText = InputStreamReader(connection.inputStream, "UTF-8").use { it.readText() }
            connection.disconnect()

            if (responseText.isBlank() || responseText == "null") {
                _syncStatus.value = SyncState.Success("Cloud Live (0 remote records)")
                return
            }

            val rootObj = JSONObject(responseText)
            val recordsArray = rootObj.optJSONArray("data") ?: JSONArray()
            val db = AppDatabase.getInstance(context)
            val vehicleDao = db.vehicleDao()
            val sessionDao = db.parkingSessionDao()
            val photoDao = db.vehiclePhotoDao()

            var fetchedCount = 0

            for (i in 0 until recordsArray.length()) {
                val recordObj = recordsArray.optJSONObject(i) ?: continue
                val recordId = recordObj.optString("id")
                val dataObj = recordObj.optJSONObject("data") ?: continue

                val normalized = dataObj.optString("normalizedNumber")
                val display = dataObj.optString("displayNumber", normalized)
                val location = dataObj.optString("location")
                val slotNumber = dataObj.optString("slotNumber")
                val entryDateTime = dataObj.optLong("entryDateTime", System.currentTimeMillis())
                val status = dataObj.optString("status", ParkingSessionEntity.STATUS_PENDING)
                val notes = dataObj.optString("notes")
                val photosJsonArray = dataObj.optJSONArray("photos")

                if (normalized.isBlank()) continue
                if (recordId.isNotBlank()) {
                    recordIdMap[normalized] = recordId
                }

                // Check or insert vehicle in Room DB
                val vehicle = vehicleDao.getVehicleByNormalizedNumber(normalized)
                val vehicleId = if (vehicle != null) {
                    vehicle.id
                } else {
                    val newVehicle = VehicleEntity(
                        normalizedVehicleNumber = normalized,
                        displayVehicleNumber = display
                    )
                    vehicleDao.insertVehicle(newVehicle)
                }

                val activeSession = sessionDao.getActivePendingSessionForVehicle(vehicleId)

                if (status == ParkingSessionEntity.STATUS_PENDING) {
                    if (activeSession == null) {
                        // Insert new active pending session
                        val newSession = ParkingSessionEntity(
                            vehicleId = vehicleId,
                            parkingLocation = location,
                            slotNumber = slotNumber,
                            entryDateTime = entryDateTime,
                            status = status,
                            notes = notes
                        )
                        val newSessionId = sessionDao.insertSession(newSession)

                        // Decode Base64 images and save to local storage
                        if (photosJsonArray != null) {
                            val photoEntities = mutableListOf<VehiclePhotoEntity>()
                            for (p in 0 until photosJsonArray.length()) {
                                val base64Str = photosJsonArray.optString(p)
                                val bitmap = decodeBase64ToBitmap(base64Str)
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
                            if (photoEntities.isNotEmpty()) {
                                photoDao.insertPhotos(photoEntities)
                            }
                        }
                    } else {
                        // Update existing active session if location/slot/notes changed on another device
                        val updatedSession = activeSession.session.copy(
                            parkingLocation = location,
                            slotNumber = slotNumber,
                            entryDateTime = entryDateTime,
                            notes = notes
                        )
                        sessionDao.updateSession(updatedSession)
                    }
                } else if (status == ParkingSessionEntity.STATUS_COMPLETED && activeSession != null) {
                    // Sync completion status from cloud if removed on another device
                    val updatedSession = activeSession.session.copy(
                        status = ParkingSessionEntity.STATUS_COMPLETED,
                        removalDateTime = System.currentTimeMillis(),
                        notes = notes
                    )
                    sessionDao.updateSession(updatedSession)
                }
                fetchedCount++
            }

            _syncStatus.value = SyncState.Success("Cloud Live ($fetchedCount records synced)")
        } else {
            connection.disconnect()
            _syncStatus.value = SyncState.Error("Cloud HTTP $responseCode")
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

            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 55, baos)
            val bytes = baos.toByteArray()
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun decodeBase64ToBitmap(base64Str: String): Bitmap? {
        return try {
            val decodedBytes = Base64.decode(base64Str, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}