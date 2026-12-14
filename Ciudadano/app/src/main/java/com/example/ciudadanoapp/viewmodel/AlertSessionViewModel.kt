package com.example.ciudadanoapp.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ciudadanoapp.location.LocationProvider
import com.example.ciudadanoapp.model.AlertDetails
import com.example.ciudadanoapp.repository.LocationRepository
import com.example.ciudadanoapp.repository.SessionExpiredException
import com.example.ciudadanoapp.repository.SessionManager
import com.example.ciudadanoapp.view.alert.EmergencyType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Estado genérico de una operación de envío a Somee.
 * Se reutiliza para el envío inmediato (alertSendState) y para el
 * envío de datos adicionales (detailsSendState), cada uno con su
 * propia instancia independiente.
 */
sealed interface AlertUiState {
    data object Idle : AlertUiState
    data object Loading : AlertUiState
    data object Success : AlertUiState
    data class Error(val message: String) : AlertUiState
}

/**
 * ViewModel compartido entre EmergencySelectionScreen y AlertDetailsScreen.
 *
 * Maneja DOS flujos independientes:
 * 1. sendEmergencyAlert(): POST /api/alerts con tipo de emergencia +
 *    ubicación real. El backend devuelve el id de la alerta, que se
 *    conserva en [alertId] hasta el segundo envío.
 * 2. sendAdditionalDetails(): PUT /api/alerts/{alertId}/details con los
 *    5 campos adicionales, usando el alertId guardado. No reenvía tipo de
 *    emergencia ni ubicación.
 *
 * El JWT se obtiene de [SessionManager] y se pasa al Repository.
 */
class AlertSessionViewModel(
    private val locationProvider: LocationProvider,
    private val sessionManager: SessionManager,
    private val locationRepository: LocationRepository = LocationRepository()
) : ViewModel() {

    private val _selectedEmergency = MutableStateFlow<EmergencyType?>(null)
    val selectedEmergency: StateFlow<EmergencyType?> = _selectedEmergency.asStateFlow()

    private val _alertSendState = MutableStateFlow<AlertUiState>(AlertUiState.Idle)
    val alertSendState: StateFlow<AlertUiState> = _alertSendState.asStateFlow()

    private val _detailsSendState = MutableStateFlow<AlertUiState>(AlertUiState.Idle)
    val detailsSendState: StateFlow<AlertUiState> = _detailsSendState.asStateFlow()

    /**
     * Id de la alerta creada en el primer envío. Es null mientras no exista
     * una alerta válida para la alerta en curso.
     */
    private val _alertId = MutableStateFlow<Int?>(null)
    val alertId: StateFlow<Int?> = _alertId.asStateFlow()

    private val _sessionExpired = MutableStateFlow(false)
    val sessionExpired: StateFlow<Boolean> = _sessionExpired.asStateFlow()

    /**
     * Se llama desde EmergencySelectionScreen al pulsar "Enviar Alerta".
     * Obtiene la ubicación real, crea la alerta en POST /api/alerts y guarda
     * el alertId devuelto por el backend.
     */
    fun sendEmergencyAlert(emergencyType: EmergencyType) {
        if (_alertSendState.value is AlertUiState.Loading) return

        _selectedEmergency.value = emergencyType
        // Nueva alerta: se descarta el id anterior para no actualizar
        // accidentalmente una alerta previa.
        _alertId.value = null

        viewModelScope.launch {
            _alertSendState.value = AlertUiState.Loading

            val locationResult = locationProvider.getCurrentLocation()
            val location = locationResult.getOrElse { error ->
                _alertSendState.value = AlertUiState.Error(
                    error.message ?: "No se pudo obtener la ubicación"
                )
                return@launch
            }

            val sendResult = locationRepository.sendAlert(
                emergencyTypeId = emergencyType.id,
                emergencyType = emergencyType.name,
                latitude = location.latitude,
                longitude = location.longitude,
                authorizationHeader = sessionManager.getAuthorizationHeader()
            )

            _alertSendState.value = sendResult.fold(
                onSuccess = { createdAlertId ->
                    _alertId.value = createdAlertId
                    AlertUiState.Success
                },
                onFailure = { error -> mapSendError(error, "Error al enviar la alerta") }
            )
        }
    }

    /**
     * Se llama desde AlertDetailsScreen al pulsar "Enviar datos".
     * Envía SOLO los 5 campos adicionales a PUT /api/alerts/{alertId}/details,
     * usando el alertId guardado por sendEmergencyAlert().
     */
    fun sendAdditionalDetails(details: AlertDetails) {
        if (_detailsSendState.value is AlertUiState.Loading) return

        val currentAlertId = _alertId.value
        if (currentAlertId == null) {
            _detailsSendState.value = AlertUiState.Error(
                "No hay una alerta activa para actualizar. Envía primero la alerta de emergencia."
            )
            return
        }

        viewModelScope.launch {
            _detailsSendState.value = AlertUiState.Loading

            val result = locationRepository.sendAdditionalDetails(
                alertId = currentAlertId,
                address = details.address,
                injured = details.injured,
                happeningNow = details.happeningNow,
                affectedPerson = details.affectedPerson,
                additionalInformation = details.additionalInformation,
                authorizationHeader = sessionManager.getAuthorizationHeader()
            )

            _detailsSendState.value = result.fold(
                onSuccess = { AlertUiState.Success },
                onFailure = { error ->
                    mapSendError(error, "Error al enviar los datos adicionales")
                }
            )
        }
    }

    fun hasLocationPermission(): Boolean = locationProvider.hasLocationPermission()

    fun isDeviceLocationEnabled(): Boolean = locationProvider.isLocationEnabled()

    fun clearAlertSession() {
        _selectedEmergency.value = null
        _alertId.value = null
        _alertSendState.value = AlertUiState.Idle
        _detailsSendState.value = AlertUiState.Idle
        _sessionExpired.value = false
    }

    fun resetAlertSendState() {
        _alertSendState.value = AlertUiState.Idle
    }

    fun resetDetailsSendState() {
        _detailsSendState.value = AlertUiState.Idle
    }

    private fun mapSendError(error: Throwable, fallback: String): AlertUiState {
        if (error is SessionExpiredException) {
            if (!_sessionExpired.value) {
                sessionManager.clearSession()
                _sessionExpired.value = true
            }
            return AlertUiState.Error(
                error.message ?: "Tu sesión ha expirado. Inicia sesión nuevamente"
            )
        }
        return AlertUiState.Error(error.message ?: fallback)
    }

    class Factory(private val appContext: Context) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val applicationContext = appContext.applicationContext
            @Suppress("UNCHECKED_CAST")
            return AlertSessionViewModel(
                locationProvider = LocationProvider(applicationContext),
                sessionManager = SessionManager(applicationContext)
            ) as T
        }
    }
}