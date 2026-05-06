package com.example.oknavdom.domain.repository

import com.example.oknavdom.domain.model.PendingRequest
import com.example.oknavdom.domain.model.PendingRequestType
import kotlinx.coroutines.flow.Flow

interface PendingRequestRepository {
    suspend fun addPendingRequest(type: PendingRequestType, orderNames: String): String
    suspend fun getAllPendingRequests(): Flow<List<PendingRequest>>
    suspend fun getRetryableRequests(): Flow<List<PendingRequest>>
    suspend fun updateRetryCount(requestId: String, newRetryCount: Int)
    suspend fun deletePendingRequest(requestId: String)
    suspend fun getPendingRequestsCount(): Int
    suspend fun hasQueuedRequest(type: PendingRequestType, orderName: String): Boolean
}
