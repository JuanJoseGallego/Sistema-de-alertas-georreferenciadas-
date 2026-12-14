package com.example.map.map.repository

import com.example.map.BuildConfig
import com.example.map.map.model.Alert
import com.example.map.map.model.Citizen
import com.example.map.repository.SessionManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Error HTTP de una operación sobre alertas. [message] ya es apto para
 * mostrarse al usuario.
 */
class AlertApiException(
    val statusCode: Int,
    message: String
) : Exception(message)

class MapRepository(
    private val sessionManager: SessionManager
) {

    /**
     * GET /api/alerts/pending (requiere JWT con rol Policia).
     * La API responde con un ARRAY JSON; si no hay alertas pendientes
     * devuelve una lista vacía.
     */
    suspend fun getPendingAlerts(): List<Alert> = withContext(Dispatchers.IO) {
        val authorization = sessionManager.getAuthorizationHeader()
            ?: throw IllegalStateException("No hay sesión activa")

        val jsonString = executeAuthorizedGet(
            urlString = "$BASE_URL/api/alerts/pending",
            authorization = authorization
        )

        val array = JSONArray(jsonString)
        val alerts = ArrayList<Alert>(array.length())

        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            alerts.add(parseAlert(item))
        }

        alerts
    }

    /**
     * PUT /api/alerts/{id}/attend (JWT + rol Policia).
     * Pendiente → EnAtencion. Lanza [AlertApiException] si falla.
     */
    suspend fun attendAlert(alertId: Int) {
        withContext(Dispatchers.IO) {
            executeAlertPut(
                urlString = "$ALERTS_URL/$alertId/attend",
                conflictMessage = "La alerta ya fue tomada por otro policía o ya no está pendiente."
            )
        }
    }

    /**
     * PUT /api/alerts/{id}/complete (JWT + rol Policia, solo el policía asignado).
     * EnAtencion → Atendida. Lanza [AlertApiException] si falla.
     */
    suspend fun completeAlert(alertId: Int) {
        withContext(Dispatchers.IO) {
            executeAlertPut(
                urlString = "$ALERTS_URL/$alertId/complete",
                conflictMessage = "La alerta no está asignada a ti o ya fue atendida."
            )
        }
    }

    private fun parseAlert(root: JSONObject): Alert {
        val id = root.optInt("id", 0)
        val lat = root.optDouble("latitude", 0.0)
        val lng = root.optDouble("longitude", 0.0)
        val emergencyTypeId = root.optInt("emergencyTypeId", 0)
        val emergencyType = root.optStringOrEmpty("emergencyType")
        val address = root.optStringOrEmpty("address")

        val citizen = root.optJSONObject("citizen")?.let { c ->
            Citizen(
                id = c.optInt("id", 0),
                name = c.optStringOrEmpty("name"),
                lastName = c.optStringOrEmpty("lastName"),
                phone = c.optStringOrEmpty("phone")
            )
        }

        return Alert(
            id = id,
            signature = Alert.buildSignature(lat, lng, emergencyTypeId, emergencyType, address),
            lat = lat,
            lng = lng,
            emergencyTypeId = emergencyTypeId,
            emergencyType = emergencyType,
            address = address,
            injured = root.optBooleanOrNull("injured"),
            happeningNow = root.optBooleanOrNull("happeningNow"),
            affectedPerson = root.optBooleanOrNull("affectedPerson"),
            additionalInformation = root.optStringOrEmpty("additionalInformation"),
            status = root.optStringOrEmpty("status"),
            createdAt = root.optStringOrEmpty("createdAt"),
            citizen = citizen
        )
    }

    // org.json devuelve el texto "null" con optString cuando el valor es null,
    // y la API deja varios campos opcionales en NULL.
    private fun JSONObject.optStringOrEmpty(key: String): String =
        if (isNull(key)) "" else optString(key, "")

    /**
     * Conserva la ausencia de un booleano opcional.
     * null o clave ausente → null (el ciudadano no respondió).
     * true/false → ese valor. No convertir null en false.
     */
    private fun JSONObject.optBooleanOrNull(key: String): Boolean? {
        if (!has(key) || isNull(key)) return null
        return optBoolean(key)
    }

    private fun executeAuthorizedGet(urlString: String, authorization: String): String {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        connection.setRequestProperty("Accept", "application/json")
        connection.setRequestProperty("Authorization", authorization)
        try {
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException(
                    "Error HTTP al obtener alertas pendientes: $statusCode"
                )
            }
            BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                return reader.readText()
            }
        } finally {
            connection.disconnect()
        }
    }

    /**
     * PUT autenticado, sin cuerpo JSON. 2xx = éxito; cualquier otro código
     * lanza [AlertApiException] con un mensaje apto para el usuario.
     */
    private fun executeAlertPut(urlString: String, conflictMessage: String) {
        val authorization = sessionManager.getAuthorizationHeader()
            ?: throw AlertApiException(401, "No hay sesión activa. Inicia sesión de nuevo.")

        val connection = URL(urlString).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "PUT"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("Authorization", authorization)

            // Cuerpo vacío con Content-Length: 0 (algunos servidores IIS exigen
            // longitud en un PUT).
            connection.doOutput = true
            connection.setFixedLengthStreamingMode(0)
            connection.outputStream.use { it.write(ByteArray(0)) }

            val statusCode = connection.responseCode
            if (statusCode in 200..299) {
                runCatching { connection.inputStream.close() }
                return
            }

            val serverMessage = readErrorMessage(connection)
            val message = when (statusCode) {
                401 -> "Tu sesión no es válida o expiró. Inicia sesión de nuevo."
                403 -> "Tu usuario no tiene permisos de policía para esta acción."
                404 -> "La alerta no existe."
                409 -> serverMessage ?: conflictMessage
                else -> serverMessage ?: "Error del servidor ($statusCode)."
            }
            throw AlertApiException(statusCode, message)
        } finally {
            connection.disconnect()
        }
    }

    /** Lee el campo "message" del cuerpo de error JSON, si existe. */
    private fun readErrorMessage(connection: HttpURLConnection): String? {
        return try {
            val stream = connection.errorStream ?: return null
            val body = BufferedReader(InputStreamReader(stream)).use { it.readText() }
            JSONObject(body).optString("message", "").takeIf { it.isNotBlank() }
        } catch (ignored: Exception) {
            null
        }
    }

    // ------------------------------------------------------------
    // Flujo antiguo (sin cambios). Ya no se usa en el nuevo flujo;
    // se eliminará en un paso posterior.
    // ------------------------------------------------------------

    fun getActiveAlert(): Alert? {
        val url = URL("$BASE_URL/api/location")
        val jsonString = executeGet(url.toString())
        val root = JSONObject(jsonString)

        val lat = root.optDouble("lat", 0.0)
        val lng = root.optDouble("lng", 0.0)

        val hasActiveAlert = if (root.has("hasActiveAlert")) {
            root.optBoolean("hasActiveAlert", false)
        } else {
            !(lat == 0.0 && lng == 0.0)
        }

        if (!hasActiveAlert) {
            return null
        }

        val emergencyTypeId = root.optInt("emergencyTypeId", 0)
        val emergencyType = root.optString("emergencyType", "")
        val address = root.optString("address", "")
        val injured = root.optBoolean("injured", false)
        val happeningNow = root.optBoolean("happeningNow", false)
        val affectedPerson = root.optBoolean("affectedPerson", false)
        val additionalInformation = root.optString("additionalInformation", "")
        val alertId = root.optInt("alertId", 0)

        return Alert(
            id = alertId,
            signature = Alert.buildSignature(lat, lng, emergencyTypeId, emergencyType, address),
            lat = lat,
            lng = lng,
            emergencyTypeId = emergencyTypeId,
            emergencyType = emergencyType,
            address = address,
            injured = injured,
            happeningNow = happeningNow,
            affectedPerson = affectedPerson,
            additionalInformation = additionalInformation
        )
    }

    fun markAlertAsAttended() {
        executePost(URL("$BASE_URL/api/location/atendida").toString())
    }

    private fun executeGet(urlString: String): String {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        try {
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException("Error HTTP al obtener ubicación: $statusCode")
            }
            BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                return reader.readText()
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun executePost(urlString: String) {
        val connection = URL(urlString).openConnection() as HttpURLConnection
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        connection.connectTimeout = 15000
        connection.readTimeout = 15000
        try {
            connection.outputStream.use { it.write(ByteArray(0)) }
            val statusCode = connection.responseCode
            if (statusCode !in 200..299) {
                throw IllegalStateException("Error HTTP al marcar como atendida: $statusCode")
            }
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        const val BASE_URL = BuildConfig.API_BASE_URL
        const val ALERTS_URL = "$BASE_URL/api/alerts"
    }
}