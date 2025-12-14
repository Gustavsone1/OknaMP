package com.example.oknavdom.domain.repository

import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.model.CrewMember

interface AuthRepository {
    suspend fun login(phoneOrEmail: String, password: String): Result<String>
    suspend fun logout()
    suspend fun isLoggedIn(): Boolean
    suspend fun loadRoutesForDate(date: String): Result<List<Route>>
    suspend fun getSpecification(orderName: String): Result<String>
    suspend fun endDelivery(orderNames: String): Result<Unit>
    suspend fun updateOrderStatus(orderName: String, status: String): Result<Unit>
    suspend fun endDeliveryBack(orderName: String): Result<Unit>
    suspend fun setFile(orderName: String, fileBase64: String): Result<Unit>
    suspend fun getServiceList(): Result<List<String>>
    suspend fun addService(
        orderName: String,
        serviceName: String,
        floors: Int,
        quantity: Int,
        comment: String,
        performers: String,
        routeDate: String
    ): Result<Unit>
    suspend fun deleteService(
        orderName: String,
        serviceName: String,
        routeDate: String
    ): Result<Unit>
    
    // Методы для работы с грузчиками
    suspend fun getUserList(): Result<List<CrewMember>>
    suspend fun saveSelectedCrew(selectedCrewIds: List<String>): Result<Unit>
    fun getSavedCrewMembers(): List<CrewMember>
    fun saveCrewSelectionLocal(routeDate: String, selectedCrewIds: List<String>)
    fun getCrewSelectionLocal(routeDate: String): List<String>
    
    // Методы для работы с сохраненными учетными данными
    fun getSavedLogin(): String?
    fun getSavedPassword(): String?
    fun hasSavedCredentials(): Boolean
    fun clearSavedCredentials()
    
    // Методы для работы со статусом отправки фото акта
    fun markPhotoAsSent(orderId: String)
    fun isPhotoSent(orderId: String): Boolean
    
    // Методы для работы с временем начала/конца маршрута
    suspend fun setRouteStartTime(time: String, routeDate: String): Result<Unit>
    suspend fun setRouteEndTime(time: String, routeDate: String): Result<Unit>
    fun isRouteStartTimeSent(routeDate: String): Boolean
    fun isRouteEndTimeSent(routeDate: String): Boolean
    fun getRouteStartTime(routeDate: String): String?
    fun getRouteEndTime(routeDate: String): String?
}
