package com.example.oknavdom.ui.screen.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.model.Stop
import com.example.oknavdom.domain.model.Order
import com.example.oknavdom.domain.model.OrderStatus
import com.example.oknavdom.domain.model.ContactPerson
import com.example.oknavdom.domain.usecase.GetRoutesUseCase
import com.example.oknavdom.domain.repository.AuthRepository
import com.example.oknavdom.data.sync.SyncManager
import com.example.oknavdom.data.network.NetworkUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RoutesViewModel @Inject constructor(
    private val getRoutesUseCase: GetRoutesUseCase,
    val authRepository: AuthRepository,
    private val syncManager: SyncManager,
    private val networkUtils: NetworkUtils
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(RoutesUiState())
    val uiState: StateFlow<RoutesUiState> = _uiState.asStateFlow()

    private var lastLoadedDate: String? = null

    init {
        // Инициализируем синхронизацию
        syncManager.initialize()

        // Мониторим состояние сети
        viewModelScope.launch {
            networkUtils.getNetworkStateFlow().collect { isConnected ->
                _uiState.value = _uiState.value.copy(isOnline = isConnected)

                if (isConnected) {
                    // 1. Синхронизируем pending requests и ждём завершения
                    val syncOk = syncManager.syncAndAwait()
                    // 2. Обновляем статус отправки фото
                    updatePhotoSentStatus()
                    // 3. Обновляем маршрут только если sync прошёл и не осталось pending
                    val date = lastLoadedDate
                    if (syncOk && date != null) {
                        val remainingPending = syncManager.getPendingRequestsCount()
                        if (remainingPending == 0) {
                            loadRoutesForDate(date)
                        }
                    }
                }
            }
        }
        
        // Мониторим количество отложенных запросов и обновляем статус фото
        viewModelScope.launch {
            var previousPendingCount = 0
            while (true) {
                val pendingCount = syncManager.getPendingRequestsCount()
                _uiState.value = _uiState.value.copy(pendingSyncCount = pendingCount)
                
                // Если количество pending requests уменьшилось, проверяем статус отправки фото
                if (pendingCount < previousPendingCount) {
                    updatePhotoSentStatus()
                }
                previousPendingCount = pendingCount
                
                kotlinx.coroutines.delay(5000) // Проверяем каждые 5 секунд
            }
        }
    }
    
    fun loadRoutesForDate(date: String) {
        lastLoadedDate = date
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            getRoutesUseCase(date).onSuccess { routes ->
                val sortedStops = getSortedOrders(routes)
                val allOrders = sortedStops.flatMap { it.orders }
                val statistics = calculateOrderStatistics(allOrders)
                _uiState.value = _uiState.value.copy(
                    routes = routes,
                    sortedStops = sortedStops,
                    sortedOrders = allOrders, // Оставляем для обратной совместимости
                    orderStatistics = statistics,
                    isLoading = false,
                    error = null
                )
            }.onFailure { exception ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Неизвестная ошибка"
                )
            }
        }
    }
    
    fun refreshRoutes(date: String) {
        loadRoutesForDate(date)
    }
    
    fun markOrderAsDelivered(orderId: String) {
        val currentState = _uiState.value
        
        // Сначала запускаем анимацию
        _uiState.value = currentState.copy(
            animatingOrderId = orderId,
            preventScroll = true
        )
        
        // Обновляем статус заказа и пересчитываем ТОЛЬКО текущую остановку
        val targetStopIndex = currentState.sortedStops.indexOfFirst { stop ->
            stop.orders.any { it.order.id == orderId }
        }

        val updatedStops = currentState.sortedStops.mapIndexed { index, stopWithInfo ->
            if (index == targetStopIndex) {
                val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                    if (orderWithInfo.order.id == orderId) {
                        orderWithInfo.copy(status = OrderStatus.DELIVERED)
                    } else {
                        orderWithInfo
                    }
                }
                val stopStatus = when {
                    updatedOrders.all { it.status == OrderStatus.DELIVERED } -> OrderStatus.DELIVERED
                    updatedOrders.any { it.status in listOf(OrderStatus.CANCELLED, OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS) } -> OrderStatus.CANCELLED
                    updatedOrders.any { it.status == OrderStatus.IN_PROGRESS } -> OrderStatus.IN_PROGRESS
                    else -> OrderStatus.PENDING
                }
                stopWithInfo.copy(orders = updatedOrders, status = stopStatus)
            } else {
                stopWithInfo
            }
        }
        
        val allOrders = updatedStops.flatMap { it.orders }
        val updatedStatistics = calculateOrderStatistics(allOrders)
        
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = allOrders, // Оставляем для обратной совместимости
            orderStatistics = updatedStatistics,
            animatingOrderId = orderId,
            preventScroll = true
        )
        
        // Отправляем статус завершения доставки в 1С
        viewModelScope.launch {
            try {
                android.util.Log.d("RoutesViewModel", "Отправка статуса завершения доставки в 1С: $orderId")
                authRepository.endDelivery(orderId)
                    .onSuccess {
                        android.util.Log.d("RoutesViewModel", "Статус завершения доставки успешно отправлен в 1С")
                    }
                    .onFailure { exception ->
                        android.util.Log.e("RoutesViewModel", "Ошибка отправки статуса завершения доставки в 1С", exception)
                        // Не прерываем процесс, просто логируем ошибку
                    }
                
                // Также отправляем обновление статуса заказа
                val status1C = convertOrderStatusTo1C(OrderStatus.DELIVERED)
                authRepository.updateOrderStatus(orderId, status1C)
                    .onSuccess {
                        android.util.Log.d("RoutesViewModel", "Статус заказа успешно обновлен в 1С: $status1C")
                    }
                    .onFailure { exception ->
                        android.util.Log.e("RoutesViewModel", "Ошибка обновления статуса заказа в 1С", exception)
                    }
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка при отправке статуса в 1С", exception)
            }
        }
        
        // Через 500ms (после завершения анимации) перемещаем заказ вниз
        viewModelScope.launch {
            kotlinx.coroutines.delay(500)
            
            val finalSortedStops = updatedStops.map { stopWithInfo ->
                val sortedOrders = stopWithInfo.orders.sortedWith(
                    compareBy<OrderWithInfo> { orderWithInfo ->
                        when (orderWithInfo.status) {
                            OrderStatus.DELIVERED -> 1  // Доставленные в конец
                            else -> 0                   // Активные в начало
                        }
                    }.thenBy { it.routePosition } // Сортируем по позиции в маршруте
                )
                stopWithInfo.copy(orders = sortedOrders)
            }
            
            val finalAllOrders = finalSortedStops.flatMap { it.orders }
            
            _uiState.value = _uiState.value.copy(
                sortedStops = finalSortedStops,
                sortedOrders = finalAllOrders, // Оставляем для обратной совместимости
                animatingOrderId = null,
                preventScroll = false
            )
        }
    }
    
    fun cancelOrderStatus(orderId: String) {
        val currentState = _uiState.value
        
        // Обновляем статус заказа в структуре остановок
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                if (orderWithInfo.order.id == orderId) {
                    orderWithInfo.copy(status = OrderStatus.PENDING)
                } else {
                    orderWithInfo
                }
            }
            
            // Пересчитываем статус остановки
            val stopStatus = when {
                updatedOrders.all { it.status == OrderStatus.DELIVERED } -> OrderStatus.DELIVERED
                updatedOrders.any { it.status in listOf(OrderStatus.CANCELLED, OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS) } -> OrderStatus.CANCELLED
                updatedOrders.any { it.status == OrderStatus.IN_PROGRESS } -> OrderStatus.IN_PROGRESS
                else -> OrderStatus.PENDING
            }
            
            stopWithInfo.copy(orders = updatedOrders, status = stopStatus)
        }
        
        val allOrders = updatedStops.flatMap { it.orders }
        val updatedStatistics = calculateOrderStatistics(allOrders)
        
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = allOrders, // Оставляем для обратной совместимости
            orderStatistics = updatedStatistics
        )
    }

    fun showOrderDetailsDialog(orderId: String) {
        _uiState.value = _uiState.value.copy(
            showOrderDetailsDialog = true,
            selectedOrderId = orderId,
            selectedStatus = null
        )
    }

    fun hideOrderDetailsDialog() {
        _uiState.value = _uiState.value.copy(
            showOrderDetailsDialog = false,
            selectedOrderId = null,
            selectedStatus = null
        )
    }

    fun showOrderItemsDialog(orderId: String) {
        val order = _uiState.value.sortedOrders.find { it.order.id == orderId }?.order
        _uiState.value = _uiState.value.copy(
            showOrderItemsDialog = true,
            selectedOrderForItems = order
        )
    }

    fun hideOrderItemsDialog() {
        _uiState.value = _uiState.value.copy(
            showOrderItemsDialog = false,
            selectedOrderForItems = null
        )
    }

    fun selectStatus(status: OrderStatus) {
        _uiState.value = _uiState.value.copy(selectedStatus = status)
    }

    fun markStopAsDelivered(stopId: String) {
        val currentState = _uiState.value
        
        // Сначала запускаем анимацию
        _uiState.value = currentState.copy(
            animatingStopId = stopId,
            preventScroll = true
        )
        
        // Находим остановку и устанавливаем статус DELIVERED всем заказам
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            if (stopWithInfo.stop.id == stopId) {
                val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                    // Устанавливаем статус DELIVERED всем заказам на остановке
                    orderWithInfo.copy(status = OrderStatus.DELIVERED)
                }
                
                // Статус остановки всегда DELIVERED после нажатия "Все доставлено"
                stopWithInfo.copy(orders = updatedOrders, status = OrderStatus.DELIVERED)
            } else {
                stopWithInfo
            }
        }
        
        val allOrders = updatedStops.flatMap { it.orders }
        val updatedStatistics = calculateOrderStatistics(allOrders)
        
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = allOrders,
            orderStatistics = updatedStatistics,
            animatingStopId = stopId,
            preventScroll = true
        )
        
        // Отправляем статус завершения доставки в 1С
        viewModelScope.launch {
            try {
                // Получаем номера заказов для остановки
                val stopWithInfo = updatedStops.find { it.stop.id == stopId }
                val orderNames = stopWithInfo?.orders?.map { it.order.id }?.joinToString(",") ?: ""
                
                if (orderNames.isNotEmpty()) {
                    android.util.Log.d("RoutesViewModel", "Отправка статуса завершения доставки в 1С: $orderNames")
                    authRepository.endDelivery(orderNames)
                        .onSuccess {
                            android.util.Log.d("RoutesViewModel", "Статус успешно отправлен в 1С")
                        }
                        .onFailure { exception ->
                            android.util.Log.e("RoutesViewModel", "Ошибка отправки статуса в 1С", exception)
                            // Не прерываем процесс, просто логируем ошибку
                        }
                }
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка при отправке статуса в 1С", exception)
            }
        }
        
        // Через 500ms (после завершения анимации) перемещаем остановку вниз
        viewModelScope.launch {
            kotlinx.coroutines.delay(500)
            
            val finalSortedStops = updatedStops.sortedWith(
                compareBy<StopWithInfo> { stopWithInfo ->
                    when (stopWithInfo.status) {
                        OrderStatus.DELIVERED -> 1  // Доставленные в конец
                        else -> 0                   // Активные в начало
                    }
                }.thenBy { it.stopPosition } // Сортируем по позиции в маршруте
            )
            
            val finalAllOrders = finalSortedStops.flatMap { it.orders }
            
            _uiState.value = _uiState.value.copy(
                sortedStops = finalSortedStops,
                sortedOrders = finalAllOrders,
                animatingStopId = null,
                preventScroll = false
            )
        }
    }

    fun cancelStopStatus(stopId: String) {
        val currentState = _uiState.value
        
        // Сначала запускаем анимацию
        _uiState.value = currentState.copy(
            animatingStopId = stopId,
            preventScroll = true
        )
        
        // Находим остановку и возвращаем статус PENDING всем заказам
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            if (stopWithInfo.stop.id == stopId) {
                val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                    // Возвращаем статус PENDING всем заказам на остановке
                    orderWithInfo.copy(status = OrderStatus.PENDING)
                }
                
                // Статус остановки PENDING после отмены
                stopWithInfo.copy(orders = updatedOrders, status = OrderStatus.PENDING)
            } else {
                stopWithInfo
            }
        }
        
        val allOrders = updatedStops.flatMap { it.orders }
        val updatedStatistics = calculateOrderStatistics(allOrders)
        
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = allOrders,
            orderStatistics = updatedStatistics,
            animatingStopId = stopId,
            preventScroll = true
        )
        
        // Отправляем запрос отмены статуса доставки в 1С
        viewModelScope.launch {
            try {
                // Получаем номера заказов для остановки
                val stopWithInfo = updatedStops.find { it.stop.id == stopId }
                val orderNames = stopWithInfo?.orders?.map { it.order.id }?.joinToString(",") ?: ""
                
                if (orderNames.isNotEmpty()) {
                    android.util.Log.d("RoutesViewModel", "Отправка запроса отмены статуса доставки в 1С: $orderNames")
                    
                    // Отправляем запрос отмены для каждого заказа отдельно
                    stopWithInfo?.orders?.forEach { orderWithInfo ->
                        authRepository.endDeliveryBack(orderWithInfo.order.id)
                            .onSuccess {
                                android.util.Log.d("RoutesViewModel", "Статус отмены успешно отправлен в 1С для заказа: ${orderWithInfo.order.id}")
                            }
                            .onFailure { exception ->
                                android.util.Log.e("RoutesViewModel", "Ошибка отправки отмены статуса в 1С для заказа: ${orderWithInfo.order.id}", exception)
                                // Не прерываем процесс, просто логируем ошибку
                            }
                    }
                }
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка при отправке отмены статуса в 1С", exception)
            }
        }
        
        // Через 500ms (после завершения анимации) перемещаем остановку вверх
        viewModelScope.launch {
            kotlinx.coroutines.delay(500)
            
            val finalSortedStops = updatedStops.sortedWith(
                compareBy<StopWithInfo> { stopWithInfo ->
                    when (stopWithInfo.status) {
                        OrderStatus.DELIVERED -> 1  // Доставленные в конец
                        else -> 0                   // Активные в начало
                    }
                }.thenBy { it.stopPosition } // Сортируем по позиции в маршруте
            )
            
            val finalAllOrders = finalSortedStops.flatMap { it.orders }
            
            _uiState.value = _uiState.value.copy(
                sortedStops = finalSortedStops,
                sortedOrders = finalAllOrders,
                animatingStopId = null,
                preventScroll = false
            )
        }
    }

    fun sendActPhoto(orderId: String, fileBase64: String) {
        viewModelScope.launch {
            try {
                android.util.Log.d("RoutesViewModel", "Отправка фото акта в 1С для заказа: $orderId")
                authRepository.setFile(orderId, fileBase64)
                    .onSuccess {
                        android.util.Log.d("RoutesViewModel", "Фото акта успешно отправлено в 1С")
                        
                        // Статус отправки уже сохранен в AuthRepository.setFile
                        // Обновляем UI для отображения галочки
                        markOrderPhotoAsSent(orderId)
                    }
                    .onFailure { exception ->
                        android.util.Log.e("RoutesViewModel", "Ошибка отправки фото акта в 1С", exception)
                        // Если нет интернета, запрос сохранен в очередь и будет отправлен позже
                        // Галочка появится после успешной отправки через синхронизацию
                    }
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка при отправке фото акта в 1С", exception)
            }
        }
    }
    
    private fun markOrderPhotoAsSent(orderId: String) {
        val currentState = _uiState.value
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                if (orderWithInfo.order.id == orderId) {
                    val updatedOrder = orderWithInfo.order.copy(photoSent = true)
                    orderWithInfo.copy(order = updatedOrder)
                } else {
                    orderWithInfo
                }
            }
            stopWithInfo.copy(orders = updatedOrders)
        }
        
        val updatedAllOrders = currentState.sortedOrders.map { orderWithInfo ->
            if (orderWithInfo.order.id == orderId) {
                val updatedOrder = orderWithInfo.order.copy(photoSent = true)
                orderWithInfo.copy(order = updatedOrder)
            } else {
                orderWithInfo
            }
        }
        
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = updatedAllOrders
        )
    }
    
    /**
     * Обновляет статус отправки фото для всех заказов в текущем состоянии
     * Вызывается после успешной синхронизации pending requests
     */
    private fun updatePhotoSentStatus() {
        val currentState = _uiState.value
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                val photoSent = authRepository.isPhotoSent(orderWithInfo.order.id)
                if (orderWithInfo.order.photoSent != photoSent) {
                    val updatedOrder = orderWithInfo.order.copy(photoSent = photoSent)
                    orderWithInfo.copy(order = updatedOrder)
                } else {
                    orderWithInfo
                }
            }
            stopWithInfo.copy(orders = updatedOrders)
        }
        
        val updatedAllOrders = currentState.sortedOrders.map { orderWithInfo ->
            val photoSent = authRepository.isPhotoSent(orderWithInfo.order.id)
            if (orderWithInfo.order.photoSent != photoSent) {
                val updatedOrder = orderWithInfo.order.copy(photoSent = photoSent)
                orderWithInfo.copy(order = updatedOrder)
            } else {
                orderWithInfo
            }
        }
        
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = updatedAllOrders
        )
    }
    
    fun saveOrderStatus() {
        val currentState = _uiState.value
        val orderId = currentState.selectedOrderId
        val status = currentState.selectedStatus

        if (orderId != null && status != null) {
            // Сначала запускаем анимацию
            _uiState.value = currentState.copy(
                animatingOrderId = orderId,
                preventScroll = true
            )
            
            // Обновляем статус заказа в структуре остановок
            val updatedStops = currentState.sortedStops.map { stopWithInfo ->
                val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                    if (orderWithInfo.order.id == orderId) {
                        orderWithInfo.copy(status = status)
                    } else {
                        orderWithInfo
                    }
                }
                
                // Пересчитываем статус остановки на основе заказов
                val stopStatus = when {
                    updatedOrders.all { it.status == OrderStatus.DELIVERED } -> OrderStatus.DELIVERED
                    updatedOrders.any { it.status in listOf(OrderStatus.CANCELLED, OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS) } -> OrderStatus.CANCELLED
                    updatedOrders.any { it.status == OrderStatus.IN_PROGRESS } -> OrderStatus.IN_PROGRESS
                    else -> OrderStatus.PENDING
                }
                
                stopWithInfo.copy(orders = updatedOrders, status = stopStatus)
            }

            val allOrders = updatedStops.flatMap { it.orders }

            _uiState.value = currentState.copy(
                sortedStops = updatedStops,
                sortedOrders = allOrders, // Оставляем для обратной совместимости
                animatingOrderId = orderId,
                preventScroll = true,
                showOrderDetailsDialog = false,
                selectedOrderId = null,
                selectedStatus = null
            )
            
            // Отправляем обновление статуса заказа в 1С
            viewModelScope.launch {
                try {
                    val status1C = convertOrderStatusTo1C(status)
                    android.util.Log.d("RoutesViewModel", "Отправка обновления статуса заказа в 1С: $orderId -> $status1C")
                    authRepository.updateOrderStatus(orderId, status1C)
                        .onSuccess {
                            android.util.Log.d("RoutesViewModel", "Статус заказа успешно обновлен в 1С: $status1C")
                        }
                        .onFailure { exception ->
                            android.util.Log.e("RoutesViewModel", "Ошибка обновления статуса заказа в 1С", exception)
                            // Не прерываем процесс, просто логируем ошибку
                        }
                } catch (exception: Exception) {
                    android.util.Log.e("RoutesViewModel", "Ошибка при отправке статуса заказа в 1С", exception)
                }
            }
            
            // Через 500ms (после завершения анимации) перемещаем заказ вниз
            viewModelScope.launch {
                kotlinx.coroutines.delay(500)
                
                val finalSortedStops = updatedStops.map { stopWithInfo ->
                    val sortedOrders = stopWithInfo.orders.sortedWith(
                        compareBy<OrderWithInfo> { orderWithInfo ->
                            when (orderWithInfo.status) {
                                OrderStatus.DELIVERED, OrderStatus.CANCELLED, 
                                OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, 
                                OrderStatus.WRONG_ADDRESS -> 1  // Отмененные/доставленные в конец
                                else -> 0                       // Активные в начало
                            }
                        }.thenBy { it.routePosition } // Сортируем по позиции в маршруте
                    )
                    stopWithInfo.copy(orders = sortedOrders)
                }

                val finalAllOrders = finalSortedStops.flatMap { it.orders }

                _uiState.value = _uiState.value.copy(
                    sortedStops = finalSortedStops,
                    sortedOrders = finalAllOrders, // Оставляем для обратной совместимости
                    animatingOrderId = null,
                    preventScroll = false
                )
            }
        }
    }
    
    private fun getSortedOrders(routes: List<Route>): List<StopWithInfo> {
        val allStopsWithInfo = mutableListOf<StopWithInfo>()
        var stopPosition = 0
        
        // Сохраняем порядок маршрута: сначала по маршрутам, потом по остановкам
        routes.forEach { route ->
            route.stops.forEach { stop ->
                val ordersWithInfo = stop.orders.mapIndexed { orderIndex, order ->
                    // Конвертируем статус из 1С в внутренний OrderStatus
                    val orderStatus = convert1CStatusToOrderStatus(
                        order.status, 
                        order.deliveryend
                    )
                    
                    // Проверяем, было ли отправлено фото акта для этого заказа
                    val photoSent = authRepository.isPhotoSent(order.id)
                    
                    OrderWithInfo(
                        order = order.copy(photoSent = photoSent),
                        address = stop.address,
                        deliveryTime = stop.deliveryTime,
                        status = orderStatus,
                        routePosition = stopPosition * 1000 + orderIndex // Присваиваем позицию в маршруте
                    )
                }
                val sortedOrdersWithInfo = ordersWithInfo.sortedWith(
                    compareBy<OrderWithInfo> { orderStatusSortWeight(it.status) }
                        .thenBy { it.routePosition }
                )
                
                // Вычисляем статус остановки на основе заказов и статуса остановки из 1С
                val stopStatus = when {
                    stop.enddelivery -> OrderStatus.DELIVERED // Если остановка помечена как завершенная в 1С
                    sortedOrdersWithInfo.all { it.status == OrderStatus.DELIVERED } -> OrderStatus.DELIVERED
                    sortedOrdersWithInfo.any { it.status in listOf(OrderStatus.CANCELLED, OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS) } -> OrderStatus.CANCELLED
                    sortedOrdersWithInfo.any { it.status == OrderStatus.IN_PROGRESS } -> OrderStatus.IN_PROGRESS
                    else -> OrderStatus.PENDING
                }
                
                // Создаем остановку с информацией о заказчике и контакте из первого заказа
                val stopWithCustomerInfo =                 if (stop.orders.isNotEmpty()) {
                    val firstOrder = stop.orders.first()
                    stop.copy(
                        customerName = firstOrder.customerName,
                        contactPerson = firstOrder.contactPerson,
                        countorders = stop.orders.size,
                        enddelivery = stop.enddelivery
                    )
                } else {
                    stop.copy(
                        customerName = null,
                        contactPerson = null,
                        countorders = 0,
                        enddelivery = stop.enddelivery
                    )
                }
                
                allStopsWithInfo.add(
                    StopWithInfo(
                        stop = stopWithCustomerInfo,
                        orders = sortedOrdersWithInfo,
                        stopPosition = stopPosition++,
                        status = stopStatus
                    )
                )
            }
        }
        
        return allStopsWithInfo.sortedWith(
            compareBy<StopWithInfo> { stopStatusSortWeight(it.status) }
                .thenBy { it.stopPosition }
        )
    }

    private fun orderStatusSortWeight(status: OrderStatus): Int {
        return when (status) {
            OrderStatus.DELIVERED,
            OrderStatus.CANCELLED,
            OrderStatus.POSTPONED,
            OrderStatus.CUSTOMER_ABSENT,
            OrderStatus.WRONG_ADDRESS -> 1
            else -> 0
        }
    }

    private fun stopStatusSortWeight(status: OrderStatus): Int {
        return when (status) {
            OrderStatus.DELIVERED -> 2
            OrderStatus.CANCELLED,
            OrderStatus.POSTPONED,
            OrderStatus.CUSTOMER_ABSENT,
            OrderStatus.WRONG_ADDRESS -> 1
            else -> 0
        }
    }
    
    private fun calculateOrderStatistics(orders: List<OrderWithInfo>): OrderStatistics {
        val totalOrders = orders.size
        val deliveredOrders = orders.count { it.status == OrderStatus.DELIVERED }
        val pendingOrders = orders.count { it.status == OrderStatus.PENDING }
        val otherStatusOrders = totalOrders - deliveredOrders - pendingOrders
        
        return OrderStatistics(
            totalOrders = totalOrders,
            deliveredOrders = deliveredOrders,
            pendingOrders = pendingOrders,
            otherStatusOrders = otherStatusOrders
        )
    }
    
    suspend fun getSpecification(orderName: String): Result<String> {
        return authRepository.getSpecification(orderName)
    }
    
    /**
     * Загружает список доступных услуг
     */
    fun loadServiceList(callback: (Result<List<String>>) -> Unit) {
        viewModelScope.launch {
            try {
                android.util.Log.d("RoutesViewModel", "Загрузка списка услуг")
                val result = authRepository.getServiceList()
                callback(result)
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка загрузки списка услуг", exception)
                callback(Result.failure(exception))
            }
        }
    }
    
    /**
     * Находит дату маршрута по номеру заказа
     */
    private fun getRouteDateForOrder(orderName: String): String? {
        val currentState = _uiState.value
        for (route in currentState.routes) {
            for (stop in route.stops) {
                for (order in stop.orders) {
                    if (order.id == orderName) {
                        return route.date
                    }
                }
            }
        }
        return null
    }
    
    /**
     * Добавляет услугу к заказу
     */
    fun addService(
        orderName: String,
        serviceName: String,
        floors: Int,
        quantity: Int,
        comment: String,
        performers: String,
        callback: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                android.util.Log.d("RoutesViewModel", "Добавление услуги к заказу: $orderName")
                
                // Находим дату маршрута для этого заказа
                val routeDate = getRouteDateForOrder(orderName)
                if (routeDate == null) {
                    android.util.Log.e("RoutesViewModel", "Не удалось найти дату маршрута для заказа $orderName")
                    callback(Result.failure(Exception("Не удалось определить дату маршрута")))
                    return@launch
                }
                
                android.util.Log.d("RoutesViewModel", "Дата маршрута для заказа $orderName: $routeDate")
                
                val result = authRepository.addService(
                    orderName = orderName,
                    serviceName = serviceName,
                    floors = floors,
                    quantity = quantity,
                    comment = comment,
                    performers = performers,
                    routeDate = routeDate
                )
                
                // Если услуга успешно добавлена, обновляем локальное состояние
                result.onSuccess {
                    android.util.Log.d("RoutesViewModel", "Услуга успешно добавлена, обновляем UI")
                    addServiceToLocalState(orderName, serviceName, floors, quantity, comment, performers)
                }
                
                callback(result)
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка добавления услуги", exception)
                callback(Result.failure(exception))
            }
        }
    }
    
    /**
     * Удаляет услугу водителя
     */
    fun deleteService(
        orderName: String,
        serviceName: String,
        callback: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            try {
                android.util.Log.d("RoutesViewModel", "Удаление услуги: заказ=$orderName, услуга=$serviceName")
                
                // Находим дату маршрута для этого заказа
                val routeDate = getRouteDateForOrder(orderName)
                if (routeDate == null) {
                    android.util.Log.e("RoutesViewModel", "Не удалось найти дату маршрута для заказа $orderName")
                    callback(Result.failure(Exception("Не удалось определить дату маршрута")))
                    return@launch
                }
                
                android.util.Log.d("RoutesViewModel", "Дата маршрута для заказа $orderName: $routeDate")
                
                val result = authRepository.deleteService(
                    orderName = orderName,
                    serviceName = serviceName,
                    routeDate = routeDate
                )
                
                // Если услуга успешно удалена, обновляем локальное состояние
                result.onSuccess {
                    android.util.Log.d("RoutesViewModel", "Услуга успешно удалена, обновляем UI")
                    deleteServiceFromLocalState(orderName, serviceName)
                }
                
                callback(result)
            } catch (exception: Exception) {
                android.util.Log.e("RoutesViewModel", "Ошибка удаления услуги", exception)
                callback(Result.failure(exception))
            }
        }
    }
    
    /**
     * Удаляет услугу из локального состояния заказа для немедленного отображения
     */
    private fun deleteServiceFromLocalState(
        orderName: String,
        serviceName: String
    ) {
        val currentState = _uiState.value
        
        // Обновляем остановки
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                if (orderWithInfo.order.id == orderName) {
                    val currentServiceOther = orderWithInfo.order.serviceother ?: emptyList()
                    // Удаляем первую услугу с таким названием
                    val indexToRemove = currentServiceOther.indexOfFirst { it.servicename == serviceName }
                    val updatedServiceOther = if (indexToRemove >= 0) {
                        currentServiceOther.filterIndexed { index, _ -> index != indexToRemove }
                    } else {
                        currentServiceOther
                    }
                    val updatedOrder = orderWithInfo.order.copy(serviceother = updatedServiceOther)
                    orderWithInfo.copy(order = updatedOrder)
                } else {
                    orderWithInfo
                }
            }
            stopWithInfo.copy(orders = updatedOrders)
        }
        
        // Обновляем sortedOrders для обратной совместимости
        val updatedSortedOrders = updatedStops.flatMap { it.orders }
        
        // Обновляем состояние
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = updatedSortedOrders
        )
        
        android.util.Log.d("RoutesViewModel", "Услуга удалена из локального состояния заказа $orderName")
    }
    
    /**
     * Добавляет услугу в локальное состояние заказа для немедленного отображения
     */
    private fun addServiceToLocalState(
        orderName: String,
        serviceName: String,
        floors: Int,
        quantity: Int,
        comment: String,
        performers: String
    ) {
        val currentState = _uiState.value
        
        // Создаем новую услугу с локальным ID (timestamp)
        val newService = com.example.oknavdom.domain.model.ServiceOther(
            servicename = serviceName,
            floors = floors,
            quantity = quantity,
            comment = comment,
            performers = performers,
            localId = System.currentTimeMillis().toString()
        )
        
        // Обновляем остановки
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                if (orderWithInfo.order.id == orderName) {
                    val currentServiceOther = orderWithInfo.order.serviceother ?: emptyList()
                    val updatedServiceOther = currentServiceOther + newService
                    val updatedOrder = orderWithInfo.order.copy(serviceother = updatedServiceOther)
                    orderWithInfo.copy(order = updatedOrder)
                } else {
                    orderWithInfo
                }
            }
            stopWithInfo.copy(orders = updatedOrders)
        }
        
        // Обновляем sortedOrders для обратной совместимости
        val updatedSortedOrders = updatedStops.flatMap { it.orders }
        
        // Обновляем состояние
        _uiState.value = currentState.copy(
            sortedStops = updatedStops,
            sortedOrders = updatedSortedOrders
        )
        
        android.util.Log.d("RoutesViewModel", "Услуга добавлена в локальное состояние заказа $orderName")
    }
    
    /**
     * Конвертирует статус заказа из 1С в внутренний OrderStatus
     */
    private fun convert1CStatusToOrderStatus(status1C: String, deliveryend: Boolean): OrderStatus {
        return when {
            deliveryend -> OrderStatus.DELIVERED // Если заказ помечен как завершенный
            status1C.equals("Новый", ignoreCase = true) -> OrderStatus.PENDING
            status1C.equals("В работе", ignoreCase = true) -> OrderStatus.IN_PROGRESS
            status1C.equals("Доставлен", ignoreCase = true) -> OrderStatus.DELIVERED
            status1C.equals("Отменен", ignoreCase = true) -> OrderStatus.CANCELLED
            status1C.equals("Перенос", ignoreCase = true) -> OrderStatus.POSTPONED
            status1C.equals("Клиент отсутствовал", ignoreCase = true) -> OrderStatus.CUSTOMER_ABSENT
            status1C.equals("Неверный адрес", ignoreCase = true) -> OrderStatus.WRONG_ADDRESS
            else -> OrderStatus.PENDING // По умолчанию
        }
    }
    
    /**
     * Конвертирует внутренний OrderStatus в статус 1С
     */
    private fun convertOrderStatusTo1C(orderStatus: OrderStatus): String {
        return when (orderStatus) {
            OrderStatus.PENDING -> "Новый"
            OrderStatus.IN_PROGRESS -> "В работе"
            OrderStatus.DELIVERED -> "Доставлен"
            OrderStatus.CANCELLED -> "Отменен"
            OrderStatus.POSTPONED -> "Перенос"
            OrderStatus.CUSTOMER_ABSENT -> "Клиент отсутствовал"
            OrderStatus.WRONG_ADDRESS -> "Неверный адрес"
        }
    }
}

