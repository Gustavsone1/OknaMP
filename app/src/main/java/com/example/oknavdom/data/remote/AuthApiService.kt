package com.example.oknavdom.data.remote

import com.example.oknavdom.domain.model.LoginRequest
import com.example.oknavdom.domain.model.LoginResponse
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface AuthApiService {
    
    @POST("c0d021dc-977e-11f0-bc07-00155d163503.php?component=K72f4ac67-d1cb-413b-8e0f-7827e3211877")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>
    
    @POST("auth/logout")
    suspend fun logout(): Response<Unit>
}
