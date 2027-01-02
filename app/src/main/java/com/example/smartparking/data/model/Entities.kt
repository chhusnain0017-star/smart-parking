package com.example.smartparking.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vehicles",
    indices = [Index(value = ["normalizedVehicleNumber"], unique = true)]
)
data class VehicleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val normalizedVehicleNumber: String,
    val displayVehicleNumber: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "parking_sessions",
    foreignKeys = [
        ForeignKey(
            entity = VehicleEntity::class,
            parentColumns = ["id"],
            childColumns = ["vehicleId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("vehicleId"), Index("status")]
)
data class ParkingSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val vehicleId: Long,
    val parkingLocation: String,
    val slotNumber: String,
    val entryDateTime: Long = System.currentTimeMillis(),
    val removalDateTime: Long? = null,
    val status: String = STATUS_PENDING, // PENDING or COMPLETED
    val notes: String = "",
    val ownerInfo: String = ""
) {
    companion object {
        const val STATUS_PENDING = "PENDING"
        const val STATUS_COMPLETED = "COMPLETED"
    }
}

@Entity(
    tableName = "vehicle_photos",
    foreignKeys = [
        ForeignKey(
            entity = ParkingSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["parkingSessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("parkingSessionId")]
)
data class VehiclePhotoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val parkingSessionId: Long,
    val localImagePath: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "contractors",
    indices = [Index("status"), Index("entryDateStr")]
)
data class ContractorEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val firestoreId: String = System.currentTimeMillis().toString(),
    val companyName: String,
    val noOfWorkers: Int,
    val workDescription: String,
    val workLocation: String,
    val focalPerson: String,
    val contactNumber: String,
    val timeIn: Long = System.currentTimeMillis(),
    val timeOut: Long? = null,
    val status: String = STATUS_ACTIVE,
    val entryDateStr: String = "",
    val lastUpdated: Long = System.currentTimeMillis()
) {
    companion object {
        const val STATUS_ACTIVE = "ACTIVE ON SITE"
        const val STATUS_CHECKED_OUT = "CHECKED OUT"
    }
}