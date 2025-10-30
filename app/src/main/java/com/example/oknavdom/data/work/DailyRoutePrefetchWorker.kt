package com.example.oknavdom.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.oknavdom.data.local.CredentialsManager
import com.example.oknavdom.domain.repository.AuthRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@HiltWorker
class DailyRoutePrefetchWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val credentialsManager: CredentialsManager,
    private val authRepository: AuthRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val login = credentialsManager.getSavedLogin()
            val password = credentialsManager.getSavedPassword()

            if (login.isNullOrBlank() || password.isNullOrBlank()) {
                // Нет сохраненных учетных данных — ничего не делаем
                return Result.success()
            }

            val today = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())

            // Используем существующий путь загрузки маршрутов по дате
            val loadResult = authRepository.loadRoutesForDate(today)
            loadResult.fold(
                onSuccess = {
                    // Успех: данные уже сохраняются внутри репозитория в SharedPreferences
                    Result.success()
                },
                onFailure = {
                    // Ошибка сети/сервера — повтор через завтра в 6:00 по расписанию
                    Result.retry()
                }
            )
            
            // Загружаем список грузчиков
            val crewResult = authRepository.getUserList()
            crewResult.fold(
                onSuccess = {
                    // Успех: список грузчиков уже сохранен локально внутри репозитория
                    android.util.Log.d("DailyRoutePrefetchWorker", "Crew members loaded successfully")
                },
                onFailure = {
                    // Ошибка загрузки грузчиков не критична, продолжаем работу
                    android.util.Log.e("DailyRoutePrefetchWorker", "Failed to load crew members", it)
                }
            )
            
            // Возвращаем результат загрузки маршрутов (основная операция)
            loadResult.fold(
                onSuccess = {
                    Result.success()
                },
                onFailure = {
                    Result.retry()
                }
            )
        } catch (e: Exception) {
            Result.retry()
        }
    }
}


