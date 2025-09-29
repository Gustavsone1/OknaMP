package com.example.oknavdom.domain.usecase

import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.repository.RouteRepository
import javax.inject.Inject

class GetRoutesUseCase @Inject constructor(
    private val routeRepository: RouteRepository
) {
    suspend operator fun invoke(date: String): Result<List<Route>> {
        return routeRepository.getRoutes(date)
    }
}

class RefreshRoutesUseCase @Inject constructor(
    private val routeRepository: RouteRepository
) {
    suspend operator fun invoke(date: String): Result<List<Route>> {
        return routeRepository.refreshRoutes(date)
    }
}
