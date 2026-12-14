package com.example.ciudadanoapp.repository

import com.example.ciudadanoapp.BuildConfig
import com.example.ciudadanoapp.model.Quadrant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class LocationRepository {

    /**
     * Envío original de solo ubicación.
     * Se deja intacto por si se usa en otro flujo.
     */
    suspend fun sendLocation(lat: Double, lng: Double): Result<Unit> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null

        try {
            val url = URL("${BuildConfig.API_BASE_URL}/api/location")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                doOutput = true
                doInput = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            val jsonBody = JSONObject().apply {
                put("lat", lat)
                put("lng", lng)
            }.toString()

            connection.outputStream.use { output ->
                output.write(jsonBody.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val responseCode = connection.responseCode
            val responseBody = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            if (responseCode in 200..299) {
                Result.success(Unit)
            } else {
                Result.failure(Exception("HTTP $responseCode: $responseBody"))
            }

        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Crea la alerta: POST /api/alerts (requiere JWT).
     * Es el envío INMEDIATO de tipo de emergencia + ubicación real, disparado
     * al pulsar "Enviar Alerta" en EmergencySelectionScreen.
     *
     * Devuelve el id de la alerta creada por el backend (alert.id), que el
     * ViewModel debe conservar para el segundo envío (sendAdditionalDetails).
     *
     * @param authorizationHeader valor completo del encabezado, es decir,
     *        "Bearer <token>" (SessionManager.getAuthorizationHeader()).
     */
    suspend fun sendAlert(
        emergencyTypeId: Int,
        emergencyType: String,
        latitude: Double,
        longitude: Double,
        authorizationHeader: String?
    ): Result<Int> = withContext(Dispatchers.IO) {
        if (authorizationHeader.isNullOrBlank()) {
            return@withContext Result.failure(
                Exception("No hay una sesión activa. Inicia sesión para enviar la alerta.")
            )
        }

        var connection: HttpURLConnection? = null

        try {
            val url = URL("${BuildConfig.API_BASE_URL}/api/alerts")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", authorizationHeader)
                doOutput = true
                doInput = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            val jsonBody = JSONObject().apply {
                put("emergencyTypeId", emergencyTypeId)
                put("emergencyType", emergencyType)
                put("latitude", latitude)
                put("longitude", longitude)
            }.toString()

            connection.outputStream.use { output ->
                output.write(jsonBody.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val responseCode = connection.responseCode
            val responseBody = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            if (responseCode in 200..299) {
                val alertId = parseAlertId(responseBody)
                if (alertId != null) {
                    Result.success(alertId)
                } else {
                    Result.failure(
                        Exception("La alerta fue creada pero la respuesta no incluye el id: $responseBody")
                    )
                }
            } else if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                Result.failure(SessionExpiredException())
            } else {
                Result.failure(Exception("HTTP $responseCode: $responseBody"))
            }

        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Actualiza los detalles de una alerta ya creada:
     * PUT /api/alerts/{alertId}/details (requiere JWT).
     *
     * El cuerpo contiene ÚNICAMENTE los 5 campos adicionales. NUNCA se
     * reenvían emergencyTypeId, emergencyType, latitude ni longitude.
     *
     * @param alertId id devuelto por sendAlert().
     * @param authorizationHeader valor completo del encabezado, es decir,
     *        "Bearer <token>" (SessionManager.getAuthorizationHeader()).
     */
    suspend fun sendAdditionalDetails(
        alertId: Int,
        address: String,
        injured: Boolean?,
        happeningNow: Boolean?,
        affectedPerson: Boolean?,
        additionalInformation: String,
        authorizationHeader: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (authorizationHeader.isNullOrBlank()) {
            return@withContext Result.failure(
                Exception("No hay una sesión activa. Inicia sesión para enviar los datos adicionales.")
            )
        }

        var connection: HttpURLConnection? = null

        try {
            val url = URL("${BuildConfig.API_BASE_URL}/api/alerts/$alertId/details")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", authorizationHeader)
                doOutput = true
                doInput = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            // Solo los campos nuevos. Las preguntas sin responder (null) se omiten.
            val jsonBody = JSONObject().apply {
                put("address", address)
                injured?.let { put("injured", it) }
                happeningNow?.let { put("happeningNow", it) }
                affectedPerson?.let { put("affectedPerson", it) }
                put("additionalInformation", additionalInformation)
            }.toString()

            connection.outputStream.use { output ->
                output.write(jsonBody.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val responseCode = connection.responseCode
            val responseBody = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            if (responseCode in 200..299) {
                Result.success(Unit)
            } else if (responseCode == HttpURLConnection.HTTP_UNAUTHORIZED) {
                Result.failure(SessionExpiredException())
            } else {
                Result.failure(Exception("HTTP $responseCode: $responseBody"))
            }

        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Obtiene la lista de cuadrantes desde el backend de Somee.
     * No ordena la lista; el orden alfabético se resuelve en el ViewModel.
     */
    suspend fun getQuadrants(): Result<List<Quadrant>> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null

        try {
            val url = URL("${BuildConfig.API_BASE_URL}/api/quadrants")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                doInput = true
                connectTimeout = 15000
                readTimeout = 15000
            }

            val responseCode = connection.responseCode
            val responseBody = (if (responseCode in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()

            if (responseCode in 200..299) {
                val jsonArray = JSONArray(responseBody)
                val quadrants = mutableListOf<Quadrant>()

                for (i in 0 until jsonArray.length()) {
                    val item = jsonArray.getJSONObject(i)
                    quadrants.add(
                        Quadrant(
                            id = item.getInt("id"),
                            name = item.getString("name"),
                            phone = item.getString("phone")
                        )
                    )
                }

                Result.success(quadrants)
            } else {
                Result.failure(Exception("HTTP $responseCode: $responseBody"))
            }

        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Extrae el id de la alerta de la respuesta de POST /api/alerts.
     * Acepta {"id": 12} o {"alert": {"id": 12}}. Devuelve null si no lo encuentra.
     */
    private fun parseAlertId(responseBody: String): Int? {
        return try {
            val json = JSONObject(responseBody)
            when {
                json.has("id") -> json.getInt("id")
                json.optJSONObject("alert")?.has("id") == true ->
                    json.getJSONObject("alert").getInt("id")
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}