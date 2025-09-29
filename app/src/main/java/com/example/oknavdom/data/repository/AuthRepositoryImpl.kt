package com.example.oknavdom.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.oknavdom.data.remote.ApiErrorHandler
import com.example.oknavdom.data.remote.AuthApiService
import com.example.oknavdom.domain.model.LoginRequest
import com.example.oknavdom.domain.repository.AuthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authApiService: AuthApiService
) : AuthRepository {

    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)

    override suspend fun login(phoneOrEmail: String, password: String): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                // Получаем текущую дату в формате dd.MM.yyyy
                val currentDate = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                    .format(java.util.Date())
                
                val request = LoginRequest(
                    name = "Authorization",
                    login = phoneOrEmail,
                    password = password,
                    dt = currentDate
                )
                
                // Логируем отправляемый запрос
                android.util.Log.d("AuthRepository", "=== SENDING REQUEST ===")
                android.util.Log.d("AuthRepository", "URL: https://vdomokna.com/logistic/c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
                android.util.Log.d("AuthRepository", "Request body: $request")
                android.util.Log.d("AuthRepository", "Login: $phoneOrEmail")
                android.util.Log.d("AuthRepository", "Password: $password")
                android.util.Log.d("AuthRepository", "Date: $currentDate")
                
                val response = authApiService.login(request)
                
                // Логируем ответ для отладки
                android.util.Log.d("AuthRepository", "=== API RESPONSE DEBUG ===")
                android.util.Log.d("AuthRepository", "Response code: ${response.code()}")
                android.util.Log.d("AuthRepository", "Response headers: ${response.headers()}")
                
                val responseBody = response.body()
                android.util.Log.d("AuthRepository", "Response body: $responseBody")
                
                val errorBodyString = response.errorBody()?.string()
                android.util.Log.d("AuthRepository", "Response error body: $errorBodyString")
                
                // Если есть ошибка, но код 200, попробуем распарсить как строку
                if (response.isSuccessful && responseBody == null && errorBodyString != null) {
                    android.util.Log.d("AuthRepository", "API returned string instead of JSON: $errorBodyString")
                }
                
                // Детальное логирование структуры данных
                if (responseBody != null) {
                    android.util.Log.d("AuthRepository", "=== RESPONSE STRUCTURE ===")
                    android.util.Log.d("AuthRepository", "Success: ${responseBody.success}")
                    android.util.Log.d("AuthRepository", "Driver: ${responseBody.driver}")
                    android.util.Log.d("AuthRepository", "Today routes count: ${responseBody.todayRoutes?.size ?: 0}")
                    android.util.Log.d("AuthRepository", "Available crew count: ${responseBody.availableCrewMembers?.size ?: 0}")
                    
                    // Логируем маршруты детально
                    responseBody.todayRoutes?.forEachIndexed { index, route ->
                        android.util.Log.d("AuthRepository", "Route $index: ID=${route.id}, Stops=${route.stops.size}, TotalOrders=${route.totalOrders}")
                        route.stops.forEachIndexed { stopIndex, stop ->
                            android.util.Log.d("AuthRepository", "  Stop $stopIndex: Address=${stop.address}, Orders=${stop.orders.size}")
                            stop.orders.forEachIndexed { orderIndex, order ->
                                android.util.Log.d("AuthRepository", "    Order $orderIndex: ID=${order.id}, Customer=${order.customerName}, Items=${order.items.size}")
                            }
                        }
                    }
                }
                
                if (response.isSuccessful) {
                    val loginResponse = response.body()
                    
                    // Если API вернул строку вместо JSON, логируем это
                    if (loginResponse == null) {
                        android.util.Log.e("AuthRepository", "API returned null response body")
                        return@withContext Result.failure(Exception("Неверный логин или пароль"))
                    }
                    
                    if (loginResponse.success == true) {
                        // Сохраняем информацию о водителе
                        val editor = prefs.edit()
            .putBoolean("is_logged_in", true)
                            .putString("driver_id", loginResponse.driver?.id)
                            .putString("driver_name", loginResponse.driver?.name)
                            .putString("driver_phone", loginResponse.driver?.phone)
                            .putString("vehicle_plate", loginResponse.driver?.vehiclePlate)
                            .putString("driver_login", phoneOrEmail) // Сохраняем оригинальный логин
                        
                        // Сохраняем доступных грузчиков
                        loginResponse.availableCrewMembers?.let { crewMembers ->
                            val availableCrewIds = crewMembers.map { it.id }.joinToString(",")
                            val availableCrewNames = crewMembers.map { it.name }.joinToString(",")
                            val availableCrewPhones = crewMembers.map { it.phone }.joinToString(",")
                            editor.putString("available_crew_ids", availableCrewIds)
                                .putString("available_crew_names", availableCrewNames)
                                .putString("available_crew_phones", availableCrewPhones)
                        }
                        
                        // Сохраняем маршруты на сегодня
                        loginResponse.todayRoutes?.let { routes ->
                            // Сохраняем количество маршрутов
                            editor.putInt("today_routes_count", routes.size)
                            
                            // Сохраняем ID маршрутов
                            val routeIds = routes.map { it.id }.joinToString(",")
                            editor.putString("today_route_ids", routeIds)
                            
                            // Сохраняем общее количество заказов
                            val totalOrders = routes.sumOf { it.totalOrders }
                            editor.putInt("today_total_orders", totalOrders)
                            
                            // Сохраняем полные данные маршрутов в JSON
                            try {
                                val gson = com.google.gson.Gson()
                                val routesJson = gson.toJson(routes)
                                editor.putString("today_routes_data", routesJson)
                                android.util.Log.d("AuthRepository", "Saved routes data: $routesJson")
                            } catch (e: Exception) {
                                android.util.Log.e("AuthRepository", "Error saving routes data", e)
                            }
                        }
                        
                        editor.apply()
                        
                        Result.success(loginResponse.driver?.id ?: "success")
                    } else {
                        val errorMessage = loginResponse?.error ?: "Неверный логин или пароль"
                        Result.failure(Exception(errorMessage))
                    }
                } else {
                    // Логируем детали неуспешного ответа
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // Показываем пользователю понятное сообщение
                    val errorMessage = when (response.code()) {
                        401 -> "Неверный логин или пароль"
                        403 -> "Доступ запрещен"
                        404 -> "Сервер не найден"
                        500 -> "Ошибка сервера"
                        else -> "Неверный логин или пароль"
                    }
                    
                    Result.failure(Exception(errorMessage))
                }
            } catch (exception: Exception) {
                // Логируем ошибку для отладки
                android.util.Log.e("AuthRepository", "Ошибка авторизации", exception)
                
                // Определяем тип ошибки и показываем соответствующее сообщение
                val errorMessage = when {
                    exception.message?.contains("JsonSyntaxException") == true -> 
                        "Неверный логин или пароль"
                    exception.message?.contains("UnknownHostException") == true -> 
                        "Ошибка подключения к серверу"
                    exception.message?.contains("SocketTimeoutException") == true -> 
                        "Превышено время ожидания"
                    else -> "Неверный логин или пароль"
                }
                
                Result.failure(Exception(errorMessage))
            }
        }
    }

    override suspend fun logout() {
        withContext(Dispatchers.IO) {
            try {
                // Отправляем запрос на сервер для инвалидации токена
                authApiService.logout()
            } catch (exception: Exception) {
                // Даже если запрос на сервер не удался, очищаем локальные данные
                // Логируем ошибку, но не прерываем процесс выхода
                android.util.Log.w("AuthRepository", "Ошибка при выходе: ${exception.message}")
            } finally {
                // Очищаем все локальные данные
        prefs.edit()
                        .remove("driver_id")
                        .remove("driver_name")
                        .remove("driver_phone")
                        .remove("vehicle_plate")
                        .remove("driver_login")
                        .remove("available_crew_ids")
                        .remove("available_crew_names")
                        .remove("available_crew_phones")
                        .remove("today_routes_count")
                        .remove("today_route_ids")
                        .remove("today_total_orders")
                        .remove("today_routes_data")
            .putBoolean("is_logged_in", false)
            .apply()
            }
        }
    }

    override suspend fun isLoggedIn(): Boolean {
        return prefs.getBoolean("is_logged_in", false)
    }

    override suspend fun loadRoutesForDate(date: String): Result<List<com.example.oknavdom.domain.model.Route>> {
        return withContext(Dispatchers.IO) {
            try {
                // Получаем сохраненные данные водителя
                val driverId = prefs.getString("driver_id", null)
                val driverName = prefs.getString("driver_name", null)
                val driverLogin = prefs.getString("driver_login", null)
                val driverPhone = prefs.getString("driver_phone", null)
                val vehiclePlate = prefs.getString("vehicle_plate", null)

                if (driverId == null || driverName == null || driverLogin == null) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Создаем запрос для загрузки маршрутов за конкретную дату
                val request = com.example.oknavdom.domain.model.LoginRequest(
                    name = "Authorization",
                    login = driverLogin, // Используем сохраненный логин
                    password = "12345", // Используем дефолтный пароль (можно сохранить и его)
                    dt = date
                )

                android.util.Log.d("AuthRepository", "=== LOADING ROUTES FOR DATE ===")
                android.util.Log.d("AuthRepository", "Date: $date")
                android.util.Log.d("AuthRepository", "Driver: $driverName")

                val response = authApiService.login(request)

                android.util.Log.d("AuthRepository", "Routes response code: ${response.code()}")
                android.util.Log.d("AuthRepository", "Routes response body: ${response.body()}")

                if (response.isSuccessful) {
                    val loginResponse = response.body()
                    if (loginResponse?.success == true && loginResponse.todayRoutes != null) {
                        // Сохраняем новые данные маршрутов
                        val gson = com.google.gson.Gson()
                        val routesJson = gson.toJson(loginResponse.todayRoutes)
                        prefs.edit()
                            .putString("today_routes_data", routesJson)
                            .putInt("today_routes_count", loginResponse.todayRoutes.size)
                            .putInt("today_total_orders", loginResponse.todayRoutes.sumOf { it.totalOrders })
                            .apply()

                        android.util.Log.d("AuthRepository", "Routes loaded successfully: ${loginResponse.todayRoutes.size} routes")
                        Result.success(loginResponse.todayRoutes)
                    } else {
                        val errorMessage = loginResponse?.error ?: "Не удалось загрузить маршруты"
                        android.util.Log.e("AuthRepository", "Routes loading failed: $errorMessage")
                        Result.failure(Exception(errorMessage))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    Result.failure(Exception("Ошибка загрузки маршрутов: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка загрузки маршрутов", exception)
                Result.failure(exception)
            }
        }
    }
}
