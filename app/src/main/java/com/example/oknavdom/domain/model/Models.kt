package com.example.oknavdom.domain.model

data class Driver(
    val id: String,
    val name: String,
    val phone: String,
    val vehiclePlate: String
)

data class CrewMember(
    val id: String,
    val name: String,
    val phone: String
)

data class Route(
    val id: String,
    val date: String,
    val driverId: String,
    val vehiclePlate: String,
    val stops: List<Stop>,
    val totalOrders: Int
)

data class Stop(
    val id: String,
    val address: String,
    val deliveryTime: String, // Временной интервал доставки
    val customerName: String, // Имя заказчика (берется из первого заказа)
    val contactPerson: ContactPerson, // Контакты принимающего лица (берется из первого заказа)
    val orders: List<Order>
)

data class Order(
    val id: String,
    val customerName: String,
    val items: List<OrderItem>,
    val deliveryTime: String, // Временной интервал доставки
    val contactPerson: ContactPerson, // Контакты принимающего лица
    val specificationHtml: String? = null // HTML акт приёмки
)

data class ContactPerson(
    val name: String,
    val phone: String
)

data class OrderItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val barcode: String? = null // Штрих-код товара
)

data class ScanItem(
    val id: String,
    val name: String,
    val quantity: Int,
    val barcode: String,
    val isScanned: Boolean = false
)

enum class OrderStatus {
    PENDING,    // Ожидает
    IN_PROGRESS, // В работе
    DELIVERED,   // Доставлен
    CANCELLED,   // Отменен
    POSTPONED,   // Перенос доставки
    CUSTOMER_ABSENT, // Заказчик отсутствовал
    WRONG_ADDRESS    // Неверный адрес
}

// Модели для авторизации в 1С
data class LoginRequest(
    val name: String = "Authorization", // Вид операции
    val login: String, // Логин водителя
    val password: String, // Пароль
    val dt: String // Дата на которую подтягивается маршрут (формат: dd.MM.yyyy)
)

data class LoginResponse(
    val success: Boolean,
    val driver: DriverInfo? = null,
    val todayRoutes: List<Route>? = null, // Маршруты водителя на сегодня
    val availableCrewMembers: List<CrewMember>? = null, // Доступные грузчики для выбора
    val error: String? = null
)

data class DriverInfo(
    val id: String,
    val name: String,
    val phone: String,
    val vehiclePlate: String
)

data class AuthError(
    val code: String,
    val message: String,
    val details: String? = null
)

// Временная модель для отладки API 1С
data class ApiDebugResponse(
    val rawResponse: String,
    val isJson: Boolean = false
)