data class RoutesUiState(
    val routes: List<Route> = emptyList(),
    val sortedStops: List<StopWithInfo> = emptyList(),
    val sortedOrders: List<OrderWithInfo> = emptyList(), // Оставляем для обратной совместимости
    val isLoading: Boolean = false,
    val error: String? = null,
    val showOrderDetailsDialog: Boolean = false,
    val selectedOrderId: String? = null,
    val selectedStatus: OrderStatus? = null,
    val animatingOrderId: String? = null, // Оставляем для обратной совместимости
    val animatingStopId: String? = null, // Анимация для остановок
    val preventScroll: Boolean = false,
    val showOrderItemsDialog: Boolean = false,
    val orderStatistics: OrderStatistics = OrderStatistics(),
    val selectedOrderForItems: Order? = null,
    val isOnline: Boolean = true, // Состояние интернета
    val pendingSyncCount: Int = 0 // Количество отложенных запросов
)

data class OrderStatistics(
    val totalOrders: Int = 0,
    val deliveredOrders: Int = 0,
    val pendingOrders: Int = 0,
    val otherStatusOrders: Int = 0
)

data class StopWithInfo(
    val stop: Stop,
    val orders: List<OrderWithInfo>,
    val stopPosition: Int = 0, // Позиция остановки в маршруте
    val status: OrderStatus = OrderStatus.PENDING // Статус остановки (на основе заказов)
)

data class OrderWithInfo(
    val order: Order,
    val address: String,
    val deliveryTime: String,
    val status: OrderStatus = OrderStatus.PENDING, // Локальный статус заказа
    val routePosition: Int = 0 // Позиция в маршруте для восстановления порядка
)
