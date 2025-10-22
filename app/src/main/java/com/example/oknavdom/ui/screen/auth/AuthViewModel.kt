package com.example.oknavdom.ui.screen.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.oknavdom.domain.repository.AuthRepository
import com.example.oknavdom.domain.usecase.LoginUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        // Загружаем сохраненные учетные данные при инициализации
        loadSavedCredentials()
    }

    private fun loadSavedCredentials() {
        val savedLogin = authRepository.getSavedLogin()
        val savedPassword = authRepository.getSavedPassword()
        
        if (!savedLogin.isNullOrBlank() && !savedPassword.isNullOrBlank()) {
            android.util.Log.d("AuthViewModel", "Найдены сохраненные учетные данные, автозаполнение полей")
            _uiState.value = _uiState.value.copy(
                phoneOrEmail = savedLogin,
                password = savedPassword
            )
        }
    }

    fun onPhoneEmailChange(value: String) {
        _uiState.value = _uiState.value.copy(phoneOrEmail = value)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(password = value)
    }

    fun onLoginClick() {
        val currentState = _uiState.value
        if (currentState.phoneOrEmail.isBlank() || currentState.password.isBlank()) {
            android.util.Log.w("AuthViewModel", "Login attempt with empty credentials")
            return
        }

        android.util.Log.d("AuthViewModel", "=== LOGIN ATTEMPT START ===")
        android.util.Log.d("AuthViewModel", "Phone/Email: ${currentState.phoneOrEmail}")
        android.util.Log.d("AuthViewModel", "Password length: ${currentState.password.length}")

        viewModelScope.launch {
            try {
                _uiState.value = currentState.copy(isLoading = true, error = null)
                android.util.Log.d("AuthViewModel", "Starting login process...")
                
                loginUseCase(currentState.phoneOrEmail, currentState.password)
                    .onSuccess { result ->
                        android.util.Log.d("AuthViewModel", "Login successful: $result")
                        _uiState.value = currentState.copy(
                            isLoading = false,
                            isLoggedIn = true
                        )
                    }
                    .onFailure { exception ->
                        android.util.Log.e("AuthViewModel", "Login failed: ${exception.message}", exception)
                        _uiState.value = currentState.copy(
                            isLoading = false,
                            error = exception.message ?: "Неизвестная ошибка"
                        )
                    }
            } catch (e: Exception) {
                android.util.Log.e("AuthViewModel", "Login exception: ${e.message}", e)
                _uiState.value = currentState.copy(
                    isLoading = false,
                    error = "Ошибка: ${e.message ?: "Неизвестная ошибка"}"
                )
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}

data class AuthUiState(
    val phoneOrEmail: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val isLoggedIn: Boolean = false,
    val error: String? = null
)
