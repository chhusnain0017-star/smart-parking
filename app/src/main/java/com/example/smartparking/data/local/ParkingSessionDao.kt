package com.example.smartparking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.smartparking.data.model.FullParkingSession
import com.example.smartparking.data.model.ParkingSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ParkingSessionDao {

    @Insert
    suspend fun insertSession(session: ParkingSessionEntity): Long

    @Update
    suspend fun updateSession(session: ParkingSessionEntity): Int

    @Query("DELETE FROM parking_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long): Int

    @Query("DELETE FROM parking_sessions")
    suspend fun deleteAllSessions(): Int

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getFullSessionById(sessionId: Long): FullParkingSession?

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE id = :sessionId LIMIT 1")
    fun getFullSessionByIdFlow(sessionId: Long): Flow<FullParkingSession?>

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE vehicleId = :vehicleId AND status = 'PENDING' LIMIT 1")
    suspend fun getActivePendingSessionForVehicle(vehicleId: Long): FullParkingSession?

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE vehicleId = :vehicleId ORDER BY entryDateTime DESC")
    suspend fun getAllSessionsForVehicle(vehicleId: Long): List<FullParkingSession>

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE vehicleId = :vehicleId ORDER BY entryDateTime DESC")
    fun getSessionsForVehicleFlow(vehicleId: Long): Flow<List<FullParkingSession>>

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE status = 'PENDING' ORDER BY entryDateTime DESC")
    fun getPendingSessionsFlow(): Flow<List<FullParkingSession>>

    @Transaction
    @Query("SELECT * FROM parking_sessions WHERE status = 'COMPLETED' ORDER BY removalDateTime DESC")
    fun getCompletedSessionsFlow(): Flow<List<FullParkingSession>>

    @Transaction
    @Query("SELECT * FROM parking_sessions ORDER BY entryDateTime DESC")
    fun getAllSessionsFlow(): Flow<List<FullParkingSession>>

    @Query("SELECT COUNT(*) FROM parking_sessions WHERE status = 'PENDING'")
    fun getPendingCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM parking_sessions WHERE status = 'COMPLETED'")
    fun getCompletedCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM parking_sessions WHERE status = 'COMPLETED' AND removalDateTime >= :startOfDayTimestamp")
    fun getRemovedTodayCountFlow(startOfDayTimestamp: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM parking_sessions WHERE status = 'PENDING' AND entryDateTime <= :overdueCutoffTimestamp")
    fun getOverdueCountFlow(overdueCutoffTimestamp: Long): Flow<Int>
}