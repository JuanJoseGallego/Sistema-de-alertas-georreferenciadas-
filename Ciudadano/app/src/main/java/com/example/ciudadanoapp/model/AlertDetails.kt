package com.example.ciudadanoapp.model

/**
 * Datos capturados en AlertDetailsScreen.
 * Vive en model/ (no en view/ ni viewmodel/) porque representa
 * datos de dominio, no UI ni lógica de coordinación.
 *
 * Los tres campos Boolean? usan null cuando el ciudadano no respondió
 * la pregunta (no se envían al backend y no se muestran al policía).
 */
data class AlertDetails(
    val address: String,
    val injured: Boolean?,
    val happeningNow: Boolean?,
    val affectedPerson: Boolean?,
    val additionalInformation: String
)