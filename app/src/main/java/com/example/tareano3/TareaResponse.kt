package com.example.tareano3

/** Respuesta del servidor para operaciones de creación o actualización de tarea. */
data class TareaResponse(
    val mensaje: String?,
    val tarea:   Tarea?,
    val error:   String?
)

/** Respuesta del servidor para el listado de tareas (GET /tareas). */
data class TareasListResponse(
    val tareas: List<Tarea>
)

/** Respuesta genérica del servidor para operaciones sin cuerpo de respuesta. */
data class GenericResponse(
    val mensaje: String?,
    val error:   String?
)
