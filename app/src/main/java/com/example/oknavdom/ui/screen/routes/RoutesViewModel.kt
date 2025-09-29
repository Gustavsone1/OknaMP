package com.example.oknavdom.ui.screen.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.model.Stop
import com.example.oknavdom.domain.model.Order
import com.example.oknavdom.domain.model.OrderStatus
import com.example.oknavdom.domain.model.ContactPerson
import com.example.oknavdom.domain.usecase.GetRoutesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class RoutesViewModel @Inject constructor(
    private val getRoutesUseCase: GetRoutesUseCase
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(RoutesUiState())
    val uiState: StateFlow<RoutesUiState> = _uiState.asStateFlow()
    
    fun loadRoutesForDate(date: String) {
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
        
        // Обновляем статус заказа в структуре остановок
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                if (orderWithInfo.order.id == orderId) {
                    orderWithInfo.copy(status = OrderStatus.DELIVERED)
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
            orderStatistics = updatedStatistics,
            animatingOrderId = orderId,
            preventScroll = true
        )
        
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
        
        // Находим остановку и сбрасываем статус всех заказов на PENDING
        val updatedStops = currentState.sortedStops.map { stopWithInfo ->
            if (stopWithInfo.stop.id == stopId) {
                val updatedOrders = stopWithInfo.orders.map { orderWithInfo ->
                    // Сбрасываем все заказы на PENDING, независимо от текущего статуса
                    orderWithInfo.copy(status = OrderStatus.PENDING)
                }
                
                // Статус остановки становится PENDING после отмены
                stopWithInfo.copy(orders = updatedOrders, status = OrderStatus.PENDING)
            } else {
                stopWithInfo
            }
        }
        
        val allOrders = updatedStops.flatMap { it.orders }
        val updatedStatistics = calculateOrderStatistics(allOrders)
        
        // Сортируем: сначала активные остановки (не доставленные), потом доставленные
        val sortedStops = updatedStops.sortedWith(
            compareBy<StopWithInfo> { stopWithInfo ->
                when (stopWithInfo.status) {
                    OrderStatus.DELIVERED -> 1  // Доставленные в конец
                    else -> 0                   // Активные в начало
                }
            }.thenBy { it.stopPosition } // Сортируем по позиции в маршруте
        )
        
        val sortedAllOrders = sortedStops.flatMap { it.orders }
        
        _uiState.value = currentState.copy(
            sortedStops = sortedStops,
            sortedOrders = sortedAllOrders,
            orderStatistics = updatedStatistics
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
                    OrderWithInfo(
                        order = order,
                        address = stop.address,
                        deliveryTime = stop.deliveryTime,
                        status = OrderStatus.PENDING, // Все заказы начинают с "ожидает"
                        routePosition = stopPosition * 1000 + orderIndex // Присваиваем позицию в маршруте
                    )
                }
                
                // Вычисляем статус остановки на основе заказов
                val stopStatus = when {
                    ordersWithInfo.all { it.status == OrderStatus.DELIVERED } -> OrderStatus.DELIVERED
                    ordersWithInfo.any { it.status in listOf(OrderStatus.CANCELLED, OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, OrderStatus.WRONG_ADDRESS) } -> OrderStatus.CANCELLED
                    ordersWithInfo.any { it.status == OrderStatus.IN_PROGRESS } -> OrderStatus.IN_PROGRESS
                    else -> OrderStatus.PENDING
                }
                
                // Создаем остановку с информацией о заказчике и контакте из первого заказа
                val stopWithCustomerInfo = if (stop.orders.isNotEmpty()) {
                    stop.copy(
                        customerName = stop.orders.first().customerName,
                        contactPerson = stop.orders.first().contactPerson
                    )
                } else {
                    stop.copy(
                        customerName = "Не указано",
                        contactPerson = ContactPerson("Не указано", "Не указано")
                    )
                }
                
                allStopsWithInfo.add(
                    StopWithInfo(
                        stop = stopWithCustomerInfo,
                        orders = ordersWithInfo,
                        stopPosition = stopPosition++,
                        status = stopStatus
                    )
                )
            }
        }
        
        return allStopsWithInfo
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
    val selectedOrderForItems: Order? = null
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
