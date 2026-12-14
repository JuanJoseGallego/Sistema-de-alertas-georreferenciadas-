package com.example.ciudadanoapp.repository

import android.content.Context
import android.util.Base64
import com.example.ciudadanoapp.model.AuthUser
import org.json.JSONObject

/**
 * Persistencia de la sesión autenticada.
 * El JWT y los datos básicos del usuario sobreviven al cierre de la app.
 * La contraseña nunca se almacena.
 *
 * Otros repositorios pueden obtener el token con [getToken] o el encabezado
 * Authorization con [getAuthorizationHeader] sin duplicar esta lógica.
 */
class SessionManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun saveSession(token: String, user: AuthUser) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putInt(KEY_USER_ID, user.id)
            .putString(KEY_USER_NAME, user.name)
            .putString(KEY_USER_LAST_NAME, user.lastName)
            .putString(KEY_USER_CEDULA, user.cedula)
            .putString(KEY_USER_EMAIL, user.email)
            .putString(KEY_USER_PHONE, user.phone)
            .putString(KEY_USER_ROLE, user.role)
            .putBoolean(KEY_USER_ACTIVE, user.active)
            .apply()
    }

    fun getToken(): String? {
        return prefs.getString(KEY_TOKEN, null)?.takeIf { it.isNotBlank() }
    }

    fun getAuthorizationHeader(): String? {
        val token = getToken() ?: return null
        return "Bearer $token"
    }

    fun hasSession(): Boolean = getToken() != null

    /**
     * Hay token y, si el JWT trae `exp`, todavía no venció.
     * Si no se puede leer `exp`, no se asume vencido: el backend confirma con 401.
     */
    fun hasUsableSession(): Boolean {
        val token = getToken() ?: return false
        val expirationSeconds = readJwtExpirationSeconds(token) ?: return true
        return currentEpochSeconds() < expirationSeconds
    }

    fun discardExpiredSession() {
        val token = getToken() ?: return
        val expirationSeconds = readJwtExpirationSeconds(token) ?: return
        if (currentEpochSeconds() >= expirationSeconds) {
            clearSession()
        }
    }

    fun getUser(): AuthUser? {
        if (!hasSession()) return null
        return AuthUser(
            id = prefs.getInt(KEY_USER_ID, 0),
            name = prefs.getString(KEY_USER_NAME, "").orEmpty(),
            lastName = prefs.getString(KEY_USER_LAST_NAME, "").orEmpty(),
            cedula = prefs.getString(KEY_USER_CEDULA, "").orEmpty(),
            email = prefs.getString(KEY_USER_EMAIL, "").orEmpty(),
            phone = prefs.getString(KEY_USER_PHONE, "").orEmpty(),
            role = prefs.getString(KEY_USER_ROLE, "").orEmpty(),
            active = prefs.getBoolean(KEY_USER_ACTIVE, false)
        )
    }

    fun clearSession() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "ciudadano_session"
        private const val KEY_TOKEN = "jwt_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_LAST_NAME = "user_last_name"
        private const val KEY_USER_CEDULA = "user_cedula"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_USER_PHONE = "user_phone"
        private const val KEY_USER_ROLE = "user_role"
        private const val KEY_USER_ACTIVE = "user_active"
    }
}

class SessionExpiredException :
    Exception("Tu sesión ha expirado. Inicia sesión nuevamente")

private fun currentEpochSeconds(): Long = System.currentTimeMillis() / 1000L

private fun readJwtExpirationSeconds(token: String): Long? {
    val parts = token.split(".")
    if (parts.size < 2) return null
    return try {
        val decoded = Base64.decode(
            parts[1],
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )
        val payload = JSONObject(String(decoded, Charsets.UTF_8))
        if (payload.has("exp")) payload.getLong("exp") else null
    } catch (_: Exception) {
        null
    }
}
