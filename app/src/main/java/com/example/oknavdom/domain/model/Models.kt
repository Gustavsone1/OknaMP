package com.example.oknavdom.domain.model
import com.google.gson.annotations.SerializedName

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
    val customerName: String? = null, // Имя заказчика (берется из первого заказа)
    val contactPerson: ContactPerson? = null, // Контакты принимающего лица (берется из первого заказа)
    val orders: List<Order>,
    val countorders: Int = 0, // Количество заказов на остановке
    val enddelivery: Boolean = false // Статус завершения доставки остановки
)

data class Order(
    val id: String,
    val customerName: String,
    val items: List<OrderItem>,
    val deliveryTime: String? = null, // Временной интервал доставки (может быть null)
    val contactPerson: ContactPerson, // Контакты принимающего лица
    val specificationHtml: String? = null, // HTML акт приёмки
    val status: String = "Новый", // Статус заказа из 1С
    val deliveryend: Boolean = false, // Статус завершения доставки заказа
    val comment: String = "", // Комментарий к заказу
    val commenvozvrat: String = "", // Комментарий о возврате
    var photoSent: Boolean = false, // Флаг отправки фото акта (локальный)
    val service: List<ServiceInfo>? = null, // Оплаченные услуги
    val serviceother: List<ServiceOther>? = null // Услуги, добавленные водителем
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

// Модель для информации об оплаченной услуге
data class ServiceInfo(
    val name: String,
    val qu: Int, // Количество (за сколько оплатили)
    val ed: String? = null, // Единица измерения
    val price: Double? = null, // Цена за единицу
    val sum: Double? = null // Общая сумма
)

// Модель для услуги, добавленной водителем
data class ServiceOther(
    val servicename: String, // Наименование услуги
    val floors: Int, // На какой этаж (или метров разноса)
    val quantity: Int, // Количество изделий
    val comment: String, // Комментарий
    val performers: String, // "Общими силами", "Силами водителя" или "Силами грузчиков"
    val localId: String? = null // Локальный ID для избежания дубликатов (timestamp создания)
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

// Модели для запроса спецификации
data class SpecificationRequest(
    val name: String = "getspec", // Вид операции
    val ordername: String // Номер заказа
)

// Модели для завершения доставки
data class EndDeliveryRequest(
    val name: String = "enddelivery", // Вид операции
    val ordername: String // Номера заказов через запятую
)

// Модели для отмены статуса доставки
data class EndDeliveryBackRequest(
    val name: String = "enddeliveryback", // Вид операции
    val ordername: String // Номер заказа для отмены статуса
)

// Модели для отправки файла в 1С
data class SetFileRequest(
    val name: String = "setfile", // Вид операции
    val ordername: String, // Номер заказа
    val file: String // Файл в формате base64
)

// Модели для обновления статуса заказа
data class UpdateOrderStatusRequest(
    val name: String = "updatestatus", // Вид операции
    val ordername: String, // Номер заказа
    val status: String // Новый статус заказа
)

// Временная модель для отладки API 1С
data class ApiDebugResponse(
    val rawResponse: String,
    val isJson: Boolean = false
)

// Модели для офлайн функциональности
data class PendingRequest(
    val id: String,
    val type: PendingRequestType,
    val orderNames: String,
    val timestamp: Long,
    val retryCount: Int = 0
)

enum class PendingRequestType {
    END_DELIVERY,
    UPDATE_ORDER_STATUS,
    END_DELIVERY_BACK,
    SET_FILE,
    ADD_SERVICE,
    DELETE_SERVICE,
    SAVE_CREW
}

// Модели для работы с услугами
data class GetServiceListRequest(
    val name: String = "getservicelist"
)

// Модель для добавления услуги к заказу
data class AddServiceRequest(
    val name: String = "addservice",
    val ordername: String, // Номер заказа
    val servicename: String, // Наименование услуги
    val floors: Int, // На какой этаж поднимали (или метров разноса)
    val quantity: Int, // Количество изделий из заказа, которые подняли/разнесли
    val comment: String, // Комментарий
    val performers: String, // "Общими силами", "Силами водителя" или "Силами грузчиков"
    val createdby: String, // Логин водителя, который добавил услугу (например: "ЗамятинСА")
    val dt: String // Дата отправки данных (формат: dd.MM.yyyy)
)

// Модель ответа при добавлении услуги
data class AddServiceResponse(
    val result: Boolean, // Успешность операции
    val message: String // Сообщение от сервера
)

// Модель для удаления услуги водителя
data class DeleteServiceRequest(
    val name: String = "servicedelete",
    val ordername: String, // Номер заказа
    val servicename: String, // Наименование услуги
    val dt: String // Дата удаления (формат: dd.MM.yyyy)
)

// Модель ответа при удалении услуги
data class DeleteServiceResponse(
    val result: Boolean, // Успешность операции
    val message: String // Сообщение от сервера
)

// Модели для работы с грузчиками
data class GetUserListRequest(
    val name: String = "getuserlist"
)

// Модель ответа при получении списка грузчиков (массив грузчиков)

data class CrewMemberResponse(
    val id: String? = null, // Может отсутствовать в ответе 1С
    @SerializedName("guid") val guid: String? = null, // GUID грузчика из 1С
    val name: String, // ФИО грузчика
    val phone: String? = null // Телефон грузчика (опционально)
)

// Модель запроса для сохранения выбранных грузчиков
data class SaveUsersRequest(
    val name: String = "saveusers",
    val username: String, // Логин водителя
    val dt: String, // Текущая дата в формате dd.MM.yyyy
    val item: List<String> // Список GUID выбранных грузчиков
)

// Модель ответа при сохранении выбранных грузчиков
data class SaveUsersResponse(
    val result: Boolean, // Успешность операции
    val message: String? = null // Сообщение от сервера (опционально)
)

// Модели для работы с временем начала/конца маршрута
data class SetTimeOutRequest(
    val name: String = "settimeout", // Вид операции - начало маршрута
    val username: String, // Логин водителя
    val time: String, // Время выезда (формат: HH:mm)
    val dt: String // Дата маршрута (формат: dd.MM.yyyy)
)

data class SetTimeInRequest(
    val name: String = "settimein", // Вид операции - конец маршрута
    val username: String, // Логин водителя
    val time: String, // Время окончания (формат: HH:mm)
    val dt: String // Дата маршрута (формат: dd.MM.yyyy)
)

data class SetTimeResponse(
    val result: Any? = null, // Успешность операции (может быть Boolean или String)
    val message: String? = null // Сообщение от сервера (опционально)
) {
    // Функция для получения result как Boolean
    fun isSuccess(): Boolean {
        return when (result) {
            is Boolean -> result
            is String -> result.equals("true", ignoreCase = true)
            is Number -> result.toInt() == 1
            else -> false
        }
    }
}