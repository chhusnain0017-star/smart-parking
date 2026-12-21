package com.example.smartparking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.smartparking.data.model.VehicleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VehicleDao {

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVehicle(vehicle: VehicleEntity): Long

    @Query("SELECT * FROM vehicles WHERE normalizedVehicleNumber = :normalizedNumber LIMIT 1")
    suspend fun getVehicleByNormalizedNumber(normalizedNumber: String): VehicleEntity?

    @Query("SELECT COUNT(*) FROM vehicles")
    fun getTotalVehiclesCountFlow(): Flow<Int>
}