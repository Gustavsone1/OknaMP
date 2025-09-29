package com.example.oknavdom.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.oknavdom.domain.model.*
import com.example.oknavdom.domain.repository.RouteRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RouteRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: com.example.oknavdom.domain.repository.AuthRepository
) : RouteRepository {

    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
    
    override suspend fun getRoutes(date: String): Result<List<Route>> {
        // Имитируем задержку сети
        delay(500)
        
        // Получаем реальные данные из SharedPreferences
        val isLoggedIn = prefs.getBoolean("is_logged_in", false)
        if (!isLoggedIn) {
            return Result.failure(Exception("Пользователь не авторизован"))
        }
        
        // Загружаем маршруты за выбранную дату через API
        return authRepository.loadRoutesForDate(date)
    }
    
    override suspend fun refreshRoutes(date: String): Result<List<Route>> {
        // Обновляем маршруты за выбранную дату через API
        return authRepository.loadRoutesForDate(date)
    }
}