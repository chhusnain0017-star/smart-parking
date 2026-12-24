package com.example.smartparking.data.repository

import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.data.model.DashboardStats
import com.example.smartparking.data.model.FullParkingSession
import com.example.smartparking.data.model.ParkingSessionEntity
import com.example.smartparking.data.model.RegisterCheckResult
import com.example.smartparking.data.model.VehicleEntity
import com.example.smartparking.data.model.VehiclePhotoEntity
import com.example.smartparking.data.remote.CloudSyncManager
import com.example.smartparking.data.remote.FirebaseSyncManager
import com.example.smartparking.util.DateTimeFormatter
import com.example.smartparking.util.VehicleNumberNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar

class ParkingRepository(
    private val database: AppDatabase,
    private val preferencesManager: PreferencesManager
) {
    private val vehicleDao = database.vehicleDao()
    private val sessionDao = database.parkingSessionDao()
    private val photoDao = database.vehiclePhotoDao()

    suspend fun checkVehicleRegistration(
        rawVehicleNumber: String,
        bypassRepeatCheck: Boolean = false
    ): RegisterCheckResult {
        val normalized = VehicleNumberNormalizer.normalize(rawVehicleNumber)
        if (normalized.isBlank()) {
            return RegisterCheckResult.Error("Please enter a valid vehicle registration number.")
        }

        val existingVehicle = vehicleDao.getVehicleByNormalizedNumber(normalized)
        if (existingVehicle != null) {
            // Check if there is an active pending session
            val activeSession = sessionDao.getActivePendingSessionForVehicle(existingVehicle.id)
            if (activeSession != null) {
                return RegisterCheckResult.AlreadyPending(activeSession)
            }

            // Check if repeat vehicle alerts are enabled and previous sessions exist
            if (!bypassRepeatCheck && preferencesManager.repeatAlertsEnabled) {
                val previousSessions = sessionDao.getAllSessionsForVehicle(existingVehicle.id)
                if (previousSessions.isNotEmpty()) {
                    return RegisterCheckResult.RepeatVehicleDetected(existingVehicle, previousSessions)
                }
            }
        }

        return RegisterCheckResult.Success(0L)
    }

    suspend fun registerNewParkingSession(
        rawVehicleNumber: String,
        location: String,
        slotNumber: String,
        entryDateTime: Long,
        notes: String,
        photoPaths: List<String>
    ): Long {
        val normalized = VehicleNumberNormalizer.normalize(rawVehicleNumber)
        val display = VehicleNumberNormalizer.formatDisplay(rawVehicleNumber)

        val existingVehicle = vehicleDao.getVehicleByNormalizedNumber(normalized)
        val vehicleId = if (existingVehicle != null) {
            existingVehicle.id
        } else {
            val newVehicle = VehicleEntity(
                normalizedVehicleNumber = normalized,
                displayVehicleNumber = display
            )
            vehicleDao.insertVehicle(newVehicle)
        }

        val session = ParkingSessionEntity(
            vehicleId = vehicleId,
            parkingLocation = location.trim(),
            slotNumber = slotNumber.trim(),
            entryDateTime = entryDateTime,
            status = ParkingSessionEntity.STATUS_PENDING,
            notes = notes.trim()
        )

        val sessionId = sessionDao.insertSession(session)

        if (photoPaths.isNotEmpty()) {
            val photoEntities = photoPaths.map { path ->
                VehiclePhotoEntity(
                    parkingSessionId = sessionId,
                    localImagePath = path
                )
            }
            photoDao.insertPhotos(photoEntities)
        }

        // Instant Multi-Phone Cloud Sync in Background
        CoroutineScope(Dispatchers.IO).launch {
            // Zero-Config Cloud Realtime DB Sync
            CloudSyncManager.pushSessionToCloud(
                sessionId = sessionId,
                rawVehicleNumber = rawVehicleNumber,
                location = location,
                slotNumber = slotNumber,
                entryDateTime = entryDateTime,
                status = ParkingSessionEntity.STATUS_PENDING,
                notes = notes,
                photoPaths = photoPaths
            )

            // Firebase Storage & Firestore Sync
            val cloudPhotoUrls = photoPaths.mapNotNull { localPath ->
                FirebaseSyncManager.uploadPhotoToStorage(localPath) ?: localPath
            }

            FirebaseSyncManager.syncSessionToFirestore(
                firestoreId = sessionId.toString(),
                rawVehicleNumber = rawVehicleNumber,
                location = location,
                slotNumber = slotNumber,
                entryDateTime = entryDateTime,
                status = ParkingSessionEntity.STATUS_PENDING,
                notes = notes,
                photoUrls = cloudPhotoUrls,
                localPhotoPaths = photoPaths
            )
        }

        return sessionId
    }

    suspend fun markVehicleAsCompleted(sessionId: Long, removalNotes: String? = null) {
        val fullSession = sessionDao.getFullSessionById(sessionId) ?: return
        val updatedNotes = if (!removalNotes.isNullOrBlank()) {
            if (fullSession.session.notes.isBlank()) {
                "Removal note: $removalNotes"
            } else {
                "${fullSession.session.notes}\n[Removal note: $removalNotes]"
            }
        } else {
            fullSession.session.notes
        }

        val updatedSession = fullSession.session.copy(
            status = ParkingSessionEntity.STATUS_COMPLETED,
            removalDateTime = System.currentTimeMillis(),
            notes = updatedNotes
        )
        sessionDao.updateSession(updatedSession)

        // Sync Status Update to Cloud
        CoroutineScope(Dispatchers.IO).launch {
            val photoPaths = fullSession.photos.map { it.localImagePath }
            CloudSyncManager.pushSessionToCloud(
                sessionId = sessionId,
                rawVehicleNumber = fullSession.vehicle.displayVehicleNumber,
                location = fullSession.session.parkingLocation,
                slotNumber = fullSession.session.slotNumber,
                entryDateTime = fullSession.session.entryDateTime,
                status = ParkingSessionEntity.STATUS_COMPLETED,
                notes = updatedNotes,
                photoPaths = photoPaths
            )

            FirebaseSyncManager.syncSessionToFirestore(
                firestoreId = sessionId.toString(),
                rawVehicleNumber = fullSession.vehicle.displayVehicleNumber,
                location = fullSession.session.parkingLocation,
                slotNumber = fullSession.session.slotNumber,
                entryDateTime = fullSession.session.entryDateTime,
                status = ParkingSessionEntity.STATUS_COMPLETED,
                notes = updatedNotes,
                photoUrls = photoPaths
            )
        }
    }

    suspend fun updateParkingSession(
        sessionId: Long,
        vehicleNumber: String,
        location: String,
        slotNumber: String,
        entryDateTime: Long,
        notes: String
    ) {
        val fullSession = sessionDao.getFullSessionById(sessionId) ?: return
        val normalized = VehicleNumberNormalizer.normalize(vehicleNumber)
        val display = VehicleNumberNormalizer.formatDisplay(vehicleNumber)

        if (normalized.isNotBlank()) {
            val updatedVehicle = fullSession.vehicle.copy(
                normalizedVehicleNumber = normalized,
                displayVehicleNumber = display
            )
            vehicleDao.updateVehicle(updatedVehicle)
        }

        val updatedSession = fullSession.session.copy(
            parkingLocation = location.trim(),
            slotNumber = slotNumber.trim(),
            entryDateTime = entryDateTime,
            notes = notes.trim()
        )
        sessionDao.updateSession(updatedSession)
    }

    suspend fun deleteParkingSession(sessionId: Long) {
        sessionDao.deleteSession(sessionId)
    }

    fun getDashboardStatsFlow(): Flow<DashboardStats> {
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val overdueCutoff = System.currentTimeMillis() - (preferencesManager.overdueThresholdDays * 24L * 3600L * 1000L)

        return combine(
            vehicleDao.getTotalVehiclesCountFlow(),
            sessionDao.getPendingCountFlow(),
            sessionDao.getCompletedCountFlow(),
            sessionDao.getRemovedTodayCountFlow(startOfDay),
            sessionDao.getOverdueCountFlow(overdueCutoff)
        ) { total, pending, completed, _, overdue ->
            DashboardStats(
                totalRegisteredVehicles = total,
                currentlyParkedPending = pending,
                removedCompleted = completed,
                overdueVehicles = overdue
            )
        }
    }

    fun getPendingSessionsFlow(query: String = ""): Flow<List<FullParkingSession>> {
        return sessionDao.getPendingSessionsFlow().map { list ->
            filterSessions(list, query)
        }
    }

    fun getCompletedSessionsFlow(query: String = ""): Flow<List<FullParkingSession>> {
        return sessionDao.getCompletedSessionsFlow().map { list ->
            filterSessions(list, query)
        }
    }

    fun getAllSessionsFlow(query: String = ""): Flow<List<FullParkingSession>> {
        return sessionDao.getAllSessionsFlow().map { list ->
            filterSessions(list, query)
        }
    }

    fun getFullSessionByIdFlow(sessionId: Long): Flow<FullParkingSession?> {
        return sessionDao.getFullSessionByIdFlow(sessionId)
    }

    suspend fun getFullSessionById(sessionId: Long): FullParkingSession? {
        return sessionDao.getFullSessionById(sessionId)
    }

    suspend fun getVehicleHistoryByNumber(rawVehicleNumber: String): List<FullParkingSession> {
        val normalized = VehicleNumberNormalizer.normalize(rawVehicleNumber)
        val vehicle = vehicleDao.getVehicleByNormalizedNumber(normalized) ?: return emptyList()
        return sessionDao.getAllSessionsForVehicle(vehicle.id)
    }

    private fun filterSessions(list: List<FullParkingSession>, query: String): List<FullParkingSession> {
        if (query.isBlank()) return list
        val q = query.trim().lowercase()
        return list.filter { item ->
            val v = item.vehicle
            val s = item.session
            v.displayVehicleNumber.lowercase().contains(q) ||
                    v.normalizedVehicleNumber.lowercase().contains(q) ||
                    s.parkingLocation.lowercase().contains(q) ||
                    s.slotNumber.lowercase().contains(q) ||
                    DateTimeFormatter.formatDate(s.entryDateTime).lowercase().contains(q) ||
                    s.notes.lowercase().contains(q)
        }
    }
}