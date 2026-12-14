package com.example.map.map.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.map.map.model.AlertZone

/**
 * Persistencia local (SharedPreferences) de la zona de emergencias.
 * No toca backend: es 100% local al dispositivo.
 */
class AlertZoneRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getZone(): AlertZone? {
        val minLat = prefs.getString(KEY_MIN_LAT, null)?.toDoubleOrNull() ?: return null
        val maxLat = prefs.getString(KEY_MAX_LAT, null)?.toDoubleOrNull() ?: return null
        val minLng = prefs.getString(KEY_MIN_LNG, null)?.toDoubleOrNull() ?: return null
        val maxLng = prefs.getString(KEY_MAX_LNG, null)?.toDoubleOrNull() ?: return null
        return AlertZone(minLat = minLat, maxLat = maxLat, minLng = minLng, maxLng = maxLng)
    }

    fun saveZone(zone: AlertZone) {
        prefs.edit()
            .putString(KEY_MIN_LAT, zone.minLat.toString())
            .putString(KEY_MAX_LAT, zone.maxLat.toString())
            .putString(KEY_MIN_LNG, zone.minLng.toString())
            .putString(KEY_MAX_LNG, zone.maxLng.toString())
            .apply()
    }

    fun clearZone() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "alert_zone_prefs"
        private const val KEY_MIN_LAT = "min_lat"
        private const val KEY_MAX_LAT = "max_lat"
        private const val KEY_MIN_LNG = "min_lng"
        private const val KEY_MAX_LNG = "max_lng"
    }
}