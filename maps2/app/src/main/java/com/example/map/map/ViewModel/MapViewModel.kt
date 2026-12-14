package com.example.map.map.viewmodel

import android.app.Application
import android.location.Location
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.example.map.map.model.Alert
import com.example.map.map.model.AlertStatus
import com.example.map.map.model.AlertZone
import com.example.map.map.repository.AlertApiException
import com.example.map.map.repository.MapRepository
import com.example.map.map.repository.RouteRepository
import com.example.map.repository.SessionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MapViewModel(application: Application) : AndroidViewModel(application) {

    private val mapRepository = MapRepository(SessionManager(application))
    private val routeRepository = RouteRepository()

    // Todas las alertas pendientes dentro de la zona (más la que está EN_ATENCION).
    private val alerts = MutableLiveData<List<Alert>>(emptyList())

    // Alerta sobre la que trabaja el policía. Independiente de la lista.
    private val selectedAlert = MutableLiveData<Alert?>(null)

    // Estado de la alerta seleccionada / de la colección (ver refreshStatus()).
    private val alertStatus = MutableLiveData(AlertStatus.SIN_ALERTA)

    private val routePoints = MutableLiveData<List<List<Double>>>(emptyList())
    private val routeError = MutableLiveData<String?>()
    private val locationServiceEnabled = MutableLiveData<Boolean>(false)

    // Error de las operaciones atender / finalizar (null = sin error).
    private val alertActionError = MutableLiveData<String?>()

    // true mientras hay una petición attend/complete en vuelo.
    private val actionInProgress = MutableLiveData(false)

    // Zona de emergencias configurada localmente (Android). Si es null, no hay filtro.
    private var currentZone: AlertZone? = null

    // ------------------------------------------------------------------
    // Estado del cálculo de rutas (solo accedido desde el hilo principal)
    // ------------------------------------------------------------------

    // Última ubicación conocida del policía.
    private var policeLat: Double? = null
    private var policeLng: Double? = null

    // Origen y destino usados en la ÚLTIMA solicitud de ruta vigente.
    private var routeOriginLat: Double? = null
    private var routeOriginLng: Double? = null
    private var routeDestId: Int? = null
    private var routeDestLat: Double? = null
    private var routeDestLng: Double? = null

    // Reloj monotónico (SystemClock.elapsedRealtime) de la última solicitud.
    private var routeRequestedAt = 0L

    // Si la última solicitud vigente terminó bien (para reintentar si falló).
    private var routeSucceeded = false

    // Solicitud en vuelo y su identificador. Solo la solicitud cuyo id coincide
    // con routeRequestId puede publicar su resultado.
    private var routeJob: Job? = null
    private var routeRequestId = 0L

    /**
     * Fija (o elimina) la zona de emergencias activa.
     *
     * - Zona nueva (no nula): se consulta /api/alerts/pending de inmediato.
     * - Zona eliminada (null): se limpia todo el estado de alertas.
     */
    fun setAlertZone(zone: AlertZone?) {
        val previousZone = currentZone
        currentZone = zone

        if (zone != null) {
            loadPoints()
        } else if (previousZone != null) {
            clearAlertState()
        }
    }

    /**
     * alerts = [], selectedAlert = null, status = SIN_ALERTA, ruta limpia.
     */
    private fun clearAlertState() {
        alerts.value = emptyList()
        selectedAlert.value = null
        alertStatus.value = AlertStatus.SIN_ALERTA
        clearRouteState()
    }

    /**
     * Consulta GET /api/alerts/pending (vía MapRepository) y procesa TODAS las
     * alertas recibidas. No se detiene por tener una alerta seleccionada.
     */
    fun loadPoints() {
        // Precondición obligatoria: sin zona delimitada no se consulta la API.
        if (currentZone == null) {
            return
        }

        // Corre en el hilo principal; getPendingAlerts() cambia a IO por dentro.
        viewModelScope.launch {
            val incoming = try {
                mapRepository.getPendingAlerts()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (ignored: Exception) {
                // Un fallo de red no debe alterar el estado actual (ni una alerta EN_ATENCION).
                return@launch
            }
            handleIncomingAlerts(incoming)
        }
    }

    private fun handleIncomingAlerts(incoming: List<Alert>) {
        // La zona pudo eliminarse mientras la petición estaba en vuelo.
        val zone = currentZone ?: return

        val current = selectedAlert.value

        // Se protege la alerta seleccionada mientras está EN_ATENCION o mientras
        // hay una acción (attend/complete) en vuelo: el servidor ya no la lista
        // en /pending, pero el policía sigue trabajando con ella.
        val protectedAlert =
            if (alertStatus.value == AlertStatus.EN_ATENCION || actionInProgress.value == true) {
                current
            } else {
                null
            }

        // Filtro local por zona; las de fuera se ignoran por completo.
        val visible = incoming
            .filter { zone.contains(it.lat, it.lng) }
            .distinctBy { it.dedupeKey }

        val merged =
            if (protectedAlert != null && visible.none { it.id == protectedAlert.id }) {
                visible + protectedAlert
            } else {
                visible
            }

        if (alerts.value != merged) {
            alerts.value = merged
        }

        // Conservar la selección por id.
        if (current != null) {
            val refreshed = merged.firstOrNull { it.id == current.id }
            if (refreshed == null) {
                // Estaba solo seleccionada (pendiente) y ya no está disponible.
                selectedAlert.value = null
                clearRouteState()
            } else if (protectedAlert != null && refreshed.id == protectedAlert.id &&
                alertStatus.value == AlertStatus.EN_ATENCION
            ) {
                // En atención se conserva la versión local (status "EnAtencion").
                if (refreshed != current) {
                    selectedAlert.value = current
                }
            } else if (refreshed != current) {
                // Mismos datos refrescados por el polling: NO se recalcula la
                // ruta (el cálculo depende del destino, no del objeto Alert).
                selectedAlert.value = refreshed
            }
        }

        refreshStatus()
    }

    /**
     * Calcula el estado a partir de alerts y selectedAlert:
     * - seleccionada y EN_ATENCION            → EN_ATENCION
     * - hay alertas (con o sin selección)     → ALERTA_DETECTADA
     * - ninguna alerta                        → SIN_ALERTA
     */
    private fun refreshStatus() {
        val attending =
            alertStatus.value == AlertStatus.EN_ATENCION && selectedAlert.value != null

        val newStatus = when {
            attending -> AlertStatus.EN_ATENCION
            alerts.value.orEmpty().isNotEmpty() -> AlertStatus.ALERTA_DETECTADA
            else -> AlertStatus.SIN_ALERTA
        }

        if (alertStatus.value != newStatus) {
            alertStatus.value = newStatus
        }
    }

    /**
     * Selecciona una alerta de la lista actual. No elimina las demás.
     * No se permite cambiar de selección con una alerta EN_ATENCION ni
     * mientras hay una acción attend/complete en curso.
     *
     * Una selección nueva descarta la ruta anterior y solicita de inmediato
     * la ruta hacia el nuevo destino (si ya se conoce la ubicación del policía).
     */
    fun selectAlert(alertId: Int) {
        if (alertStatus.value == AlertStatus.EN_ATENCION || actionInProgress.value == true) {
            return
        }

        val alert = alerts.value.orEmpty().firstOrNull { it.id == alertId } ?: return
        if (selectedAlert.value?.id == alert.id) {
            return
        }

        clearRouteState()
        selectedAlert.value = alert
        refreshStatus()
        evaluateRoute()
    }

    /**
     * Quita la selección (sin tocar la lista). Ignorado con una alerta
     * EN_ATENCION o con una acción attend/complete en curso.
     */
    fun clearSelectedAlert() {
        if (alertStatus.value == AlertStatus.EN_ATENCION || actionInProgress.value == true) {
            return
        }

        selectedAlert.value = null
        clearRouteState()
        refreshStatus()
    }

    /**
     * Botón "Atender": PUT /api/alerts/{id}/attend con la alerta seleccionada.
     * Pasa a EN_ATENCION solo si el servidor responde 2xx.
     */
    fun onAtenderClicked() {
        val alert = selectedAlert.value
        if (alertStatus.value != AlertStatus.ALERTA_DETECTADA || alert == null) {
            return
        }
        if (actionInProgress.value == true) {
            return
        }

        actionInProgress.value = true

        viewModelScope.launch {
            var resync = false
            try {
                mapRepository.attendAlert(alert.id)
                applyAttendSuccess(alert)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo atender la alerta ${alert.id}", error)
                alertActionError.value = actionErrorMessage(
                    error,
                    "No se pudo atender la alerta. Verifica tu conexión e inténtalo de nuevo."
                )
                // 409 (la tomó otro) o 404 (ya no existe): resincronizar la lista.
                resync = error is AlertApiException &&
                        (error.statusCode == 409 || error.statusCode == 404)
            } finally {
                actionInProgress.value = false
            }

            if (resync) {
                loadPoints()
            }
        }
    }

    /**
     * El servidor confirmó EnAtencion: la alerta queda en la lista y como
     * seleccionada (aunque ya no aparezca en /pending) y el estado pasa a
     * EN_ATENCION. El destino no cambia, por lo que NO se recalcula la ruta.
     */
    private fun applyAttendSuccess(alert: Alert) {
        val updated = alert.copy(status = ATTENDING_STATUS)

        val currentList = alerts.value.orEmpty()
        alerts.value =
            if (currentList.any { it.id == updated.id }) {
                currentList.map { if (it.id == updated.id) updated else it }
            } else {
                currentList + updated
            }

        selectedAlert.value = updated
        alertStatus.value = AlertStatus.EN_ATENCION
    }

    /**
     * Botón "Atendida": PUT /api/alerts/{id}/complete con la alerta seleccionada.
     * Solo si el servidor responde 2xx se elimina la alerta y se limpia el estado.
     * Si falla, se conserva todo para poder reintentar.
     */
    fun onAtendidaClicked() {
        val attended = selectedAlert.value
        if (alertStatus.value != AlertStatus.EN_ATENCION || attended == null) {
            return
        }
        if (actionInProgress.value == true) {
            return
        }

        actionInProgress.value = true

        viewModelScope.launch {
            try {
                mapRepository.completeAlert(attended.id)

                alerts.value = alerts.value.orEmpty().filter { it.id != attended.id }
                selectedAlert.value = null
                clearRouteState()
                refreshStatus()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "No se pudo finalizar la alerta ${attended.id}", error)
                alertActionError.value = actionErrorMessage(
                    error,
                    "No se pudo finalizar la alerta. Verifica tu conexión e inténtalo de nuevo."
                )
            } finally {
                actionInProgress.value = false
            }
        }
    }

    private fun actionErrorMessage(error: Exception, fallback: String): String {
        return (error as? AlertApiException)?.message ?: fallback
    }

    /** Llamar tras mostrar el error para que no se vuelva a mostrar. */
    fun clearAlertActionError() {
        alertActionError.value = null
    }

    fun getAlerts(): LiveData<List<Alert>> = alerts
    fun getSelectedAlert(): LiveData<Alert?> = selectedAlert

    @Deprecated(
        message = "Usar getSelectedAlert() o getAlerts(). Alias temporal para que MapScreen compile hasta el Prompt 3.",
        replaceWith = ReplaceWith("getSelectedAlert()")
    )
    fun getActiveAlert(): LiveData<Alert?> = selectedAlert

    fun getAlertStatus(): LiveData<AlertStatus> = alertStatus
    fun getRoutePoints(): LiveData<List<List<Double>>> = routePoints
    fun getRouteError(): LiveData<String?> = routeError
    fun getAlertActionError(): LiveData<String?> = alertActionError
    fun getActionInProgress(): LiveData<Boolean> = actionInProgress
    fun getLocationServiceEnabled(): LiveData<Boolean> = locationServiceEnabled

    fun setLocationServiceEnabled(enabled: Boolean) {
        locationServiceEnabled.value = enabled
    }

    // ------------------------------------------------------------------
    // Ruta hacia la alerta seleccionada
    // ------------------------------------------------------------------

    /**
     * La vista informa cada nueva ubicación válida del policía (hilo principal).
     * Se guarda y se evalúa si corresponde recalcular la ruta.
     */
    fun updatePoliceLocation(latitude: Double, longitude: Double) {
        policeLat = latitude
        policeLng = longitude
        evaluateRoute()
    }

    /**
     * Decide si hay que solicitar una ruta:
     *
     * - Sin alerta seleccionada o sin ubicación del policía → nada.
     * - Destino nuevo (otra alerta, primera ubicación, primera ruta) →
     *   solicitud INMEDIATA, sin umbrales.
     * - Mismo destino → solo si pasaron al menos ROUTE_MIN_INTERVAL_MS desde la
     *   última solicitud Y (el policía se movió al menos ROUTE_MIN_DISTANCE_METERS
     *   desde el origen de la última solicitud O la última solicitud falló).
     */
    private fun evaluateRoute() {
        val lat = policeLat ?: return
        val lng = policeLng ?: return
        val destination = selectedAlert.value ?: return

        val originLat = routeOriginLat
        val originLng = routeOriginLng

        val isNewDestination =
            originLat == null || originLng == null ||
                    routeDestId != destination.id ||
                    routeDestLat != destination.lat ||
                    routeDestLng != destination.lng

        if (isNewDestination) {
            requestRoute(lat, lng, destination)
            return
        }

        val elapsed = SystemClock.elapsedRealtime() - routeRequestedAt
        if (elapsed < ROUTE_MIN_INTERVAL_MS) {
            return
        }

        val movedEnough =
            distanceMeters(originLat!!, originLng!!, lat, lng) >= ROUTE_MIN_DISTANCE_METERS

        if (movedEnough || !routeSucceeded) {
            requestRoute(lat, lng, destination)
        }
    }

    private fun distanceMeters(
        fromLat: Double,
        fromLng: Double,
        toLat: Double,
        toLng: Double
    ): Float {
        val result = FloatArray(1)
        Location.distanceBetween(fromLat, fromLng, toLat, toLng, result)
        return result[0]
    }

    /**
     * Lanza una solicitud de ruta cancelando la anterior. Aunque la red no se
     * interrumpa al instante, el id de solicitud impide que una respuesta
     * antigua publique su resultado.
     */
    private fun requestRoute(startLat: Double, startLon: Double, destination: Alert) {
        routeJob?.cancel()

        val requestId = ++routeRequestId
        val destinationId = destination.id
        val endLat = destination.lat
        val endLon = destination.lng

        routeOriginLat = startLat
        routeOriginLng = startLon
        routeDestId = destinationId
        routeDestLat = endLat
        routeDestLng = endLon
        routeRequestedAt = SystemClock.elapsedRealtime()
        routeSucceeded = false

        routeJob = viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    routeRepository.getRoute(startLat, startLon, endLat, endLon)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onRouteFailure(requestId, destinationId, error)
                return@launch
            }

            // Solo la solicitud vigente, y solo para la alerta aún seleccionada.
            if (!isCurrentRequest(requestId, destinationId)) {
                return@launch
            }
            routeSucceeded = true
            routePoints.value = result
            routeError.value = null
        }
    }

    private fun isCurrentRequest(requestId: Long, destinationId: Int): Boolean {
        return requestId == routeRequestId && selectedAlert.value?.id == destinationId
    }

    private fun onRouteFailure(requestId: Long, destinationId: Int, error: Exception) {
        if (!isCurrentRequest(requestId, destinationId)) {
            return
        }
        routeSucceeded = false
        Log.w(TAG, "No se pudo calcular la ruta", error)

        // Si ya había una ruta dibujada para este destino, se conserva y no se
        // molesta con un aviso en cada refresco fallido.
        if (routePoints.value.orEmpty().isEmpty()) {
            routeError.value = error.message ?: "No se pudo calcular la ruta."
        }
    }

    /**
     * Invalida cualquier solicitud en curso y limpia la ruta mostrada.
     * Debe llamarse desde el hilo principal.
     */
    private fun clearRouteState() {
        routeJob?.cancel()
        routeJob = null
        routeRequestId++

        routeOriginLat = null
        routeOriginLng = null
        routeDestId = null
        routeDestLat = null
        routeDestLng = null
        routeSucceeded = false

        routePoints.value = emptyList()
        routeError.value = null
    }

    private companion object {
        const val TAG = "MapViewModel"
        const val ATTENDING_STATUS = "EnAtencion"

        // Recalcular la ruta (mismo destino) solo si el policía se movió al
        // menos esta distancia desde el origen de la última solicitud...
        const val ROUTE_MIN_DISTANCE_METERS = 20f

        // ...y han pasado al menos estos milisegundos desde esa solicitud.
        const val ROUTE_MIN_INTERVAL_MS = 15_000L
    }
}