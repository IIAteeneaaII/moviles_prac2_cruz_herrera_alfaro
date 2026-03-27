package com.example.tareano3

/**
 * Modelo de solicitud de inicio de sesión.
 * La contraseña viaja como hash SHA-256 generado en el cliente
 * para una capa adicional de seguridad en tránsito.
 */
data class LoginRequest(
    val email:    String,
    val password: String
)
