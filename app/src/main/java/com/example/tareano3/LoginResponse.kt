package com.example.tareano3

/**
 * Respuesta del endpoint POST /auth/login.
 * Incluye el token de sesión y los datos básicos del usuario autenticado.
 */
data class LoginResponse(
    val mensaje:  String?,
    val token:    String?,
    val usuario:  UsuarioInfo?,
    val error:    String?
)

/** Datos del usuario incluidos en la respuesta de login. */
data class UsuarioInfo(
    val id:     Int,
    val nombre: String,
    val email:  String
)
