package com.example.oknavdom.data.remote

object ApiConfig {
    // Базовый URL для 1С API
    const val BASE_URL = "https://vdomokna.com/logistic/"
    
    // Таймауты для HTTP запросов
    const val CONNECT_TIMEOUT_SECONDS = 30L
    const val READ_TIMEOUT_SECONDS = 30L
    const val WRITE_TIMEOUT_SECONDS = 30L
    
    // Заголовки для запросов
    const val CONTENT_TYPE_JSON = "application/json"
    const val ACCEPT_JSON = "application/json"
    
    // Коды ответов
    const val HTTP_SUCCESS = 200
    const val HTTP_UNAUTHORIZED = 401
    const val HTTP_FORBIDDEN = 403
    const val HTTP_NOT_FOUND = 404
    const val HTTP_SERVER_ERROR = 500
}
