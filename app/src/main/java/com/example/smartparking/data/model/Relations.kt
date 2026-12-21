package com.example.smartparking.data.model

import androidx.room.Embedded
import androidx.room.Relation

data class FullParkingSession(
    @Embedded
    val session: ParkingSessionEntity,

    @Relation(
        parentColumn = "vehicleId",
        entityColumn = "id"
    )
    val vehicle: VehicleEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "parkingSessionId"
    )
    val photos: List<VehiclePhotoEntity>
)

data class VehicleWithHistory(
    @Embedded
    val vehicle: VehicleEntity,

    @Relation(
        parentColumn = "id",
        entityColumn = "vehicleId"
    )
    val sessions: List<ParkingSessionEntity>
)

data class DashboardStats(
    val totalRegisteredVehicles: Int = 0,
    val currentlyParkedPending: Int = 0,
    val removedCompleted: Int = 0,
    val overdueVehicles: Int = 0
)

sealed interface RegisterCheckResult {
    data class Success(val sessionId: Long) : RegisterCheckResult
    data class AlreadyPending(val activeSession: FullParkingSession) : RegisterCheckResult
    data class RepeatVehicleDetected(
        val vehicle: VehicleEntity,
        val previousSessions: List<FullParkingSession>
    ) : RegisterCheckResult
    data class Error(val message: String) : RegisterCheckResult
}