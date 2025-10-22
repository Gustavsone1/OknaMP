package com.example.oknavdom.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.oknavdom.domain.model.PendingRequestType

@Entity(tableName = "pending_requests")
data class PendingRequestEntity(
    @PrimaryKey
    val id: String,
    val type: PendingRequestType,
    val orderNames: String,
    val timestamp: Long,
    val retryCount: Int = 0
)
