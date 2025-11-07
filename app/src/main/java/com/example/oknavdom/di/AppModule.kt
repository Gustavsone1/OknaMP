package com.example.oknavdom.di

import android.content.Context
import com.example.oknavdom.data.local.AppDatabase
import com.example.oknavdom.data.network.NetworkUtils
import com.example.oknavdom.data.remote.ApiConfig
import com.example.oknavdom.data.remote.AuthApiService
import com.example.oknavdom.data.remote.ContactPersonTypeAdapter
import com.example.oknavdom.data.repository.AuthRepositoryImpl
import com.example.oknavdom.data.repository.PendingRequestRepositoryImpl
import com.example.oknavdom.data.repository.RouteRepositoryImpl
import com.example.oknavdom.data.sync.SyncManager
import com.example.oknavdom.data.sync.PendingRequestSyncService
import com.example.oknavdom.domain.model.ContactPerson
import com.example.oknavdom.domain.repository.AuthRepository
import com.example.oknavdom.domain.repository.PendingRequestRepository
import com.example.oknavdom.domain.repository.RouteRepository
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class AppModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        authRepositoryImpl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindRouteRepository(
        routeRepositoryImpl: RouteRepositoryImpl
    ): RouteRepository

    @Binds
    @Singleton
    abstract fun bindPendingRequestRepository(
        pendingRequestRepositoryImpl: PendingRequestRepositoryImpl
    ): PendingRequestRepository

    companion object {
        
        @Provides
        @Singleton
        fun provideGson(): Gson {
            return GsonBuilder()
                .registerTypeAdapter(ContactPerson::class.java, ContactPersonTypeAdapter())
                .create()
        }
        
        @Provides
        @Singleton
        fun provideOkHttpClient(): OkHttpClient {
            val loggingInterceptor = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            }
            
            return OkHttpClient.Builder()
                .addInterceptor(loggingInterceptor)
                .connectTimeout(ApiConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(ApiConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(ApiConfig.WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .build()
        }

        @Provides
        @Singleton
        fun provideRetrofit(okHttpClient: OkHttpClient, gson: Gson): Retrofit {
            return Retrofit.Builder()
                .baseUrl(ApiConfig.BASE_URL)
                .client(okHttpClient)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
        }

        @Provides
        @Singleton
        fun provideAuthApiService(retrofit: Retrofit): AuthApiService {
            return retrofit.create(AuthApiService::class.java)
        }

        @Provides
        @Singleton
        fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
            return AppDatabase.getDatabase(context)
        }

        @Provides
        @Singleton
        fun provideNetworkUtils(@ApplicationContext context: Context): NetworkUtils {
            return NetworkUtils(context)
        }

        @Provides
        @Singleton
        fun providePendingRequestSyncService(
            pendingRequestRepository: PendingRequestRepository,
            authApiService: AuthApiService,
            networkUtils: NetworkUtils,
            authRepository: AuthRepository
        ): PendingRequestSyncService {
            return PendingRequestSyncService(pendingRequestRepository, authApiService, networkUtils, authRepository)
        }

        @Provides
        @Singleton
        fun provideSyncManager(
            @ApplicationContext context: Context,
            networkUtils: NetworkUtils,
            pendingRequestRepository: PendingRequestRepository,
            pendingRequestSyncService: PendingRequestSyncService
        ): SyncManager {
            return SyncManager(context, networkUtils, pendingRequestRepository, pendingRequestSyncService)
        }
    }
}
