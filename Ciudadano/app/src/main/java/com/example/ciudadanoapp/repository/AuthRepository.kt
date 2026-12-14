package com.example.ciudadanoapp.repository

import com.example.ciudadanoapp.BuildConfig
import com.example.ciudadanoapp.model.AuthUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

class AuthRepository(
    private val sessionManager: SessionManager
) {

    suspend fun login(email: String, password: String): Result<AuthUser> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null

        try {
            val url = URL(LOGIN_URL)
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
                put("email", email)
                put("password", password)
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

            when {
                responseCode in 200..299 -> {
                    val parsed = parseLoginResponse(responseBody)
                    sessionManager.saveSession(parsed.first, parsed.second)
                    Result.success(parsed.second)
                }
                responseCode == HttpURLConnection.HTTP_UNAUTHORIZED ||
                    responseCode == HttpURLConnection.HTTP_FORBIDDEN -> {
                    Result.failure(Exception(MSG_INVALID_CREDENTIALS))
                }
                responseCode in 400..499 -> {
                    Result.failure(Exception(MSG_INVALID_CREDENTIALS))
                }
                else -> {
                    Result.failure(Exception(MSG_SERVER))
                }
            }
        } catch (_: SocketTimeoutException) {
            Result.failure(Exception(MSG_TIMEOUT))
        } catch (_: UnknownHostException) {
            Result.failure(Exception(MSG_CONNECTION))
        } catch (_: ConnectException) {
            Result.failure(Exception(MSG_CONNECTION))
        } catch (_: JSONException) {
            Result.failure(Exception(MSG_UNEXPECTED))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(Exception(MSG_CONNECTION))
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun register(
        name: String,
        lastName: String,
        cedula: String,
        email: String,
        phone: String,
        password: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null

        try {
            val url = URL(REGISTER_URL)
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
                put("name", name)
                put("lastName", lastName)
                put("cedula", cedula)
                put("email", email)
                put("phone", phone)
                put("password", password)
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

            when {
                responseCode in 200..299 -> Result.success(Unit)
                responseCode in 400..499 -> {
                    Result.failure(Exception(registerClientErrorMessage(responseBody)))
                }
                else -> Result.failure(Exception(MSG_SERVER))
            }
        } catch (_: SocketTimeoutException) {
            Result.failure(Exception(MSG_TIMEOUT))
        } catch (_: UnknownHostException) {
            Result.failure(Exception(MSG_CONNECTION))
        } catch (_: ConnectException) {
            Result.failure(Exception(MSG_CONNECTION))
        } catch (_: JSONException) {
            Result.failure(Exception(MSG_REGISTER_UNEXPECTED))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.failure(Exception(MSG_CONNECTION))
        } finally {
            connection?.disconnect()
        }
    }

    fun hasSession(): Boolean = sessionManager.hasSession()

    fun hasUsableSession(): Boolean {
        sessionManager.discardExpiredSession()
        return sessionManager.hasUsableSession()
    }

    fun getToken(): String? = sessionManager.getToken()

    fun getAuthorizationHeader(): String? = sessionManager.getAuthorizationHeader()

    fun getUser(): AuthUser? = sessionManager.getUser()

    fun logout() {
        sessionManager.clearSession()
    }

    private fun parseLoginResponse(body: String): Pair<String, AuthUser> {
        val json = JSONObject(body)
        val token = json.optString("token").trim()
        if (token.isBlank()) {
            throw JSONException("token ausente")
        }

        val userJson = json.optJSONObject("user") ?: throw JSONException("user ausente")
        val user = AuthUser(
            id = userJson.optInt("id"),
            name = userJson.optString("name"),
            lastName = userJson.optString("lastName"),
            cedula = userJson.optString("cedula"),
            email = userJson.optString("email"),
            phone = userJson.optString("phone"),
            role = userJson.optString("role"),
            active = userJson.optBoolean("active", true)
        )
        return token to user
    }

    private fun registerClientErrorMessage(body: String): String {
        val safeText = body.lowercase()
        if (
            safeText.contains("passwordhash") ||
            safeText.contains("jwt") ||
            safeText.contains("bearer") ||
            safeText.contains("token")
        ) {
            return MSG_REGISTER_GENERIC
        }

        val mentionsEmail = safeText.contains("email") || safeText.contains("correo")
        val mentionsCedula = safeText.contains("cedula") ||
            safeText.contains("cédula") ||
            safeText.contains("documento")

        return when {
            mentionsEmail && mentionsCedula -> MSG_REGISTER_DUPLICATE_BOTH
            mentionsEmail -> MSG_REGISTER_DUPLICATE_EMAIL
            mentionsCedula -> MSG_REGISTER_DUPLICATE_CEDULA
            else -> MSG_REGISTER_GENERIC
        }
    }

    companion object {
        private const val BASE_URL = BuildConfig.API_BASE_URL
        private const val LOGIN_URL = "$BASE_URL/api/auth/login"
        private const val REGISTER_URL = "$BASE_URL/api/auth/register"
        private const val MSG_INVALID_CREDENTIALS = "Correo o contraseña incorrectos"
        private const val MSG_CONNECTION = "No hay conexión. Revisa tu internet e inténtalo de nuevo"
        private const val MSG_TIMEOUT = "La conexión tardó demasiado. Inténtalo de nuevo"
        private const val MSG_SERVER = "El servidor no está disponible. Inténtalo más tarde"
        private const val MSG_UNEXPECTED = "No se pudo completar el inicio de sesión"
        private const val MSG_REGISTER_UNEXPECTED = "No se pudo completar el registro"
        private const val MSG_REGISTER_GENERIC = "No se pudo crear la cuenta. Revisa los datos e inténtalo de nuevo"
        private const val MSG_REGISTER_DUPLICATE_EMAIL = "Este correo ya está registrado"
        private const val MSG_REGISTER_DUPLICATE_CEDULA = "Esta cédula ya está registrada"
        private const val MSG_REGISTER_DUPLICATE_BOTH = "El correo o la cédula ya están registrados"
    }
}
