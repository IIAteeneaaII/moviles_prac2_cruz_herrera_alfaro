package com.example.tareano3

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.floatingactionbutton.FloatingActionButton
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

/**
 * Pantalla CRUD de Tareas.
 * Lista todas las tareas del usuario autenticado y permite:
 *   - Crear una nueva tarea (FAB ＋)
 *   - Editar una tarea existente (botón lápiz de cada elemento)
 *   - Eliminar una tarea (botón papelera, con confirmación)
 * Todas las peticiones incluyen el token Bearer en el encabezado Authorization.
 */
class TareasActivity : AppCompatActivity() {

    private lateinit var apiService:  ApiService
    private lateinit var adapter:     TareasAdapter
    private lateinit var prefs:       SharedPreferences
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmpty:     TextView
    private lateinit var recycler:    RecyclerView

    // Valores internos del Spinner (enviados a la API)
    private val estadosValores  = arrayOf("pendiente", "en_progreso", "completada")
    // Etiquetas visibles en el Spinner
    private val estadosDisplay  = arrayOf("Pendiente", "En Progreso", "Completada")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tareas)

        prefs = getSharedPreferences("TareasPrefs", Context.MODE_PRIVATE)

        // Configurar Retrofit
        val retrofit = Retrofit.Builder()
            .baseUrl("http://10.0.2.2:5000")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        apiService = retrofit.create(ApiService::class.java)

        // Configurar Toolbar con botón de retroceso
        val toolbar = findViewById<Toolbar>(R.id.toolbarTareas)
        setSupportActionBar(toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        toolbar.setNavigationOnClickListener { finish() }

        // Inicializar vistas
        progressBar = findViewById(R.id.progressBarTareas)
        tvEmpty     = findViewById(R.id.tvEmpty)
        recycler    = findViewById(R.id.recyclerViewTareas)

        // Configurar RecyclerView con el adaptador
        adapter = TareasAdapter(
            mutableListOf(),
            onEditar   = { tarea -> mostrarDialogoEditar(tarea) },
            onEliminar = { tarea -> confirmarEliminar(tarea)    }
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        // FAB para agregar nueva tarea
        val fab = findViewById<FloatingActionButton>(R.id.fabAgregarTarea)
        fab.setOnClickListener { mostrarDialogoCrear() }

        // Cargar las tareas al iniciar
        cargarTareas()
    }

    // ==================== CARGA DE DATOS ====================

    /** Obtiene todas las tareas del usuario desde el servidor. */
    private fun cargarTareas() {
        val token = "Bearer ${prefs.getString("token", "")}"
        mostrarCarga(true)

        apiService.getTareas(token).enqueue(object : Callback<TareasListResponse> {
            override fun onResponse(
                call: Call<TareasListResponse>,
                response: Response<TareasListResponse>
            ) {
                mostrarCarga(false)
                if (response.isSuccessful) {
                    val lista = response.body()?.tareas ?: emptyList()
                    adapter.actualizarLista(lista)
                    tvEmpty.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
                    recycler.visibility = if (lista.isEmpty()) View.GONE else View.VISIBLE
                } else {
                    Toast.makeText(this@TareasActivity, "Error al cargar tareas", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<TareasListResponse>, t: Throwable) {
                mostrarCarga(false)
                Toast.makeText(this@TareasActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
            }
        })
    }

    // ==================== DIÁLOGOS CRUD ====================

    /** Muestra el diálogo de creación de tarea con campos vacíos. */
    private fun mostrarDialogoCrear() {
        mostrarDialogo(titulo = "Nueva Tarea", tarea = null)
    }

    /** Muestra el diálogo de edición prellenado con los datos de la tarea. */
    private fun mostrarDialogoEditar(tarea: Tarea) {
        mostrarDialogo(titulo = "Editar Tarea", tarea = tarea)
    }

    /**
     * Diálogo genérico para crear o editar una tarea.
     * Si [tarea] es null, se trata de una creación; si no, es una edición.
     */
    private fun mostrarDialogo(titulo: String, tarea: Tarea?) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_tarea, null)
        val etTitulo      = dialogView.findViewById<EditText>(R.id.etDialogTitulo)
        val etDescripcion = dialogView.findViewById<EditText>(R.id.etDialogDescripcion)
        val spinner       = dialogView.findViewById<Spinner>(R.id.spinnerEstado)

        // Configurar el Spinner con las etiquetas legibles
        val spinnerAdapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, estadosDisplay)
        spinnerAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = spinnerAdapter

        // Si es edición, prellenar los campos con los datos actuales
        if (tarea != null) {
            etTitulo.setText(tarea.titulo)
            etDescripcion.setText(tarea.descripcion)
            val idx = estadosValores.indexOf(tarea.estado).takeIf { it >= 0 } ?: 0
            spinner.setSelection(idx)
        }

        AlertDialog.Builder(this)
            .setTitle(titulo)
            .setView(dialogView)
            .setPositiveButton("Guardar") { _, _ ->
                val nuevoTitulo      = etTitulo.text.toString().trim()
                val nuevaDescripcion = etDescripcion.text.toString().trim()
                val nuevoEstado      = estadosValores[spinner.selectedItemPosition]

                if (nuevoTitulo.isEmpty()) {
                    Toast.makeText(this, "El título no puede estar vacío", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }

                val request = TareaRequest(nuevoTitulo, nuevaDescripcion, nuevoEstado)
                if (tarea == null) {
                    crearTarea(request)
                } else {
                    actualizarTarea(tarea.id, request)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Muestra un diálogo de confirmación antes de eliminar una tarea. */
    private fun confirmarEliminar(tarea: Tarea) {
        AlertDialog.Builder(this)
            .setTitle("Eliminar Tarea")
            .setMessage("¿Estás segura de que deseas eliminar \"${tarea.titulo}\"?")
            .setPositiveButton("Eliminar") { _, _ -> eliminarTarea(tarea.id) }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ==================== OPERACIONES CRUD ====================

    /** Envía POST /tareas para crear una nueva tarea. */
    private fun crearTarea(request: TareaRequest) {
        val token = "Bearer ${prefs.getString("token", "")}"
        mostrarCarga(true)

        apiService.createTarea(token, request).enqueue(object : Callback<TareaResponse> {
            override fun onResponse(call: Call<TareaResponse>, response: Response<TareaResponse>) {
                mostrarCarga(false)
                if (response.isSuccessful) {
                    Toast.makeText(this@TareasActivity, "Tarea creada 🌸", Toast.LENGTH_SHORT).show()
                    cargarTareas()
                } else {
                    Toast.makeText(this@TareasActivity, "Error al crear tarea", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<TareaResponse>, t: Throwable) {
                mostrarCarga(false)
                Toast.makeText(this@TareasActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
            }
        })
    }

    /** Envía PUT /tareas/{id} para actualizar una tarea existente. */
    private fun actualizarTarea(id: Int, request: TareaRequest) {
        val token = "Bearer ${prefs.getString("token", "")}"
        mostrarCarga(true)

        apiService.updateTarea(token, id, request).enqueue(object : Callback<TareaResponse> {
            override fun onResponse(call: Call<TareaResponse>, response: Response<TareaResponse>) {
                mostrarCarga(false)
                if (response.isSuccessful) {
                    Toast.makeText(this@TareasActivity, "Tarea actualizada 💜", Toast.LENGTH_SHORT).show()
                    cargarTareas()
                } else {
                    Toast.makeText(this@TareasActivity, "Error al actualizar tarea", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<TareaResponse>, t: Throwable) {
                mostrarCarga(false)
                Toast.makeText(this@TareasActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
            }
        })
    }

    /** Envía DELETE /tareas/{id} para eliminar una tarea. */
    private fun eliminarTarea(id: Int) {
        val token = "Bearer ${prefs.getString("token", "")}"
        mostrarCarga(true)

        apiService.deleteTarea(token, id).enqueue(object : Callback<GenericResponse> {
            override fun onResponse(call: Call<GenericResponse>, response: Response<GenericResponse>) {
                mostrarCarga(false)
                if (response.isSuccessful) {
                    Toast.makeText(this@TareasActivity, "Tarea eliminada", Toast.LENGTH_SHORT).show()
                    cargarTareas()
                } else {
                    Toast.makeText(this@TareasActivity, "Error al eliminar tarea", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onFailure(call: Call<GenericResponse>, t: Throwable) {
                mostrarCarga(false)
                Toast.makeText(this@TareasActivity, "Error de conexión", Toast.LENGTH_SHORT).show()
            }
        })
    }

    // ==================== UTILIDADES ====================

    /** Muestra u oculta la barra de progreso. */
    private fun mostrarCarga(mostrar: Boolean) {
        progressBar.visibility = if (mostrar) View.VISIBLE else View.GONE
    }
}
