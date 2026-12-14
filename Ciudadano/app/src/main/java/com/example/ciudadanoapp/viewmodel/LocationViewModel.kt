package com.example.ciudadanoapp.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ciudadanoapp.repository.LocationRepository
import kotlinx.coroutines.launch

class LocationViewModel : ViewModel() {
    private val repository: LocationRepository = LocationRepository()

    private val _loading = MutableLiveData(false)
    val loading: LiveData<Boolean> = _loading

    private val _success = MutableLiveData<Boolean?>()
    val success: LiveData<Boolean?> = _success
    private val _errorMessage = MutableLiveData<String?>()
    val errorMessage: LiveData<String?> = _errorMessage

    fun sendLocation(lat: Double, lng: Double) {
        viewModelScope.launch {
            _loading.value = true
            _errorMessage.value = null
            try {
                val result = repository.sendLocation(lat, lng)
                _success.value = result.isSuccess
                if (result.isFailure) {
                    _errorMessage.value = result.exceptionOrNull()?.message
                }
            } catch (_: Exception) {
                _success.value = false
                _errorMessage.value = "Error inesperado al enviar la ubicación"
            } finally {
                _loading.value = false
            }
        }
    }
}
