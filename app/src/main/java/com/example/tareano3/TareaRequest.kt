package com.example.tareano3

/** Cuerpo de la solicitud para crear o actualizar una tarea. */
data class TareaRequest(
    val titulo:      String,
    val descripcion: String,
    val estado:      String
)
