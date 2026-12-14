package com.example.ciudadanoapp.model

data class AuthUser(
    val id: Int,
    val name: String,
    val lastName: String,
    val cedula: String,
    val email: String,
    val phone: String,
    val role: String,
    val active: Boolean
)
