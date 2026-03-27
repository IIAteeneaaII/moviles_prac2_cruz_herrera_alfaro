package com.example.tareano3

/**
 * Modelo de solicitud de registro de usuario.
 * La contraseña viaja como hash SHA-256 generado en el cliente.
 */
data class RegisterRequest(
    val nombre:   String,
    val email:    String,
    val password: String
)
