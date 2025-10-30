package com.example.oknavdom.data.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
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

    override suspend fun doWork(): ListenableWorker.Result {
        return try {
            val login = credentialsManager.getSavedLogin()
            val password = credentialsManager.getSavedPassword()

            if (login.isNullOrBlank() || password.isNullOrBlank()) {
                // Нет сохраненных учетных данных — ничего не делаем
                return ListenableWorker.Result.success()
            }

            val today = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())

            // Используем существующий путь загрузки маршрутов по дате
            val loadResult = authRepository.loadRoutesForDate(today)
            
            // Загружаем список грузчиков (не критично, если не удастся)
            authRepository.getUserList().fold(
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
            return loadResult.fold(
                onSuccess = {
                    ListenableWorker.Result.success()
                },
                onFailure = {
                    // Ошибка сети/сервера — повтор через завтра в 6:00 по расписанию
                    ListenableWorker.Result.retry()
                }
            )
        } catch (e: Exception) {
            ListenableWorker.Result.retry()
        }
    }
}


