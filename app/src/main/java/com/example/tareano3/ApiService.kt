package com.example.tareano3

import retrofit2.Call
import retrofit2.http.*

/**
 * Interfaz de servicios REST definida con Retrofit.
 * Cubre autenticación (registro, login, logout) y CRUD completo de tareas.
 * Las rutas de tareas requieren el token Bearer en el encabezado Authorization.
 */
interface ApiService {

    // ---------- Estado del servidor ----------

    @GET("/")
    fun getStatus(): Call<ApiResponse>

    // ---------- Autenticación ----------

    /** Registra un nuevo usuario con nombre, email y contraseña (SHA-256 del cliente). */
    @POST("/auth/register")
    fun registerUser(@Body request: RegisterRequest): Call<RegisterResponse>

    /** Inicia sesión y obtiene un token de sesión seguro. */
    @POST("/auth/login")
    fun loginUser(@Body request: LoginRequest): Call<LoginResponse>

    /** Cierra la sesión activa invalidando el token. */
    @POST("/auth/logout")
    fun logout(@Header("Authorization") token: String): Call<GenericResponse>

    // ---------- CRUD de Tareas ----------

    /** Obtiene todas las tareas del usuario autenticado. */
    @GET("/tareas")
    fun getTareas(@Header("Authorization") token: String): Call<TareasListResponse>

    /** Obtiene una tarea específica por ID. */
    @GET("/tareas/{id}")
    fun getTarea(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Call<TareaResponse>

    /** Crea una nueva tarea para el usuario autenticado. */
    @POST("/tareas")
    fun createTarea(
        @Header("Authorization") token: String,
        @Body tarea: TareaRequest
    ): Call<TareaResponse>

    /** Actualiza una tarea existente por ID. */
    @PUT("/tareas/{id}")
    fun updateTarea(
        @Header("Authorization") token: String,
        @Path("id") id: Int,
        @Body tarea: TareaRequest
    ): Call<TareaResponse>

    /** Elimina una tarea por ID. */
    @DELETE("/tareas/{id}")
    fun deleteTarea(
        @Header("Authorization") token: String,
        @Path("id") id: Int
    ): Call<GenericResponse>
}
