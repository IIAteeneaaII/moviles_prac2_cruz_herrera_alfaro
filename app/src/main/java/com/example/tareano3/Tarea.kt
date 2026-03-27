package com.example.tareano3

import com.google.gson.annotations.SerializedName

/**
 * Modelo de una tarea individual.
 * Campos: id, titulo, descripcion, estado, usuario_id, fechas.
 * Estados válidos: pendiente | en_progreso | completada
 */
data class Tarea(
    val id:          Int,
    val titulo:      String,
    val descripcion: String,
    val estado:      String,
    @SerializedName("usuario_id") val usuarioId: Int,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("updated_at") val updatedAt: String
)
