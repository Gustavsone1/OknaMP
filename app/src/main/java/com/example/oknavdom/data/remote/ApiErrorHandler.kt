package com.example.oknavdom.data.remote

import com.example.oknavdom.domain.model.AuthError
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

object ApiErrorHandler {
    
    fun handleAuthError(exception: Throwable): AuthError {
        return when (exception) {
            is HttpException -> {
                when (exception.code()) {
                    ApiConfig.HTTP_UNAUTHORIZED -> {
                        AuthError(
                            code = "UNAUTHORIZED",
                            message = "Неверный логин или пароль",
                            details = "Проверьте правильность введенных данных"
                        )
                    }
                    ApiConfig.HTTP_FORBIDDEN -> {
                        AuthError(
                            code = "FORBIDDEN",
                            message = "Доступ запрещен",
                            details = "У вас нет прав для входа в систему"
                        )
                    }
                    ApiConfig.HTTP_NOT_FOUND -> {
                        AuthError(
                            code = "NOT_FOUND",
                            message = "Сервер не найден",
                            details = "Проверьте настройки подключения"
                        )
                    }
                    ApiConfig.HTTP_SERVER_ERROR -> {
                        AuthError(
                            code = "SERVER_ERROR",
                            message = "Ошибка сервера 1С",
                            details = "Попробуйте позже или обратитесь к администратору"
                        )
                    }
                    else -> {
                        AuthError(
                            code = "HTTP_ERROR_${exception.code()}",
                            message = "Ошибка HTTP: ${exception.code()}",
                            details = exception.message()
                        )
                    }
                }
            }
            is SocketTimeoutException -> {
                AuthError(
                    code = "TIMEOUT",
                    message = "Превышено время ожидания",
                    details = "Сервер 1С не отвечает. Проверьте подключение к интернету"
                )
            }
            is UnknownHostException -> {
                AuthError(
                    code = "NO_INTERNET",
                    message = "Нет подключения к интернету",
                    details = "Проверьте подключение к интернету и настройки сервера"
                )
            }
            is IOException -> {
                AuthError(
                    code = "IO_ERROR",
                    message = "Ошибка сети",
                    details = "Проблема с сетевым подключением: ${exception.message}"
                )
            }
            else -> {
                AuthError(
                    code = "UNKNOWN_ERROR",
                    message = "Неизвестная ошибка",
                    details = exception.message ?: "Произошла непредвиденная ошибка"
                )
            }
        }
    }
    
    fun getErrorMessage(authError: AuthError): String {
        return "${authError.message}${authError.details?.let { "\n$it" } ?: ""}"
    }
}
