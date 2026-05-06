package com.example.oknavdom.data.sync

import android.content.Context
import com.example.oknavdom.data.network.NetworkUtils
import com.example.oknavdom.data.remote.AuthApiService
import com.example.oknavdom.domain.model.EndDeliveryRequest
import com.example.oknavdom.domain.model.EndDeliveryBackRequest
import com.example.oknavdom.domain.model.SetFileRequest
import com.example.oknavdom.domain.model.UpdateOrderStatusRequest
import com.example.oknavdom.domain.model.AddServiceRequest
import com.example.oknavdom.domain.model.DeleteServiceRequest
import com.example.oknavdom.domain.model.SaveUsersRequest
import com.example.oknavdom.domain.repository.PendingRequestRepository
import com.example.oknavdom.domain.repository.AuthRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PendingRequestSyncService @Inject constructor(
    private val pendingRequestRepository: PendingRequestRepository,
    private val authApiService: AuthApiService,
    private val networkUtils: NetworkUtils,
    private val authRepository: AuthRepository
) {
    
    suspend fun syncPendingRequests(): Boolean = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("PendingRequestSyncService", "Начинаем синхронизацию отложенных запросов")
            
            // Проверяем наличие интернета
            if (!networkUtils.isNetworkAvailable()) {
                android.util.Log.d("PendingRequestSyncService", "Нет интернета, пропускаем синхронизацию")
                return@withContext false
            }
            
            // Получаем снимок отложенных запросов (first() вместо collect, чтобы избежать
            // бесконечного цикла: updateRetryCount → Room emit → повторная обработка тех же записей)
            val requests = pendingRequestRepository.getAllPendingRequests().first()

            for (request in requests) {
                    try {
                        android.util.Log.d("PendingRequestSyncService", "Обрабатываем запрос: ${request.id}, заказы: ${request.orderNames}")
                        
                        when (request.type) {
                            com.example.oknavdom.domain.model.PendingRequestType.END_DELIVERY -> {
                                val endDeliveryRequest = EndDeliveryRequest(
                                    name = "enddelivery",
                                    ordername = request.orderNames
                                )
                                
                                val response = authApiService.endDelivery(endDeliveryRequest)
                                
                                if (response.isSuccessful) {
                                    android.util.Log.d("PendingRequestSyncService", "Запрос завершения доставки успешно отправлен: ${request.id}")
                                    pendingRequestRepository.deletePendingRequest(request.id)
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса завершения доставки ${request.id}: ${response.code()}")
                                    pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                }
                            }
                            
                            com.example.oknavdom.domain.model.PendingRequestType.UPDATE_ORDER_STATUS -> {
                                // Парсим orderNames в формате "orderName:status"
                                val parts = request.orderNames.split(":", limit = 2)
                                if (parts.size == 2) {
                                    val orderName = parts[0]
                                    val status = parts[1]
                                    
                                    val updateStatusRequest = UpdateOrderStatusRequest(
                                        name = "updatestatus",
                                        ordername = orderName,
                                        status = status
                                    )
                                    
                                    val response = authApiService.updateOrderStatus(updateStatusRequest)
                                    
                                    if (response.isSuccessful) {
                                        android.util.Log.d("PendingRequestSyncService", "Запрос обновления статуса успешно отправлен: ${request.id}")
                                        pendingRequestRepository.deletePendingRequest(request.id)
                                    } else {
                                        android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса обновления статуса ${request.id}: ${response.code()}")
                                        pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                    }
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Неверный формат данных для обновления статуса: ${request.orderNames}")
                                    pendingRequestRepository.deletePendingRequest(request.id) // Удаляем некорректный запрос
                                }
                            }
                            
                            com.example.oknavdom.domain.model.PendingRequestType.END_DELIVERY_BACK -> {
                                val endDeliveryBackRequest = EndDeliveryBackRequest(
                                    name = "enddeliveryback",
                                    ordername = request.orderNames
                                )
                                
                                val response = authApiService.endDeliveryBack(endDeliveryBackRequest)
                                
                                if (response.isSuccessful) {
                                    android.util.Log.d("PendingRequestSyncService", "Запрос отмены статуса доставки успешно отправлен: ${request.id}")
                                    pendingRequestRepository.deletePendingRequest(request.id)
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса отмены статуса доставки ${request.id}: ${response.code()}")
                                    pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                }
                            }
                            
                            com.example.oknavdom.domain.model.PendingRequestType.SET_FILE -> {
                                // Парсим orderNames в формате "orderName:fileBase64"
                                val parts = request.orderNames.split(":", limit = 2)
                                if (parts.size == 2) {
                                    val orderName = parts[0]
                                    val fileBase64 = parts[1]

                                    if (authRepository.isPhotoSent(orderName)) {
                                        android.util.Log.d("PendingRequestSyncService", "Фото уже отправлено, удаляем дубль из очереди: $orderName")
                                        pendingRequestRepository.deletePendingRequest(request.id)
                                        continue
                                    }

                                    val setFileRequest = SetFileRequest(
                                        name = "setfile",
                                        ordername = orderName,
                                        file = fileBase64
                                    )

                                    val response = authApiService.setFile(setFileRequest)
                                    
                                    if (response.isSuccessful) {
                                        android.util.Log.d("PendingRequestSyncService", "Запрос отправки файла успешно отправлен: ${request.id}")
                                        // Сохраняем статус отправки фото
                                        authRepository.markPhotoAsSent(orderName)
                                        pendingRequestRepository.deletePendingRequest(request.id)
                                    } else {
                                        android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса файла ${request.id}: ${response.code()}")
                                        pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                    }
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Неверный формат данных для отправки файла: ${request.orderNames}")
                                    pendingRequestRepository.deletePendingRequest(request.id) // Удаляем некорректный запрос
                                }
                            }
                            
                            com.example.oknavdom.domain.model.PendingRequestType.ADD_SERVICE -> {
                                // Парсим orderNames в формате "orderName:serviceName:floors:quantity:comment:performers:driverLogin:routeDate"
                                val parts = request.orderNames.split(":", limit = 8)
                                if (parts.size == 8) {
                                    val orderName = parts[0]
                                    val serviceName = parts[1]
                                    val floors = parts[2].toIntOrNull() ?: 0
                                    val quantity = parts[3].toIntOrNull() ?: 0
                                    val comment = parts[4]
                                    val performers = parts[5]
                                    val driverLogin = parts[6]
                                    val routeDate = parts[7]
                                    
                                    val addServiceRequest = AddServiceRequest(
                                        name = "addservice",
                                        ordername = orderName,
                                        servicename = serviceName,
                                        floors = floors,
                                        quantity = quantity,
                                        comment = comment,
                                        performers = performers,
                                        createdby = driverLogin,
                                        dt = routeDate
                                    )
                                    
                                    val response = authApiService.addService(addServiceRequest)
                                    
                                    if (response.isSuccessful) {
                                        val responseBody = response.body()
                                        if (responseBody != null && responseBody.result) {
                                            android.util.Log.d("PendingRequestSyncService", "Запрос добавления услуги успешно отправлен: ${request.id}")
                                            pendingRequestRepository.deletePendingRequest(request.id)
                                        } else {
                                            android.util.Log.e("PendingRequestSyncService", "Сервер вернул ошибку при добавлении услуги ${request.id}: ${responseBody?.message}")
                                            pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                        }
                                    } else {
                                        android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса добавления услуги ${request.id}: ${response.code()}")
                                        pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                    }
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Неверный формат данных для добавления услуги: ${request.orderNames}")
                                    pendingRequestRepository.deletePendingRequest(request.id) // Удаляем некорректный запрос
                                }
                            }
                            
                            com.example.oknavdom.domain.model.PendingRequestType.DELETE_SERVICE -> {
                                // Парсим orderNames в формате "orderName:serviceName:routeDate"
                                val parts = request.orderNames.split(":", limit = 3)
                                if (parts.size == 3) {
                                    val orderName = parts[0]
                                    val serviceName = parts[1]
                                    val routeDate = parts[2]
                                    
                                    val deleteServiceRequest = DeleteServiceRequest(
                                        name = "servicedelete",
                                        ordername = orderName,
                                        servicename = serviceName,
                                        dt = routeDate
                                    )
                                    
                                    val response = authApiService.deleteService(deleteServiceRequest)
                                    
                                    if (response.isSuccessful) {
                                        val responseBody = response.body()
                                        if (responseBody != null && responseBody.result) {
                                            android.util.Log.d("PendingRequestSyncService", "Запрос удаления услуги успешно отправлен: ${request.id}")
                                            pendingRequestRepository.deletePendingRequest(request.id)
                                        } else {
                                            android.util.Log.e("PendingRequestSyncService", "Сервер вернул ошибку при удалении услуги ${request.id}: ${responseBody?.message}")
                                            pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                        }
                                    } else {
                                        android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса удаления услуги ${request.id}: ${response.code()}")
                                        pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                    }
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Неверный формат данных для удаления услуги: ${request.orderNames}")
                                    pendingRequestRepository.deletePendingRequest(request.id) // Удаляем некорректный запрос
                                }
                            }
                            
                            com.example.oknavdom.domain.model.PendingRequestType.SAVE_CREW -> {
                                // Парсим orderNames в формате "crewId1,crewId2|driverLogin|date"
                                val parts = request.orderNames.split("|", limit = 3)
                                if (parts.size == 3) {
                                    val crewIds = parts[0].split(",").filter { it.isNotBlank() }
                                    val driverLogin = parts[1]
                                    val date = parts[2]
                                    
                                    val saveUsersRequest = SaveUsersRequest(
                                        name = "saveusers",
                                        username = driverLogin,
                                        dt = date,
                                        item = crewIds
                                    )
                                    
                                    val response = authApiService.saveUsers(saveUsersRequest)
                                    
                                    if (response.isSuccessful) {
                                        val responseBody = response.body()
                                        if (responseBody != null && responseBody.result) {
                                            android.util.Log.d("PendingRequestSyncService", "Запрос сохранения экипажа успешно отправлен: ${request.id}")
                                            pendingRequestRepository.deletePendingRequest(request.id)
                                        } else {
                                            android.util.Log.e("PendingRequestSyncService", "Сервер вернул ошибку при сохранении экипажа ${request.id}: ${responseBody?.message}")
                                            pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                        }
                                    } else {
                                        android.util.Log.e("PendingRequestSyncService", "Ошибка отправки запроса сохранения экипажа ${request.id}: ${response.code()}")
                                        pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                                    }
                                } else {
                                    android.util.Log.e("PendingRequestSyncService", "Неверный формат данных для сохранения экипажа: ${request.orderNames}")
                                    pendingRequestRepository.deletePendingRequest(request.id) // Удаляем некорректный запрос
                                }
                            }
                        }
                    } catch (exception: Exception) {
                        android.util.Log.e("PendingRequestSyncService", "Ошибка обработки запроса ${request.id}", exception)
                        pendingRequestRepository.updateRetryCount(request.id, request.retryCount + 1)
                    }
                }

            // Проверяем, есть ли запросы для повторной попытки
            val remainingCount = pendingRequestRepository.getPendingRequestsCount()
            if (remainingCount > 0) {
                android.util.Log.d("PendingRequestSyncService", "Осталось $remainingCount запросов для синхронизации")
                return@withContext false
            } else {
                android.util.Log.d("PendingRequestSyncService", "Все запросы успешно обработаны")
                return@withContext true
            }
            
        } catch (exception: Exception) {
            android.util.Log.e("PendingRequestSyncService", "Ошибка синхронизации", exception)
            return@withContext false
        }
    }
}