package com.example.map.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.map.repository.AuthRepository
import com.example.map.repository.SessionManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface AuthUiState {
    data object Idle : AuthUiState
    data object Loading : AuthUiState
    data object Success : AuthUiState
    data class Error(val message: String) : AuthUiState
}

class AuthViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _loginState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val loginState: StateFlow<AuthUiState> = _loginState.asStateFlow()

    fun hasStoredSession(): Boolean = authRepository.hasSession()

    fun login(email: String, password: String) {
        if (_loginState.value is AuthUiState.Loading) return

        val trimmedEmail = email.trim()
        if (trimmedEmail.isEmpty() || password.isEmpty()) {
            _loginState.value = AuthUiState.Error("Ingresa tu correo y contraseña")
            return
        }

        viewModelScope.launch {
            _loginState.value = AuthUiState.Loading

            val result = authRepository.login(trimmedEmail, password)
            _loginState.value = result.fold(
                onSuccess = { AuthUiState.Success },
                onFailure = { error ->
                    AuthUiState.Error(error.message ?: "No se pudo iniciar sesión")
                }
            )
        }
    }

    fun logout() {
        authRepository.logout()
        _loginState.value = AuthUiState.Idle
    }

    fun resetLoginState() {
        _loginState.value = AuthUiState.Idle
    }

    class Factory(private val appContext: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val sessionManager = SessionManager(appContext.applicationContext)
            return AuthViewModel(
                authRepository = AuthRepository(sessionManager)
            ) as T
        }
    }
}
