package com.example.oknavdom.ui.screen.routes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.oknavdom.domain.model.Route
import com.example.oknavdom.domain.model.Order
import com.example.oknavdom.domain.model.OrderStatus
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
                val sortedOrders = getSortedOrders(routes)
                val statistics = calculateOrderStatistics(sortedOrders)
                _uiState.value = _uiState.value.copy(
                    routes = routes,
                    sortedOrders = sortedOrders,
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
        
        // Обновляем статус заказа, сохраняя позицию в маршруте
        val updatedOrders = currentState.sortedOrders.map { orderWithInfo ->
            if (orderWithInfo.order.id == orderId) {
                orderWithInfo.copy(status = OrderStatus.DELIVERED)
            } else {
                orderWithInfo
            }
        }
        val updatedStatistics = calculateOrderStatistics(updatedOrders)
        
        _uiState.value = currentState.copy(
            sortedOrders = updatedOrders,
            orderStatistics = updatedStatistics,
            animatingOrderId = orderId,
            preventScroll = true
        )
        
        // Через 500ms (после завершения анимации) перемещаем заказ вниз
        viewModelScope.launch {
            kotlinx.coroutines.delay(500)
            
            val finalSortedOrders = updatedOrders.sortedWith(
                compareBy<OrderWithInfo> { orderWithInfo ->
                    when (orderWithInfo.status) {
                        OrderStatus.DELIVERED -> 1  // Доставленные в конец
                        else -> 0                   // Активные в начало
                    }
                }.thenBy { it.routePosition } // Сортируем по позиции в маршруте
            )
            
            _uiState.value = _uiState.value.copy(
                sortedOrders = finalSortedOrders,
                animatingOrderId = null,
                preventScroll = false
            )
        }
    }
    
    fun cancelOrderStatus(orderId: String) {
        val currentState = _uiState.value
        
        val updatedOrders = currentState.sortedOrders.map { orderWithInfo ->
            if (orderWithInfo.order.id == orderId) {
                orderWithInfo.copy(status = OrderStatus.PENDING)
            } else {
                orderWithInfo
            }
        }
        
        // Сортируем: сначала активные заказы (не доставленные), потом доставленные
        val sortedOrders = updatedOrders.sortedWith(
            compareBy<OrderWithInfo> { orderWithInfo ->
                when (orderWithInfo.status) {
                    OrderStatus.DELIVERED -> 1  // Доставленные в конец
                    else -> 0                   // Активные в начало
                }
            }.thenBy { it.routePosition } // Сортируем по позиции в маршруте
        )
        val updatedStatistics = calculateOrderStatistics(sortedOrders)
        
        _uiState.value = currentState.copy(
            sortedOrders = sortedOrders,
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
            
            // Обновляем статус заказа
            val updatedOrders = currentState.sortedOrders.map { orderWithInfo ->
                if (orderWithInfo.order.id == orderId) {
                    orderWithInfo.copy(status = status)
                } else {
                    orderWithInfo
                }
            }

            _uiState.value = currentState.copy(
                sortedOrders = updatedOrders,
                animatingOrderId = orderId,
                preventScroll = true,
                showOrderDetailsDialog = false,
                selectedOrderId = null,
                selectedStatus = null
            )
            
            // Через 500ms (после завершения анимации) перемещаем заказ вниз
            viewModelScope.launch {
                kotlinx.coroutines.delay(500)
                
                val finalSortedOrders = updatedOrders.sortedWith(
                    compareBy<OrderWithInfo> { orderWithInfo ->
                        when (orderWithInfo.status) {
                            OrderStatus.DELIVERED, OrderStatus.CANCELLED, 
                            OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, 
                            OrderStatus.WRONG_ADDRESS -> 1  // Отмененные/доставленные в конец
                            else -> 0                       // Активные в начало
                        }
                    }.thenBy { it.routePosition } // Сортируем по позиции в маршруте
                )

                _uiState.value = _uiState.value.copy(
                    sortedOrders = finalSortedOrders,
                    animatingOrderId = null,
                    preventScroll = false
                )
            }
        }
    }
    
    private fun getSortedOrders(routes: List<Route>): List<OrderWithInfo> {
        val allOrdersWithInfo = mutableListOf<OrderWithInfo>()
        var position = 0
        
        // Сохраняем порядок маршрута: сначала по маршрутам, потом по остановкам, потом по заказам
        routes.forEach { route ->
            route.stops.forEach { stop ->
                stop.orders.forEach { order ->
                    allOrdersWithInfo.add(
                        OrderWithInfo(
                            order = order,
                            address = stop.address,
                            deliveryTime = stop.deliveryTime,
                            status = OrderStatus.PENDING, // Все заказы начинают с "ожидает"
                            routePosition = position++ // Присваиваем позицию в маршруте
                        )
                    )
                }
            }
        }
        
        // Сортируем только по статусу, сохраняя порядок маршрута внутри каждой группы статусов
        return allOrdersWithInfo.sortedWith(
            compareBy<OrderWithInfo> { orderWithInfo ->
                when (orderWithInfo.status) {
                    OrderStatus.DELIVERED, OrderStatus.CANCELLED, 
                    OrderStatus.POSTPONED, OrderStatus.CUSTOMER_ABSENT, 
                    OrderStatus.WRONG_ADDRESS -> 1  // Отмененные/доставленные в конец
                    else -> 0                       // Активные в начало
                }
            }.thenBy { it.routePosition } // Внутри каждой группы сортируем по позиции в маршруте
        )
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
    val sortedOrders: List<OrderWithInfo> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val showOrderDetailsDialog: Boolean = false,
    val selectedOrderId: String? = null,
    val selectedStatus: OrderStatus? = null,
    val animatingOrderId: String? = null,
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

data class OrderWithInfo(
    val order: Order,
    val address: String,
    val deliveryTime: String,
    val status: OrderStatus = OrderStatus.PENDING, // Локальный статус заказа
    val routePosition: Int = 0 // Позиция в маршруте для восстановления порядка
)
