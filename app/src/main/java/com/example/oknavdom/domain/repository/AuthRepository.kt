package com.example.oknavdom.domain.repository

import com.example.oknavdom.domain.model.Route

interface AuthRepository {
    suspend fun login(phoneOrEmail: String, password: String): Result<String>
    suspend fun logout()
    suspend fun isLoggedIn(): Boolean
    suspend fun loadRoutesForDate(date: String): Result<List<Route>>
}
