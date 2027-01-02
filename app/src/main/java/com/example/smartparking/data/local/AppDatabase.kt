package com.example.smartparking.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.smartparking.data.model.ContractorEntity
import com.example.smartparking.data.model.ParkingSessionEntity
import com.example.smartparking.data.model.VehicleEntity
import com.example.smartparking.data.model.VehiclePhotoEntity

@Database(
    entities = [
        VehicleEntity::class,
        ParkingSessionEntity::class,
        VehiclePhotoEntity::class,
        ContractorEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun vehicleDao(): VehicleDao
    abstract fun parkingSessionDao(): ParkingSessionDao
    abstract fun vehiclePhotoDao(): VehiclePhotoDao
    abstract fun contractorDao(): ContractorDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "smart_parking_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}