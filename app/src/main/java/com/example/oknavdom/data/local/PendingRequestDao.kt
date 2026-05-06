package com.example.oknavdom.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingRequestDao {
    
    @Query("SELECT * FROM pending_requests ORDER BY timestamp ASC")
    fun getAllPendingRequests(): Flow<List<PendingRequestEntity>>
    
    @Query("SELECT * FROM pending_requests ORDER BY timestamp ASC")
    fun getRetryableRequests(): Flow<List<PendingRequestEntity>>
    
    @Query("SELECT * FROM pending_requests WHERE id = :id")
    suspend fun getPendingRequestById(id: String): PendingRequestEntity?
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPendingRequest(request: PendingRequestEntity)
    
    @Update
    suspend fun updatePendingRequest(request: PendingRequestEntity)
    
    @Delete
    suspend fun deletePendingRequest(request: PendingRequestEntity)
    
    @Query("DELETE FROM pending_requests WHERE id = :id")
    suspend fun deletePendingRequestById(id: String)
    
    
    @Query("SELECT COUNT(*) FROM pending_requests")
    suspend fun getPendingRequestsCount(): Int

    @Query("SELECT COUNT(*) FROM pending_requests WHERE type = :type AND orderNames LIKE :orderNamePrefix")
    suspend fun countByTypeAndOrderName(type: PendingRequestType, orderNamePrefix: String): Int
}
