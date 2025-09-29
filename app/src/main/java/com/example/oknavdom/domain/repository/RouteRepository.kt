package com.example.oknavdom.domain.repository

import com.example.oknavdom.domain.model.Route

interface RouteRepository {
    suspend fun getRoutes(date: String): Result<List<Route>>
    suspend fun refreshRoutes(date: String): Result<List<Route>>
}
