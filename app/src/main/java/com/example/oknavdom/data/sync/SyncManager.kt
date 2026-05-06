package com.example.oknavdom.data.sync

import android.content.Context
import com.example.oknavdom.data.network.NetworkUtils
import com.example.oknavdom.domain.repository.PendingRequestRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncManager @Inject constructor(
    private val context: Context,
    private val networkUtils: NetworkUtils,
    private val pendingRequestRepository: PendingRequestRepository,
    private val pendingRequestSyncService: PendingRequestSyncService
) {
    
    private val scope = CoroutineScope(Dispatchers.IO)
    
    fun initialize() {
        android.util.Log.d("SyncManager", "Инициализация менеджера синхронизации")
        
        // Следим за изменениями состояния сети
        networkUtils.getNetworkStateFlow()
            .onEach { isConnected ->
                android.util.Log.d("SyncManager", "Состояние сети изменилось: $isConnected")
                if (isConnected) {
                    // При появлении интернета запускаем немедленную синхронизацию
                    android.util.Log.d("SyncManager", "Интернет появился, запускаем синхронизацию")
                    triggerImmediateSync()
                }
            }
            .launchIn(scope)
            
        // Запускаем периодическую синхронизацию
        startPeriodicSync()
    }
    
    fun triggerImmediateSync() {
        scope.launch {
            try {
                pendingRequestSyncService.syncPendingRequests()
            } catch (e: Exception) {
                android.util.Log.e("SyncManager", "Ошибка при немедленной синхронизации", e)
            }
        }
    }

    suspend fun syncAndAwait(): Boolean {
        return try {
            pendingRequestSyncService.syncPendingRequests()
            android.util.Log.d("SyncManager", "syncAndAwait: завершена успешно")
            true
        } catch (e: Exception) {
            android.util.Log.e("SyncManager", "syncAndAwait: ошибка", e)
            false
        }
    }
    
    private fun startPeriodicSync() {
        scope.launch {
            while (true) {
                try {
                    kotlinx.coroutines.delay(15 * 60 * 1000) // 15 минут
                    if (networkUtils.isNetworkAvailable()) {
                        android.util.Log.d("SyncManager", "Запуск периодической синхронизации")
                        pendingRequestSyncService.syncPendingRequests()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("SyncManager", "Ошибка при периодической синхронизации", e)
                }
            }
        }
    }
    
    suspend fun getPendingRequestsCount(): Int {
        return pendingRequestRepository.getPendingRequestsCount()
    }
}
