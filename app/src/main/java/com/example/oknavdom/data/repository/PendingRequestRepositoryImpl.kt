package com.example.oknavdom.data.repository

import com.example.oknavdom.data.local.AppDatabase
import com.example.oknavdom.data.local.PendingRequestEntity
import com.example.oknavdom.domain.model.PendingRequest
import com.example.oknavdom.domain.model.PendingRequestType
import com.example.oknavdom.domain.repository.PendingRequestRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingRequestRepositoryImpl @Inject constructor(
    private val database: AppDatabase
) : PendingRequestRepository {
    
    private val dao = database.pendingRequestDao()
    
    override suspend fun addPendingRequest(type: PendingRequestType, orderNames: String): String {
        val requestId = UUID.randomUUID().toString()
        val timestamp = System.currentTimeMillis()
        
        val entity = PendingRequestEntity(
            id = requestId,
            type = type,
            orderNames = orderNames,
            timestamp = timestamp
        )
        
        dao.insertPendingRequest(entity)
        return requestId
    }
    
    override suspend fun getAllPendingRequests(): Flow<List<PendingRequest>> {
        return dao.getAllPendingRequests().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }
    
    override suspend fun getRetryableRequests(): Flow<List<PendingRequest>> {
        return dao.getRetryableRequests().map { entities ->
            entities.map { it.toDomainModel() }
        }
    }
    
    override suspend fun updateRetryCount(requestId: String, newRetryCount: Int) {
        val entity = dao.getPendingRequestById(requestId)
        entity?.let {
            val updatedEntity = it.copy(retryCount = newRetryCount)
            dao.updatePendingRequest(updatedEntity)
        }
    }
    
    override suspend fun deletePendingRequest(requestId: String) {
        dao.deletePendingRequestById(requestId)
    }
    
    
    override suspend fun getPendingRequestsCount(): Int {
        return dao.getPendingRequestsCount()
    }

    override suspend fun hasQueuedRequest(type: PendingRequestType, orderName: String): Boolean {
        return dao.countByTypeAndOrderName(type.name, "$orderName:%") > 0
    }
    
    private fun PendingRequestEntity.toDomainModel(): PendingRequest {
        return PendingRequest(
            id = id,
            type = type,
            orderNames = orderNames,
            timestamp = timestamp,
            retryCount = retryCount
        )
    }
}
