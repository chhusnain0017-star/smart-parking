package com.example.smartparking.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.smartparking.data.model.ContractorEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ContractorDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContractor(contractor: ContractorEntity): Long

    @Update
    suspend fun updateContractor(contractor: ContractorEntity): Int

    @Query("DELETE FROM contractors WHERE id = :id")
    suspend fun deleteContractor(id: Long): Int

    @Query("SELECT * FROM contractors WHERE firestoreId = :firestoreId LIMIT 1")
    suspend fun getContractorByFirestoreId(firestoreId: String): ContractorEntity?

    @Query("SELECT * FROM contractors ORDER BY timeIn DESC")
    fun getAllContractorsFlow(): Flow<List<ContractorEntity>>

    @Query("SELECT * FROM contractors WHERE status = 'ACTIVE ON SITE' ORDER BY timeIn DESC")
    fun getActiveContractorsFlow(): Flow<List<ContractorEntity>>

    @Query("SELECT COUNT(*) FROM contractors WHERE status = 'ACTIVE ON SITE'")
    fun getActiveContractorCountFlow(): Flow<Int>
}