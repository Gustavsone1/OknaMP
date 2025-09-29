package com.example.oknavdom.domain.usecase

import com.example.oknavdom.domain.repository.AuthRepository
import javax.inject.Inject

class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(phoneOrEmail: String, password: String): Result<String> {
        android.util.Log.d("LoginUseCase", "=== USE CASE CALLED ===")
        android.util.Log.d("LoginUseCase", "Phone/Email: $phoneOrEmail")
        android.util.Log.d("LoginUseCase", "Password length: ${password.length}")
        
        val result = authRepository.login(phoneOrEmail, password)
        
        result.fold(
            onSuccess = { successResult ->
                android.util.Log.d("LoginUseCase", "Repository returned success: $successResult")
            },
            onFailure = { exception ->
                android.util.Log.e("LoginUseCase", "Repository returned failure: ${exception.message}", exception)
            }
        )
        
        return result
    }
}
