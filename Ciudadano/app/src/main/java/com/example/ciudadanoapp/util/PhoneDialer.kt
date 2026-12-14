package com.example.ciudadanoapp.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log

/**
 * Abre la aplicación de teléfono de Android (marcador) con el número
 * ya precargado, sin realizar la llamada automáticamente.
 *
 * Usa Intent.ACTION_DIAL a propósito:
 * - NO requiere el permiso android.permission.CALL_PHONE.
 * - NO realiza la llamada por sí sola; el usuario debe pulsar
 *   el botón de llamar dentro de la app de teléfono.
 *
 * @param context Context de Android (ej. LocalContext.current en Compose).
 * @param phone Número de teléfono tal como viene del backend (Somee).
 * @return true si se pudo abrir el marcador, false si no había ninguna
 *         app capaz de manejar el Intent (dispositivo sin app de teléfono).
 */
fun openPhoneDialer(context: Context, phone: String): Boolean {
    val intent = Intent(
        Intent.ACTION_DIAL,
        Uri.parse("tel:$phone")
    )

    return try {
        context.startActivity(intent)
        true
    } catch (e: ActivityNotFoundException) {
        // Dispositivo sin aplicación capaz de manejar ACTION_DIAL.
        // No debe crashear la app; solo se registra el problema.
        Log.w("PhoneDialer", "No se encontró una app para manejar ACTION_DIAL", e)
        false
    }
}
