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
        // Имитируем задержку сети (минимальная задержка для UX)
        delay(200)

        // Если дата = сегодня и есть кэш, возвращаем мгновенно без сети
        val today = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(java.util.Date())
        if (date == today) {
            val cachedJson = prefs.getString("today_routes_data", null)
            if (!cachedJson.isNullOrEmpty()) {
                try {
                    val gson = com.google.gson.Gson()
                    val type = com.google.gson.reflect.TypeToken.getParameterized(
                        java.util.List::class.java,
                        Route::class.java
                    ).type
                    val routes: List<Route> = gson.fromJson(cachedJson, type)
                    return Result.success(routes)
                } catch (e: Exception) {
                    // Если кэш битый — падаем обратно на онлайн-загрузку
                    android.util.Log.e("RouteRepository", "Ошибка парсинга кэша today_routes_data", e)
                    // продолжаем дальше к обычной загрузке
                }
            }
        }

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