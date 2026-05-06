package com.example.oknavdom.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.oknavdom.data.local.CredentialsManager
import com.example.oknavdom.data.remote.ApiErrorHandler
import com.example.oknavdom.data.remote.AuthApiService
import com.example.oknavdom.data.network.NetworkUtils
import com.example.oknavdom.domain.model.LoginRequest
import com.example.oknavdom.domain.model.SpecificationRequest
import com.example.oknavdom.domain.model.EndDeliveryRequest
import com.example.oknavdom.domain.model.EndDeliveryBackRequest
import com.example.oknavdom.domain.model.SetFileRequest
import com.example.oknavdom.domain.model.UpdateOrderStatusRequest
import com.example.oknavdom.domain.model.PendingRequestType
import com.example.oknavdom.domain.model.GetServiceListRequest
import com.example.oknavdom.domain.model.AddServiceRequest
import com.example.oknavdom.domain.model.DeleteServiceRequest
import com.example.oknavdom.domain.model.CrewMember
import com.example.oknavdom.domain.model.CrewMemberResponse
import com.example.oknavdom.domain.model.GetUserListRequest
import com.example.oknavdom.domain.model.SaveUsersRequest
import com.example.oknavdom.domain.model.SaveUsersResponse
import com.example.oknavdom.domain.model.SetTimeOutRequest
import com.example.oknavdom.domain.model.SetTimeInRequest
import com.example.oknavdom.domain.repository.AuthRepository
import com.example.oknavdom.domain.repository.PendingRequestRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authApiService: AuthApiService,
    private val networkUtils: NetworkUtils,
    private val pendingRequestRepository: PendingRequestRepository,
    private val credentialsManager: CredentialsManager
) : AuthRepository {

    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)

    override suspend fun login(phoneOrEmail: String, password: String): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                // Офлайн-логин: если нет интернета, но есть сохраненные учетные данные
                if (!networkUtils.isNetworkAvailable()) {
                    val savedLogin = credentialsManager.getSavedLogin()
                    val savedPassword = credentialsManager.getSavedPassword()
                    val hasCreds = !savedLogin.isNullOrBlank() && !savedPassword.isNullOrBlank()

                    if (hasCreds) {
                        val enteredEmpty = phoneOrEmail.isBlank() || password.isBlank()
                        val matchesSaved = phoneOrEmail == savedLogin && password == savedPassword
                        if (enteredEmpty || matchesSaved) {
                            // Разрешаем офлайн-вход и ставим флаг is_logged_in
                            prefs.edit()
                                .putBoolean("is_logged_in", true)
                                .putString("driver_login", savedLogin)
                                .apply()
                            return@withContext Result.success("offline_login")
                        }
                    }
                    return@withContext Result.failure(Exception("Нет интернета. Доступен офлайн вход только с ранее сохраненными данными."))
                }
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
                        // Сохраняем учетные данные в зашифрованном виде
                        credentialsManager.saveCredentials(phoneOrEmail, password)
                        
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
                                // Также сохраняем пер-дневный кэш
                                editor.putString("routes_data_" + currentDate, routesJson)
                                android.util.Log.d("AuthRepository", "Saved routes data: $routesJson")
                            } catch (e: Exception) {
                                android.util.Log.e("AuthRepository", "Error saving routes data", e)
                            }
                        }
                        
                        editor.apply()
                        
                        Result.success(loginResponse.driver?.id ?: "success")
                    } else {
                        val errorMessage = loginResponse.error ?: "Неверный логин или пароль"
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
                // Очищаем сохраненные учетные данные
                credentialsManager.clearCredentials()
                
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
                val savedPassword = credentialsManager.getSavedPassword()

                if (driverId == null || driverName == null || driverLogin == null || savedPassword == null) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Создаем запрос для загрузки маршрутов за конкретную дату
                val request = com.example.oknavdom.domain.model.LoginRequest(
                    name = "Authorization",
                    login = driverLogin, // Используем сохраненный логин
                    password = savedPassword, // Используем сохраненный пароль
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
                        android.util.Log.d("AuthRepository", "Starting deduplication for ${loginResponse.todayRoutes.size} routes")
                        
                        // Применяем дедупликацию услуг перед сохранением
                        val deduplicatedRoutes = try {
                            deduplicateServiceOther(loginResponse.todayRoutes)
                        } catch (e: Exception) {
                            android.util.Log.e("AuthRepository", "Ошибка в deduplicateServiceOther: ${e.message}", e)
                            android.util.Log.e("AuthRepository", "Stack trace: ${e.stackTraceToString()}")
                            // Вместо краша возвращаем исходные маршруты без дедупликации
                            android.util.Log.w("AuthRepository", "Продолжаем без дедупликации услуг")
                            loginResponse.todayRoutes
                        }
                        
                        android.util.Log.d("AuthRepository", "Deduplication completed successfully")
                        
                        // Сохраняем новые данные маршрутов
                        val gson = com.google.gson.Gson()
                        val routesJson = gson.toJson(deduplicatedRoutes)
                        val todayStr = date
                        prefs.edit()
                            .putString("today_routes_data", routesJson)
                            .putString("routes_data_" + todayStr, routesJson)
                            .putInt("today_routes_count", deduplicatedRoutes.size)
                            .putInt("today_total_orders", deduplicatedRoutes.sumOf { it.totalOrders })
                            .apply()

                        android.util.Log.d("AuthRepository", "Routes loaded successfully: ${deduplicatedRoutes.size} routes")
                        Result.success(deduplicatedRoutes)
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

    override suspend fun getSpecification(orderName: String): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Создаем запрос для получения спецификации
                val request = SpecificationRequest(
                    name = "getspec",
                    ordername = orderName
                )

                android.util.Log.d("AuthRepository", "=== GETTING SPECIFICATION ===")
                android.util.Log.d("AuthRepository", "Order name: $orderName")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.getSpecification(request)

                android.util.Log.d("AuthRepository", "Specification response code: ${response.code()}")
                
                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody != null) {
                        val htmlContent = responseBody.string()
                        android.util.Log.d("AuthRepository", "Specification HTML length: ${htmlContent.length}")
                        android.util.Log.d("AuthRepository", "Specification HTML preview: ${htmlContent.take(200)}...")
                        Result.success(htmlContent)
                    } else {
                        android.util.Log.e("AuthRepository", "Specification response body is null")
                        Result.failure(Exception("Пустой ответ от сервера"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    Result.failure(Exception("Ошибка загрузки спецификации: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка загрузки спецификации", exception)
                Result.failure(exception)
            }
        }
    }

    override suspend fun endDelivery(orderNames: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос в офлайн режиме: $orderNames")
                    
                    // Сохраняем запрос для последующей отправки
                    val requestId = pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.END_DELIVERY,
                        orderNames = orderNames
                    )
                    
                    android.util.Log.d("AuthRepository", "Запрос сохранен с ID: $requestId")
                    return@withContext Result.success(Unit)
                }

                // Создаем запрос для завершения доставки
                val request = EndDeliveryRequest(
                    name = "enddelivery",
                    ordername = orderNames
                )

                android.util.Log.d("AuthRepository", "=== ENDING DELIVERY ===")
                android.util.Log.d("AuthRepository", "Order names: $orderNames")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.endDelivery(request)

                android.util.Log.d("AuthRepository", "End delivery response code: ${response.code()}")
                
                if (response.isSuccessful) {
                    android.util.Log.d("AuthRepository", "Delivery ended successfully")
                    Result.success(Unit)
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке сохраняем запрос для повторной попытки
                    android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.END_DELIVERY,
                        orderNames = orderNames
                    )
                    
                    Result.failure(Exception("Ошибка завершения доставки: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка завершения доставки", exception)
                
                // При любой ошибке сохраняем запрос для повторной попытки
                android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                try {
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.END_DELIVERY,
                        orderNames = orderNames
                    )
                } catch (e: Exception) {
                    android.util.Log.e("AuthRepository", "Ошибка сохранения запроса в офлайн", e)
                }
                
                Result.failure(exception)
            }
        }
    }

    override suspend fun updateOrderStatus(orderName: String, status: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос обновления статуса в офлайн режиме: $orderName -> $status")
                    
                    // Сохраняем запрос для последующей отправки
                    val requestId = pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.UPDATE_ORDER_STATUS,
                        orderNames = "$orderName:$status" // Используем формат "orderName:status"
                    )
                    
                    android.util.Log.d("AuthRepository", "Запрос обновления статуса сохранен с ID: $requestId")
                    return@withContext Result.success(Unit)
                }

                // Создаем запрос для обновления статуса заказа
                val request = UpdateOrderStatusRequest(
                    name = "updatestatus",
                    ordername = orderName,
                    status = status
                )

                android.util.Log.d("AuthRepository", "=== UPDATING ORDER STATUS ===")
                android.util.Log.d("AuthRepository", "Order name: $orderName")
                android.util.Log.d("AuthRepository", "New status: $status")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.updateOrderStatus(request)

                android.util.Log.d("AuthRepository", "Update order status response code: ${response.code()}")
                
                if (response.isSuccessful) {
                    android.util.Log.d("AuthRepository", "Order status updated successfully")
                    Result.success(Unit)
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке сохраняем запрос для повторной попытки
                    android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.UPDATE_ORDER_STATUS,
                        orderNames = "$orderName:$status"
                    )
                    
                    Result.failure(Exception("Ошибка обновления статуса заказа: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка обновления статуса заказа", exception)
                
                // При любой ошибке сохраняем запрос для повторной попытки
                android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                try {
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.UPDATE_ORDER_STATUS,
                        orderNames = "$orderName:$status"
                    )
                } catch (e: Exception) {
                    android.util.Log.e("AuthRepository", "Ошибка сохранения запроса в офлайн", e)
                }
                
                Result.failure(exception)
            }
        }
    }

    override suspend fun endDeliveryBack(orderName: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос отмены статуса в офлайн режиме: $orderName")
                    
                    // Сохраняем запрос для последующей отправки
                    val requestId = pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.END_DELIVERY_BACK,
                        orderNames = orderName
                    )
                    
                    android.util.Log.d("AuthRepository", "Запрос отмены статуса сохранен с ID: $requestId")
                    return@withContext Result.success(Unit)
                }

                // Создаем запрос для отмены статуса доставки
                val request = EndDeliveryBackRequest(
                    name = "enddeliveryback",
                    ordername = orderName
                )

                android.util.Log.d("AuthRepository", "=== CANCELING DELIVERY STATUS ===")
                android.util.Log.d("AuthRepository", "Order name: $orderName")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.endDeliveryBack(request)

                android.util.Log.d("AuthRepository", "End delivery back response code: ${response.code()}")
                
                if (response.isSuccessful) {
                    android.util.Log.d("AuthRepository", "Delivery status canceled successfully")
                    Result.success(Unit)
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке сохраняем запрос для повторной попытки
                    android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.END_DELIVERY_BACK,
                        orderNames = orderName
                    )
                    
                    Result.failure(Exception("Ошибка отмены статуса доставки: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка отмены статуса доставки", exception)
                
                // При любой ошибке сохраняем запрос для повторной попытки
                android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                try {
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.END_DELIVERY_BACK,
                        orderNames = orderName
                    )
                } catch (e: Exception) {
                    android.util.Log.e("AuthRepository", "Ошибка сохранения запроса в офлайн", e)
                }
                
                Result.failure(exception)
            }
        }
    }

    override suspend fun setFile(orderName: String, fileBase64: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Если фото уже отправлено — не добавляем в очередь повторно
                if (isPhotoSent(orderName)) {
                    android.util.Log.d("AuthRepository", "Фото уже отправлено ранее, пропускаем: $orderName")
                    return@withContext Result.success(Unit)
                }

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос отправки файла в офлайн режиме: $orderName")

                    if (pendingRequestRepository.hasQueuedRequest(PendingRequestType.SET_FILE, orderName)) {
                        android.util.Log.d("AuthRepository", "Запрос уже в очереди, пропускаем дубль: $orderName")
                        return@withContext Result.success(Unit)
                    }

                    // Сохраняем запрос для последующей отправки
                    val requestId = pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.SET_FILE,
                        orderNames = "$orderName:$fileBase64" // Используем формат "orderName:fileBase64"
                    )

                    android.util.Log.d("AuthRepository", "Запрос отправки файла сохранен с ID: $requestId")
                    return@withContext Result.success(Unit)
                }

                // Создаем запрос для отправки файла
                val request = SetFileRequest(
                    name = "setfile",
                    ordername = orderName,
                    file = fileBase64
                )

                android.util.Log.d("AuthRepository", "=== SENDING FILE TO 1C ===")
                android.util.Log.d("AuthRepository", "Order name: $orderName")
                android.util.Log.d("AuthRepository", "File size (base64): ${fileBase64.length} characters")
                android.util.Log.d("AuthRepository", "Request body: ${request.copy(file = "[FILE_DATA]")}") // Не логируем сам файл

                val response = authApiService.setFile(request)

                android.util.Log.d("AuthRepository", "Set file response code: ${response.code()}")
                
                if (response.isSuccessful) {
                    android.util.Log.d("AuthRepository", "File sent successfully")
                    // Сохраняем статус отправки фото
                    markPhotoAsSent(orderName)
                    Result.success(Unit)
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")

                    // При ошибке сохраняем в очередь только если ещё не в очереди
                    if (!pendingRequestRepository.hasQueuedRequest(PendingRequestType.SET_FILE, orderName)) {
                        android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                        pendingRequestRepository.addPendingRequest(
                            type = PendingRequestType.SET_FILE,
                            orderNames = "$orderName:$fileBase64"
                        )
                    } else {
                        android.util.Log.d("AuthRepository", "Ошибка отправки, запрос уже в очереди: $orderName")
                    }

                    Result.failure(Exception("Ошибка отправки файла: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка отправки файла", exception)

                // При исключении сохраняем в очередь только если ещё не в очереди
                try {
                    if (!pendingRequestRepository.hasQueuedRequest(PendingRequestType.SET_FILE, orderName)) {
                        android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                        pendingRequestRepository.addPendingRequest(
                            type = PendingRequestType.SET_FILE,
                            orderNames = "$orderName:$fileBase64"
                        )
                    } else {
                        android.util.Log.d("AuthRepository", "Исключение при отправке, запрос уже в очереди: $orderName")
                    }
                } catch (e: Exception) {
                    android.util.Log.e("AuthRepository", "Ошибка сохранения запроса в офлайн", e)
                }

                Result.failure(exception)
            }
        }
    }

    override suspend fun getServiceList(): Result<List<String>> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Создаем запрос для получения списка услуг
                val request = GetServiceListRequest(name = "getservicelist")

                android.util.Log.d("AuthRepository", "=== GETTING SERVICE LIST ===")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.getServiceList(request)

                android.util.Log.d("AuthRepository", "Service list response code: ${response.code()}")
                
                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody != null && responseBody.isNotEmpty()) {
                        android.util.Log.d("AuthRepository", "Service list loaded successfully: ${responseBody.size} services")
                        android.util.Log.d("AuthRepository", "Services: $responseBody")
                        Result.success(responseBody)
                    } else {
                        android.util.Log.e("AuthRepository", "Service list is empty or null")
                        Result.failure(Exception("Список услуг пуст"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    Result.failure(Exception("Ошибка загрузки списка услуг: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка загрузки списка услуг", exception)
                Result.failure(exception)
            }
        }
    }

    override suspend fun addService(
        orderName: String,
        serviceName: String,
        floors: Int,
        quantity: Int,
        comment: String,
        performers: String,
        routeDate: String
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }
                
                // Получаем логин авторизованного водителя
                val driverLogin = prefs.getString("driver_login", null) ?: "Неизвестный водитель"
                
                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос добавления услуги в офлайн режиме: $orderName -> $serviceName")
                    
                    // Сохраняем запрос для последующей отправки
                    // Формат: "orderName:serviceName:floors:quantity:comment:performers:driverLogin:routeDate"
                    val requestId = pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.ADD_SERVICE,
                        orderNames = "$orderName:$serviceName:$floors:$quantity:$comment:$performers:$driverLogin:$routeDate"
                    )
                    
                    android.util.Log.d("AuthRepository", "Запрос добавления услуги сохранен с ID: $requestId")
                    return@withContext Result.success(Unit)
                }
                
                // Создаем запрос для добавления услуги
                val request = AddServiceRequest(
                    name = "addservice",
                    ordername = orderName,
                    servicename = serviceName,
                    floors = floors,
                    quantity = quantity,
                    comment = comment,
                    performers = performers,
                    createdby = driverLogin,
                    dt = routeDate // Используем дату маршрута вместо текущей даты
                )

                android.util.Log.d("AuthRepository", "=== ADDING SERVICE ===")
                android.util.Log.d("AuthRepository", "API URL: https://vdomokna.com/logistic/c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
                android.util.Log.d("AuthRepository", "Order name: $orderName")
                android.util.Log.d("AuthRepository", "Service name: $serviceName")
                android.util.Log.d("AuthRepository", "Floors: $floors")
                android.util.Log.d("AuthRepository", "Quantity: $quantity")
                android.util.Log.d("AuthRepository", "Comment: $comment")
                android.util.Log.d("AuthRepository", "Performers: $performers")
                android.util.Log.d("AuthRepository", "Created by: ${request.createdby}")
                android.util.Log.d("AuthRepository", "Route date (dt): ${request.dt}")
                android.util.Log.d("AuthRepository", "⚠️ ВАЖНО: Используется дата МАРШРУТА, а не текущая дата!")
                android.util.Log.d("AuthRepository", "Request body: $request")
                android.util.Log.d("AuthRepository", "Request JSON: {\"name\":\"${request.name}\",\"ordername\":\"${request.ordername}\",\"servicename\":\"${request.servicename}\",\"floors\":${request.floors},\"quantity\":${request.quantity},\"comment\":\"${request.comment}\",\"performers\":\"${request.performers}\",\"createdby\":\"${request.createdby}\",\"dt\":\"${request.dt}\"}")

                val response = authApiService.addService(request)

                android.util.Log.d("AuthRepository", "Add service response code: ${response.code()}")
                android.util.Log.d("AuthRepository", "Response headers: ${response.headers()}")
                
                // Логируем сырой JSON ответ
                val rawResponse = response.raw().toString()
                android.util.Log.d("AuthRepository", "Raw response: $rawResponse")
                
                if (response.isSuccessful) {
                    val responseBody = response.body()
                    
                    // Логируем полное тело ответа в JSON формате
                    android.util.Log.d("AuthRepository", "Response body (raw): ${responseBody.toString()}")
                    
                    if (responseBody != null) {
                        android.util.Log.d("AuthRepository", "Response result: ${responseBody.result}")
                        android.util.Log.d("AuthRepository", "Response message: ${responseBody.message}")
                        
                        if (responseBody.result) {
                            // Успешно записано
                            android.util.Log.d("AuthRepository", "Service added successfully: ${responseBody.message}")
                            return@withContext Result.success(Unit)
                        } else {
                            // Сервер вернул result = false
                            android.util.Log.e("AuthRepository", "Service not added: ${responseBody.message}")
                            return@withContext Result.failure(Exception(responseBody.message))
                        }
                    } else {
                        android.util.Log.e("AuthRepository", "Response body is null")
                        return@withContext Result.failure(Exception("Пустой ответ от сервера"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке сохраняем запрос для повторной попытки
                    android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                    val driverLoginForRetry = prefs.getString("driver_login", null) ?: "Неизвестный водитель"
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.ADD_SERVICE,
                        orderNames = "$orderName:$serviceName:$floors:$quantity:$comment:$performers:$driverLoginForRetry:$routeDate"
                    )
                    
                    return@withContext Result.failure(Exception("Ошибка добавления услуги: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка добавления услуги", exception)
                
                // При исключении сохраняем запрос для повторной попытки
                android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                val driverLoginForRetry = prefs.getString("driver_login", null) ?: "Неизвестный водитель"
                pendingRequestRepository.addPendingRequest(
                    type = PendingRequestType.ADD_SERVICE,
                    orderNames = "$orderName:$serviceName:$floors:$quantity:$comment:$performers:$driverLoginForRetry:$routeDate"
                )
                
                return@withContext Result.failure(exception)
            }
        }
    }

    override suspend fun deleteService(
        orderName: String,
        serviceName: String,
        routeDate: String
    ): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }
                
                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос удаления услуги в офлайн режиме: $orderName -> $serviceName")
                    
                    // Сохраняем запрос для последующей отправки
                    // Формат: "orderName:serviceName:routeDate"
                    val requestId = pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.DELETE_SERVICE,
                        orderNames = "$orderName:$serviceName:$routeDate"
                    )
                    
                    android.util.Log.d("AuthRepository", "Запрос удаления услуги сохранен с ID: $requestId")
                    return@withContext Result.success(Unit)
                }
                
                // Создаем запрос для удаления услуги
                val request = DeleteServiceRequest(
                    name = "servicedelete",
                    ordername = orderName,
                    servicename = serviceName,
                    dt = routeDate // Используем дату маршрута вместо текущей даты
                )

                android.util.Log.d("AuthRepository", "=== DELETING SERVICE ===")
                android.util.Log.d("AuthRepository", "API URL: https://vdomokna.com/logistic/c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
                android.util.Log.d("AuthRepository", "Order name: $orderName")
                android.util.Log.d("AuthRepository", "Service name: $serviceName")
                android.util.Log.d("AuthRepository", "Route date (dt): ${request.dt}")
                android.util.Log.d("AuthRepository", "⚠️ ВАЖНО: Используется дата МАРШРУТА, а не текущая дата!")
                android.util.Log.d("AuthRepository", "Request body: $request")
                android.util.Log.d("AuthRepository", "Request JSON: {\"name\":\"${request.name}\",\"ordername\":\"${request.ordername}\",\"servicename\":\"${request.servicename}\",\"dt\":\"${request.dt}\"}")

                val response = authApiService.deleteService(request)

                android.util.Log.d("AuthRepository", "Delete service response code: ${response.code()}")
                android.util.Log.d("AuthRepository", "Response headers: ${response.headers()}")
                
                // Логируем сырой JSON ответ
                val rawResponse = response.raw().toString()
                android.util.Log.d("AuthRepository", "Raw response: $rawResponse")
                
                if (response.isSuccessful) {
                    val responseBody = response.body()
                    
                    // Логируем полное тело ответа в JSON формате
                    android.util.Log.d("AuthRepository", "Response body (raw): ${responseBody.toString()}")
                    
                    if (responseBody != null) {
                        android.util.Log.d("AuthRepository", "Response result: ${responseBody.result}")
                        android.util.Log.d("AuthRepository", "Response message: ${responseBody.message}")
                        
                        if (responseBody.result) {
                            // Успешно удалено
                            android.util.Log.d("AuthRepository", "Service deleted successfully: ${responseBody.message}")
                            return@withContext Result.success(Unit)
                        } else {
                            // Сервер вернул result = false
                            android.util.Log.e("AuthRepository", "Service not deleted: ${responseBody.message}")
                            return@withContext Result.failure(Exception(responseBody.message))
                        }
                    } else {
                        android.util.Log.e("AuthRepository", "Response body is null")
                        return@withContext Result.failure(Exception("Пустой ответ от сервера"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке сохраняем запрос для повторной попытки
                    android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.DELETE_SERVICE,
                        orderNames = "$orderName:$serviceName:$routeDate"
                    )
                    
                    return@withContext Result.failure(Exception("Ошибка удаления услуги: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка удаления услуги", exception)
                
                // При исключении сохраняем запрос для повторной попытки
                android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                pendingRequestRepository.addPendingRequest(
                    type = PendingRequestType.DELETE_SERVICE,
                    orderNames = "$orderName:$serviceName:$routeDate"
                )
                
                return@withContext Result.failure(exception)
            }
        }
    }

    // Методы для работы с грузчиками
    override suspend fun getUserList(): Result<List<CrewMember>> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Единоразовая подгрузка в день: если кэш свежий и не пустой — отдаем кэш
                val todayStr = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault()).format(java.util.Date())
                val crewCacheDate = prefs.getString("crew_cache_date", null)
                val cached = getSavedCrewMembers()
                if (!cached.isNullOrEmpty() && crewCacheDate == todayStr) {
                    android.util.Log.d("AuthRepository", "Crew cache is fresh for $todayStr, returning ${cached.size} items")
                    return@withContext Result.success(cached)
                }

                // Если нет интернета — возвращаем кэш
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, возвращаем сохраненный список грузчиков")
                    return@withContext Result.success(getSavedCrewMembers())
                }

                // Создаем запрос для получения списка грузчиков
                val request = GetUserListRequest(name = "getuserlist")

                android.util.Log.d("AuthRepository", "=== GETTING CREW MEMBERS LIST ===")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.getUserList(request)

                android.util.Log.d("AuthRepository", "Crew members response code: ${response.code()}")
                try {
                    android.util.Log.d("AuthRepository", "Crew members raw body: ${response.body()}")
                } catch (_: Exception) { }
                try {
                    android.util.Log.d("AuthRepository", "Crew members error body: ${response.errorBody()?.string()}")
                } catch (_: Exception) { }

                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody != null && responseBody.isNotEmpty()) {
                        android.util.Log.d("AuthRepository", "Crew members loaded successfully: ${responseBody.size} members")
                        
                        // Преобразуем CrewMemberResponse в CrewMember, используя id или guid
                        val crewMembers = responseBody.mapNotNull { crewResponse ->
                            val resolvedId = crewResponse.id ?: crewResponse.guid
                            if (resolvedId.isNullOrBlank()) null else CrewMember(
                                id = resolvedId,
                                name = crewResponse.name,
                                phone = crewResponse.phone ?: ""
                            )
                        }
                        
                        // Сохраняем список грузчиков локально
                        saveCrewMembersLocally(crewMembers)
                        // Помечаем кэш как свежий на сегодня
                        prefs.edit().putString("crew_cache_date", todayStr).apply()
                        
                        android.util.Log.d("AuthRepository", "Crew members saved locally: ${crewMembers.size} members; first: ${crewMembers.firstOrNull()}")
                        Result.success(crewMembers)
                    } else {
                        android.util.Log.w("AuthRepository", "Crew members list is empty or null. Trying RAW fallback parse...")
                        // РЕЗЕРВНЫЙ ПАРСИНГ СЫРОГО ОТВЕТА
                        try {
                            val rawResponse = authApiService.getUserListRaw(request)
                            if (rawResponse.isSuccessful) {
                                val rawString = rawResponse.body()?.string()
                                android.util.Log.d("AuthRepository", "RAW crew response: $rawString")
                                val parsed = parseCrewMembersRaw(rawString)
                                if (parsed.isNotEmpty()) {
                                    saveCrewMembersLocally(parsed)
                                    android.util.Log.d("AuthRepository", "Crew members parsed from RAW: ${parsed.size}")
                                    return@withContext Result.success(parsed)
                                }
                            } else {
                                android.util.Log.e("AuthRepository", "RAW crew HTTP error: ${rawResponse.code()} ${rawResponse.errorBody()?.string()}")
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("AuthRepository", "RAW parse failed", e)
                        }
                        // Если не получилось, возвращаем сохраненный список
                        Result.success(getSavedCrewMembers())
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке возвращаем сохраненный список
                    Result.success(getSavedCrewMembers())
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка получения списка грузчиков", exception)
                
                // При исключении возвращаем сохраненный список
                Result.success(getSavedCrewMembers())
            }
        }
    }

    // Пытаемся распарсить различные варианты сырых ответов 1С
    private fun parseCrewMembersRaw(raw: String?): List<CrewMember> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            // Вариант 1: чистый JSON-массив объектов [{"id":"..","name":"..","phone":".."}, ...]
            val json = org.json.JSONArray(raw)
            (0 until json.length()).mapNotNull { i ->
                val obj = json.optJSONObject(i)
                if (obj != null) {
                    val id = obj.optString("id").ifBlank { obj.optString("guid") }
                    val name = obj.optString("name").ifBlank { obj.optString("fio") }
                    val phone = obj.optString("phone")
                    if (id.isNotBlank() && name.isNotBlank()) CrewMember(id, name, phone ?: "") else null
                } else {
                    // Вариант 2: элемент — строка "GUID|ФИО|Телефон"
                    val asStr = json.optString(i)
                    parseCrewLine(asStr)
                }
            }
        } catch (_: Exception) {
            // Вариант 3: объект { data: [...]} или строковый массив через \n
            try {
                val obj = org.json.JSONObject(raw)
                if (obj.has("data")) {
                    val arr = obj.optJSONArray("data") ?: return emptyList()
                    (0 until arr.length()).mapNotNull { i ->
                        val item = arr.opt(i)
                        when (item) {
                            is org.json.JSONObject -> {
                                val id = item.optString("id").ifBlank { item.optString("guid") }
                                val name = item.optString("name").ifBlank { item.optString("fio") }
                                val phone = item.optString("phone")
                                if (id.isNotBlank() && name.isNotBlank()) CrewMember(id, name, phone ?: "") else null
                            }
                            is String -> parseCrewLine(item)
                            else -> null
                        }
                    }
                } else emptyList()
            } catch (_: Exception) {
                // Вариант 4: список строк
                raw.split('\n', '\r', ';')
                    .mapNotNull { parseCrewLine(it.trim()) }
            }
        }
    }

    private fun parseCrewLine(line: String?): CrewMember? {
        if (line.isNullOrBlank()) return null
        val parts = line.split('|')
        if (parts.size >= 2) {
            val id = parts[0].trim()
            val name = parts[1].trim()
            val phone = parts.getOrNull(2)?.trim() ?: ""
            if (id.isNotBlank() && name.isNotBlank()) return CrewMember(id, name, phone)
        }
        return null
    }

    override suspend fun saveSelectedCrew(selectedCrewIds: List<String>): Result<Unit> {
        return withContext(Dispatchers.IO) {
            // Объявляем переменные вне try блока для использования в catch
            var driverLogin: String? = null
            var currentDate: String? = null
            
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Получаем логин водителя
                driverLogin = prefs.getString("driver_login", null)
                    ?: credentialsManager.getSavedLogin()
                    ?: return@withContext Result.failure(Exception("Логин водителя не найден"))

                // Получаем текущую дату в формате dd.MM.yyyy
                currentDate = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                    .format(java.util.Date())

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем запрос сохранения экипажа для повторной попытки")
                    
                    // Сохраняем запрос для последующей отправки (формат: "crewIds,driverLogin,date")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.SAVE_CREW,
                        orderNames = "${selectedCrewIds.joinToString(",")}|$driverLogin|$currentDate"
                    )
                    
                    android.util.Log.d("AuthRepository", "Запрос сохранения экипажа сохранен")
                    return@withContext Result.success(Unit)
                }

                // Создаем запрос для сохранения выбранных грузчиков
                val request = SaveUsersRequest(
                    name = "saveusers",
                    username = driverLogin,
                    dt = currentDate,
                    item = selectedCrewIds
                )

                android.util.Log.d("AuthRepository", "=== SAVING SELECTED CREW ===")
                android.util.Log.d("AuthRepository", "Driver login: $driverLogin")
                android.util.Log.d("AuthRepository", "Date: $currentDate")
                android.util.Log.d("AuthRepository", "Selected crew IDs: $selectedCrewIds")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.saveUsers(request)

                android.util.Log.d("AuthRepository", "Save crew response code: ${response.code()}")

                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody != null) {
                        android.util.Log.d("AuthRepository", "Save crew response: ${responseBody.result}")
                        android.util.Log.d("AuthRepository", "Response message: ${responseBody.message}")
                        
                        if (responseBody.result) {
                            // Успешно сохранено
                            android.util.Log.d("AuthRepository", "Crew saved successfully: ${responseBody.message}")
                            return@withContext Result.success(Unit)
                        } else {
                            // Сервер вернул result = false
                            android.util.Log.e("AuthRepository", "Crew not saved: ${responseBody.message}")
                            return@withContext Result.failure(Exception(responseBody.message ?: "Ошибка сохранения экипажа"))
                        }
                    } else {
                        android.util.Log.e("AuthRepository", "Response body is null")
                        return@withContext Result.failure(Exception("Пустой ответ от сервера"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    
                    // При ошибке сохраняем запрос для повторной попытки
                    android.util.Log.d("AuthRepository", "Ошибка отправки, сохраняем запрос для повторной попытки")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.SAVE_CREW,
                        orderNames = "${selectedCrewIds.joinToString(",")}|$driverLogin|$currentDate"
                    )
                    
                    return@withContext Result.failure(Exception("Ошибка сохранения экипажа: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка сохранения экипажа", exception)
                
                // При исключении сохраняем запрос для повторной попытки
                // Если переменные не были инициализированы, получаем их заново
                if (driverLogin == null) {
                    driverLogin = prefs.getString("driver_login", null) ?: credentialsManager.getSavedLogin()
                }
                if (currentDate == null) {
                    currentDate = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                        .format(java.util.Date())
                }
                
                if (driverLogin != null && currentDate != null) {
                    android.util.Log.d("AuthRepository", "Исключение при отправке, сохраняем запрос для повторной попытки")
                    pendingRequestRepository.addPendingRequest(
                        type = PendingRequestType.SAVE_CREW,
                        orderNames = "${selectedCrewIds.joinToString(",")}|$driverLogin|$currentDate"
                    )
                }
                
                return@withContext Result.failure(exception)
            }
        }
    }

    override fun getSavedCrewMembers(): List<CrewMember> {
        return try {
            val ids = prefs.getString("available_crew_ids", null)?.split(",") ?: emptyList()
            val names = prefs.getString("available_crew_names", null)?.split(",") ?: emptyList()
            val phones = prefs.getString("available_crew_phones", null)?.split(",") ?: emptyList()
            
            if (ids.isEmpty() || names.isEmpty()) {
                emptyList()
            } else {
                ids.mapIndexed { index, id ->
                    CrewMember(
                        id = id.trim(),
                        name = names.getOrNull(index)?.trim() ?: "",
                        phone = phones.getOrNull(index)?.trim() ?: ""
                    )
                }
            }
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка чтения сохраненных грузчиков", e)
            emptyList()
        }
    }

    override fun saveCrewSelectionLocal(routeDate: String, selectedCrewIds: List<String>) {
        try {
            // Храним выбранных грузчиков по ключу, зависящему от даты маршрута
            prefs.edit()
                .putString("crew_selected_ids_$routeDate", selectedCrewIds.joinToString(","))
                .apply()
            android.util.Log.d("AuthRepository", "Crew selection saved locally for $routeDate: ${selectedCrewIds.joinToString()}")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка сохранения выбора экипажа локально", e)
        }
    }

    override fun getCrewSelectionLocal(routeDate: String): List<String> {
        return try {
            val raw = prefs.getString("crew_selected_ids_$routeDate", null) ?: return emptyList()
            raw.split(',').map { it.trim() }.filter { it.isNotBlank() }
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка чтения выбора экипажа локально", e)
            emptyList()
        }
    }

    private fun saveCrewMembersLocally(crewMembers: List<CrewMember>) {
        try {
            val editor = prefs.edit()
            val ids = crewMembers.map { it.id }.joinToString(",")
            val names = crewMembers.map { it.name }.joinToString(",")
            val phones = crewMembers.map { it.phone }.joinToString(",")
            
            editor.putString("available_crew_ids", ids)
                .putString("available_crew_names", names)
                .putString("available_crew_phones", phones)
                .apply()
            
            android.util.Log.d("AuthRepository", "Crew members saved locally: ${crewMembers.size} members")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка сохранения грузчиков локально", e)
        }
    }

    // Методы для работы с сохраненными учетными данными
    override fun getSavedLogin(): String? {
        return credentialsManager.getSavedLogin()
    }

    override fun getSavedPassword(): String? {
        return credentialsManager.getSavedPassword()
    }

    override fun hasSavedCredentials(): Boolean {
        return credentialsManager.hasSavedCredentials()
    }

    override fun clearSavedCredentials() {
        credentialsManager.clearCredentials()
    }
    
    override fun markPhotoAsSent(orderId: String) {
        try {
            prefs.edit()
                .putBoolean("photo_sent_$orderId", true)
                .apply()
            android.util.Log.d("AuthRepository", "Фото акта отмечено как отправленное для заказа: $orderId")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка сохранения статуса отправки фото", e)
        }
    }
    
    override fun isPhotoSent(orderId: String): Boolean {
        return try {
            prefs.getBoolean("photo_sent_$orderId", false)
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка проверки статуса отправки фото", e)
            false
        }
    }
    
    // Методы для работы с временем начала/конца маршрута
    override suspend fun setRouteStartTime(time: String, routeDate: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Получаем логин водителя
                val driverLogin = prefs.getString("driver_login", null)
                    ?: credentialsManager.getSavedLogin()
                    ?: return@withContext Result.failure(Exception("Логин водителя не найден"))

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем время начала маршрута локально")
                    // Сохраняем локально для последующей синхронизации
                    saveRouteStartTimeLocally(routeDate, time)
                    return@withContext Result.failure(Exception("Нет подключения к интернету. Данные сохранены локально."))
                }

                // Создаем запрос для установки времени начала маршрута
                val request = SetTimeOutRequest(
                    name = "settimeout",
                    username = driverLogin,
                    time = time,
                    dt = routeDate
                )

                android.util.Log.d("AuthRepository", "=== SETTING ROUTE START TIME ===")
                android.util.Log.d("AuthRepository", "Username: $driverLogin")
                android.util.Log.d("AuthRepository", "Time: $time")
                android.util.Log.d("AuthRepository", "Date: $routeDate")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.setTimeOut(request)

                android.util.Log.d("AuthRepository", "Set route start time response code: ${response.code()}")

                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody != null) {
                        android.util.Log.d("AuthRepository", "Response result (raw): ${responseBody.result}")
                        android.util.Log.d("AuthRepository", "Response result (isSuccess): ${responseBody.isSuccess()}")
                        android.util.Log.d("AuthRepository", "Response message: ${responseBody.message}")
                        
                        // Проверяем успешность через isSuccess() или по сообщению
                        val isSuccessful = responseBody.isSuccess() || 
                            responseBody.message?.contains("добавлено", ignoreCase = true) == true ||
                            responseBody.message?.contains("записано", ignoreCase = true) == true
                        
                        if (isSuccessful) {
                            // Успешно отправлено - сохраняем локально
                            saveRouteStartTimeLocally(routeDate, time)
                            markRouteStartTimeSent(routeDate)
                            android.util.Log.d("AuthRepository", "Route start time set successfully")
                            return@withContext Result.success(Unit)
                        } else {
                            android.util.Log.e("AuthRepository", "Route start time not set: ${responseBody.message}")
                            return@withContext Result.failure(Exception(responseBody.message ?: "Ошибка установки времени начала маршрута"))
                        }
                    } else {
                        android.util.Log.e("AuthRepository", "Response body is null")
                        return@withContext Result.failure(Exception("Пустой ответ от сервера"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    return@withContext Result.failure(Exception("Ошибка отправки времени: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка установки времени начала маршрута", exception)
                return@withContext Result.failure(exception)
            }
        }
    }

    override suspend fun setRouteEndTime(time: String, routeDate: String): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                // Проверяем авторизацию
                val isLoggedIn = prefs.getBoolean("is_logged_in", false)
                if (!isLoggedIn) {
                    return@withContext Result.failure(Exception("Водитель не авторизован"))
                }

                // Получаем логин водителя
                val driverLogin = prefs.getString("driver_login", null)
                    ?: credentialsManager.getSavedLogin()
                    ?: return@withContext Result.failure(Exception("Логин водителя не найден"))

                // Проверяем наличие интернета
                if (!networkUtils.isNetworkAvailable()) {
                    android.util.Log.d("AuthRepository", "Нет интернета, сохраняем время конца маршрута локально")
                    saveRouteEndTimeLocally(routeDate, time)
                    return@withContext Result.failure(Exception("Нет подключения к интернету. Данные сохранены локально."))
                }

                // Создаем запрос для установки времени конца маршрута
                val request = SetTimeInRequest(
                    name = "settimein",
                    username = driverLogin,
                    time = time,
                    dt = routeDate
                )

                android.util.Log.d("AuthRepository", "=== SETTING ROUTE END TIME ===")
                android.util.Log.d("AuthRepository", "Username: $driverLogin")
                android.util.Log.d("AuthRepository", "Time: $time")
                android.util.Log.d("AuthRepository", "Date: $routeDate")
                android.util.Log.d("AuthRepository", "Request body: $request")

                val response = authApiService.setTimeIn(request)

                android.util.Log.d("AuthRepository", "Set route end time response code: ${response.code()}")

                if (response.isSuccessful) {
                    val responseBody = response.body()
                    if (responseBody != null) {
                        android.util.Log.d("AuthRepository", "Response result (raw): ${responseBody.result}")
                        android.util.Log.d("AuthRepository", "Response result (isSuccess): ${responseBody.isSuccess()}")
                        android.util.Log.d("AuthRepository", "Response message: ${responseBody.message}")
                        
                        // Проверяем успешность через isSuccess() или по сообщению
                        val isSuccessful = responseBody.isSuccess() || 
                            responseBody.message?.contains("добавлено", ignoreCase = true) == true ||
                            responseBody.message?.contains("записано", ignoreCase = true) == true
                        
                        if (isSuccessful) {
                            // Успешно отправлено - сохраняем локально
                            saveRouteEndTimeLocally(routeDate, time)
                            markRouteEndTimeSent(routeDate)
                            android.util.Log.d("AuthRepository", "Route end time set successfully")
                            return@withContext Result.success(Unit)
                        } else {
                            android.util.Log.e("AuthRepository", "Route end time not set: ${responseBody.message}")
                            return@withContext Result.failure(Exception(responseBody.message ?: "Ошибка установки времени конца маршрута"))
                        }
                    } else {
                        android.util.Log.e("AuthRepository", "Response body is null")
                        return@withContext Result.failure(Exception("Пустой ответ от сервера"))
                    }
                } else {
                    val errorBody = response.errorBody()?.string() ?: "Unknown error"
                    android.util.Log.e("AuthRepository", "HTTP Error ${response.code()}: $errorBody")
                    return@withContext Result.failure(Exception("Ошибка отправки времени: ${response.code()}"))
                }
            } catch (exception: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка установки времени конца маршрута", exception)
                return@withContext Result.failure(exception)
            }
        }
    }

    override fun isRouteStartTimeSent(routeDate: String): Boolean {
        return try {
            prefs.getBoolean("route_start_sent_$routeDate", false)
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка проверки статуса отправки времени начала", e)
            false
        }
    }

    override fun isRouteEndTimeSent(routeDate: String): Boolean {
        return try {
            prefs.getBoolean("route_end_sent_$routeDate", false)
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка проверки статуса отправки времени конца", e)
            false
        }
    }

    override fun getRouteStartTime(routeDate: String): String? {
        return try {
            prefs.getString("route_start_time_$routeDate", null)
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка получения времени начала маршрута", e)
            null
        }
    }

    override fun getRouteEndTime(routeDate: String): String? {
        return try {
            prefs.getString("route_end_time_$routeDate", null)
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка получения времени конца маршрута", e)
            null
        }
    }

    private fun saveRouteStartTimeLocally(routeDate: String, time: String) {
        try {
            prefs.edit()
                .putString("route_start_time_$routeDate", time)
                .apply()
            android.util.Log.d("AuthRepository", "Время начала маршрута сохранено локально: $time для даты $routeDate")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка сохранения времени начала маршрута", e)
        }
    }

    private fun saveRouteEndTimeLocally(routeDate: String, time: String) {
        try {
            prefs.edit()
                .putString("route_end_time_$routeDate", time)
                .apply()
            android.util.Log.d("AuthRepository", "Время конца маршрута сохранено локально: $time для даты $routeDate")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка сохранения времени конца маршрута", e)
        }
    }

    private fun markRouteStartTimeSent(routeDate: String) {
        try {
            prefs.edit()
                .putBoolean("route_start_sent_$routeDate", true)
                .apply()
            android.util.Log.d("AuthRepository", "Время начала маршрута отмечено как отправленное для даты $routeDate")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка отметки времени начала как отправленного", e)
        }
    }

    private fun markRouteEndTimeSent(routeDate: String) {
        try {
            prefs.edit()
                .putBoolean("route_end_sent_$routeDate", true)
                .apply()
            android.util.Log.d("AuthRepository", "Время конца маршрута отмечено как отправленное для даты $routeDate")
        } catch (e: Exception) {
            android.util.Log.e("AuthRepository", "Ошибка отметки времени конца как отправленного", e)
        }
    }
    
    /**
     * Удаляет дубликаты услуг из массива serviceother.
     * Дубликаты определяются по уникальной комбинации: servicename + floors + quantity + comment + performers
     * Услуги с localId (добавленные локально) имеют приоритет над услугами от 1С
     */
    private fun deduplicateServiceOther(routes: List<com.example.oknavdom.domain.model.Route>): List<com.example.oknavdom.domain.model.Route> {
        android.util.Log.d("AuthRepository", "deduplicateServiceOther: Processing ${routes.size} routes")
        
        return routes.mapIndexed { routeIndex, route ->
            try {
                android.util.Log.d("AuthRepository", "deduplicateServiceOther: Route $routeIndex, stops: ${route.stops.size}")
                
                val updatedStops = route.stops.mapIndexed { stopIndex, stop ->
                    try {
                        android.util.Log.d("AuthRepository", "deduplicateServiceOther: Stop $stopIndex, orders: ${stop.orders.size}")
                        
                        val updatedOrders = stop.orders.mapIndexed { orderIndex, order ->
                            try {
                                android.util.Log.d("AuthRepository", "deduplicateServiceOther: Order $orderIndex (${order.id}), serviceother: ${order.serviceother?.size ?: 0}")
                                
                                if (order.serviceother.isNullOrEmpty()) {
                                    // Если нет услуг, возвращаем заказ без изменений
                                    order
                                } else {
                                    // Создаем уникальный ключ для каждой услуги
                                    data class ServiceKey(
                                        val servicename: String,
                                        val floors: Int,
                                        val quantity: Int,
                                        val comment: String,
                                        val performers: String
                                    )
                                    
                                    // Группируем услуги по уникальному ключу
                                    val uniqueServices = order.serviceother
                                        .groupBy { service ->
                                            ServiceKey(
                                                servicename = service.servicename,
                                                floors = service.floors,
                                                quantity = service.quantity,
                                                comment = service.comment,
                                                performers = service.performers
                                            )
                                        }
                                        .mapValues { (_, services) ->
                                            // Если есть услуга с localId (локальная), оставляем её
                                            // Иначе берем первую услугу из группы
                                            services.firstOrNull { it.localId != null } ?: services.first()
                                        }
                                        .values
                                        .toList()
                                    
                                    val removedCount = order.serviceother.size - uniqueServices.size
                                    if (removedCount > 0) {
                                        android.util.Log.d(
                                            "AuthRepository",
                                            "Удалено $removedCount дубликатов услуг из заказа ${order.id}"
                                        )
                                    }
                                    
                                    // Используем copy() для безопасного обновления
                                    order.copy(serviceother = uniqueServices)
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("AuthRepository", "Ошибка обработки заказа $orderIndex: ${e.message}", e)
                                // Возвращаем заказ без изменений
                                order
                            }
                        }
                        
                        // Используем copy() для безопасного обновления остановки
                        stop.copy(orders = updatedOrders)
                    } catch (e: Exception) {
                        android.util.Log.e("AuthRepository", "Ошибка обработки остановки $stopIndex: ${e.message}", e)
                        // Возвращаем остановку без изменений
                        stop
                    }
                }
                
                // Используем copy() для безопасного обновления маршрута
                route.copy(stops = updatedStops)
            } catch (e: Exception) {
                android.util.Log.e("AuthRepository", "Ошибка обработки маршрута $routeIndex: ${e.message}", e)
                // Возвращаем маршрут без изменений
                route
            }
        }
    }
}
