package com.example.map.map.model

data class Citizen(
    val id: Int,
    val name: String,
    val lastName: String,
    val phone: String
)

data class Alert(
    val id: Int,
    val signature: String,
    val lat: Double,
    val lng: Double,
    val emergencyTypeId: Int,
    val emergencyType: String,
    val address: String,
    // null = la API no envió el dato (JSON null o clave ausente).
    // true/false = respuesta real del ciudadano. No colapsar null a false.
    val injured: Boolean?,
    val happeningNow: Boolean?,
    val affectedPerson: Boolean?,
    val additionalInformation: String,
    // Nuevos (con valor por defecto para no romper llamadas existentes)
    val status: String = "",
    val createdAt: String = "",
    val citizen: Citizen? = null
) {
    companion object {
        /** Firma de respaldo, usada solo si la API todavía no expone alertId. */
        fun buildSignature(
            lat: Double,
            lng: Double,
            emergencyTypeId: Int,
            emergencyType: String,
            address: String
        ): String = "$lat|$lng|$emergencyTypeId|$emergencyType|$address"
    }

    /**
     * Clave para detectar duplicados en el polling.
     * Usa el alertId real del backend cuando está disponible (API
     * actualizada); si no, cae a la firma calculada localmente
     * (compatibilidad con la API vieja, sin alertId).
     */
    val dedupeKey: String
        get() = if (id != 0) "id:$id" else "sig:$signature"
}