package com.example.smartparking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.smartparking.data.model.VehiclePhotoEntity

@Dao
interface VehiclePhotoDao {

    @Insert
    suspend fun insertPhotos(photos: List<VehiclePhotoEntity>): List<Long>

    @Query("DELETE FROM vehicle_photos WHERE parkingSessionId = :sessionId")
    suspend fun deletePhotosForSession(sessionId: Long): Int

    @Query("SELECT * FROM vehicle_photos WHERE parkingSessionId = :sessionId")
    suspend fun getPhotosForSession(sessionId: Long): List<VehiclePhotoEntity>
}