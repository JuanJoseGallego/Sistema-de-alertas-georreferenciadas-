package com.example.ciudadanoapp.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ciudadanoapp.repository.AuthRepository
import com.example.ciudadanoapp.repository.SessionManager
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

    private val _registerState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val registerState: StateFlow<AuthUiState> = _registerState.asStateFlow()

    fun hasStoredSession(): Boolean {
        val hadToken = authRepository.hasSession()
        val usable = authRepository.hasUsableSession()
        if (hadToken && !usable) {
            _loginState.value = AuthUiState.Error(
                "Tu sesión ha expirado. Inicia sesión nuevamente"
            )
        }
        return usable
    }

    fun notifySessionExpired() {
        authRepository.logout()
        _registerState.value = AuthUiState.Idle
        _loginState.value = AuthUiState.Error(
            "Tu sesión ha expirado. Inicia sesión nuevamente"
        )
    }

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

    fun register(
        name: String,
        lastName: String,
        cedula: String,
        email: String,
        phone: String,
        password: String,
        confirmPassword: String
    ) {
        if (_registerState.value is AuthUiState.Loading) return

        val trimmedName = name.trim()
        val trimmedLastName = lastName.trim()
        val trimmedCedula = cedula.trim()
        val trimmedEmail = email.trim()
        val trimmedPhone = phone.trim()

        if (
            trimmedName.isEmpty() ||
            trimmedLastName.isEmpty() ||
            trimmedCedula.isEmpty() ||
            trimmedEmail.isEmpty() ||
            trimmedPhone.isEmpty() ||
            password.isEmpty() ||
            confirmPassword.isEmpty()
        ) {
            _registerState.value = AuthUiState.Error("Completa todos los campos para crear tu cuenta")
            return
        }

        if (password != confirmPassword) {
            _registerState.value = AuthUiState.Error("Las contraseñas no coinciden")
            return
        }

        viewModelScope.launch {
            _registerState.value = AuthUiState.Loading

            val result = authRepository.register(
                name = trimmedName,
                lastName = trimmedLastName,
                cedula = trimmedCedula,
                email = trimmedEmail,
                phone = trimmedPhone,
                password = password
            )
            _registerState.value = result.fold(
                onSuccess = { AuthUiState.Success },
                onFailure = { error ->
                    AuthUiState.Error(error.message ?: "No se pudo crear la cuenta")
                }
            )
        }
    }

    fun logout() {
        authRepository.logout()
        _loginState.value = AuthUiState.Idle
        _registerState.value = AuthUiState.Idle
    }

    fun resetLoginState() {
        _loginState.value = AuthUiState.Idle
    }

    fun resetRegisterState() {
        _registerState.value = AuthUiState.Idle
    }

    class Factory(private val appContext: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            @Suppress("UNCHECKED_CAST")
            val sessionManager = SessionManager(appContext.applicationContext)
            return AuthViewModel(
                authRepository = AuthRepository(sessionManager)
            ) as T
        }
    }
}
