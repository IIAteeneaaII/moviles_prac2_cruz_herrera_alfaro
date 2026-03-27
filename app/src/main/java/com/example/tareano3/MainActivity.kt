package com.example.tareano3

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout
import com.google.android.material.navigation.NavigationView
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.MessageDigest

/**
 * Activity principal: pantalla de inicio de sesión con NavigationDrawer.
 * Permite navegar a Registro, CRUD de Tareas y Cerrar Sesión desde el menú lateral.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var drawerLayout: DrawerLayout
    private lateinit var prefs: SharedPreferences
    private lateinit var apiService: ApiService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        prefs = getSharedPreferences("TareasPrefs", Context.MODE_PRIVATE)

        // Configurar Retrofit una sola vez
        val retrofit = Retrofit.Builder()
            .baseUrl("http://10.0.2.2:5000")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        apiService = retrofit.create(ApiService::class.java)

        configurarToolbarYDrawer()
        configurarFormularioLogin()
        verificarEstadoServidor()
    }

    /** Configura la Toolbar, el DrawerLayout y el NavigationView. */
    private fun configurarToolbarYDrawer() {
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        drawerLayout = findViewById(R.id.drawerLayout)
        val navView = findViewById<NavigationView>(R.id.navigationView)

        // Ícono de hamburguesa para abrir/cerrar el drawer
        val toggle = ActionBarDrawerToggle(
            this, drawerLayout, toolbar,
            R.string.navigation_drawer_open,
            R.string.navigation_drawer_close
        )
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // Actualizar el encabezado con los datos del usuario (si hay sesión activa)
        actualizarEncabezadoDrawer(navView)

        // Manejar la navegación desde el menú lateral
        navView.setNavigationItemSelectedListener { item ->
            drawerLayout.closeDrawer(GravityCompat.START)
            when (item.itemId) {
                R.id.nav_login   -> { /* Ya estamos aquí */ }
                R.id.nav_register -> startActivity(Intent(this, RegisterActivity::class.java))
                R.id.nav_tareas  -> abrirTareas()
                R.id.nav_logout  -> cerrarSesion(navView)
            }
            true
        }

        // Manejar el botón Atrás del sistema: cierra el drawer si está abierto
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START)
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    /** Rellena nombre y email en el encabezado del drawer si hay sesión activa. */
    private fun actualizarEncabezadoDrawer(navView: NavigationView) {
        val header = navView.getHeaderView(0)
        val tvNombre = header.findViewById<TextView>(R.id.tvNavNombre)
        val tvEmail  = header.findViewById<TextView>(R.id.tvNavEmail)
        tvNombre.text = prefs.getString("nombre", "Invitado") ?: "Invitado"
        tvEmail.text  = prefs.getString("email",  "") ?: ""
    }

    /** Configura los campos del formulario y el botón de login. */
    private fun configurarFormularioLogin() {
        val etEmail       = findViewById<EditText>(R.id.etEmail)
        val etPassword    = findViewById<EditText>(R.id.etPassword)
        val btnLogin      = findViewById<Button>(R.id.btnLogin)
        val btnRegistro   = findViewById<Button>(R.id.btnGoToRegister)
        val tvMessage     = findViewById<TextView>(R.id.tvMessage)
        val progressBar   = findViewById<ProgressBar>(R.id.progressBar)

        btnLogin.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val pass  = etPassword.text.toString()

            if (email.isEmpty() || pass.isEmpty()) {
                tvMessage.text = "Por favor, llena todos los campos"
                tvMessage.setTextColor(Color.RED)
                return@setOnClickListener
            }

            tvMessage.text = "Iniciando sesión..."
            tvMessage.setTextColor(Color.GRAY)
            progressBar.visibility = View.VISIBLE
            btnLogin.isEnabled = false

            // Encriptar la contraseña con SHA-256 antes de enviarla (primera capa)
            val passwordHash = hashSHA256(pass)
            val request = LoginRequest(email, passwordHash)

            apiService.loginUser(request).enqueue(object : Callback<LoginResponse> {
                override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                    progressBar.visibility = View.GONE
                    btnLogin.isEnabled = true

                    if (response.isSuccessful && response.body()?.token != null) {
                        val body = response.body()!!
                        // Guardar token y datos del usuario en SharedPreferences
                        prefs.edit().apply {
                            putString("token",  body.token)
                            putString("nombre", body.usuario?.nombre)
                            putString("email",  body.usuario?.email)
                            apply()
                        }
                        tvMessage.text = ""
                        Toast.makeText(
                            this@MainActivity,
                            "¡Bienvenida, ${body.usuario?.nombre}! 💜",
                            Toast.LENGTH_SHORT
                        ).show()
                        // Navegar directamente a la pantalla de tareas
                        abrirTareas()
                    } else {
                        tvMessage.text = "Credenciales incorrectas. Verifica tu email y contraseña."
                        tvMessage.setTextColor(Color.RED)
                    }
                }

                override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                    progressBar.visibility = View.GONE
                    btnLogin.isEnabled = true
                    tvMessage.text = "Sin conexión con el servidor. Verifica que el backend esté activo."
                    tvMessage.setTextColor(Color.RED)
                }
            })
        }

        btnRegistro.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    /** Llama a GET / para mostrar el estado del servidor al iniciar. */
    private fun verificarEstadoServidor() {
        val tvApiStatus = findViewById<TextView>(R.id.tvApiStatus)

        apiService.getStatus().enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                if (response.isSuccessful) {
                    tvApiStatus.text = "✅ Servidor: ${response.body()?.message}"
                    tvApiStatus.setTextColor(Color.rgb(0, 128, 0))
                } else {
                    tvApiStatus.text = "⚠️ El servidor respondió con error ${response.code()}"
                    tvApiStatus.setTextColor(Color.rgb(200, 100, 0))
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                tvApiStatus.text = "❌ Sin conexión con el servidor"
                tvApiStatus.setTextColor(Color.RED)
            }
        })
    }

    /** Abre TareasActivity si hay sesión activa; de lo contrario avisa al usuario. */
    private fun abrirTareas() {
        if (prefs.getString("token", null) != null) {
            startActivity(Intent(this, TareasActivity::class.java))
        } else {
            Toast.makeText(this, "Debes iniciar sesión primero", Toast.LENGTH_SHORT).show()
        }
    }

    /** Invalida el token en el servidor y borra los datos locales. */
    private fun cerrarSesion(navView: NavigationView) {
        val token = prefs.getString("token", null) ?: return
        apiService.logout("Bearer $token").enqueue(object : Callback<GenericResponse> {
            override fun onResponse(call: Call<GenericResponse>, response: Response<GenericResponse>) {
                limpiarSesionLocal(navView)
            }
            override fun onFailure(call: Call<GenericResponse>, t: Throwable) {
                limpiarSesionLocal(navView)
            }
        })
    }

    private fun limpiarSesionLocal(navView: NavigationView) {
        prefs.edit().clear().apply()
        actualizarEncabezadoDrawer(navView)
        Toast.makeText(this, "Sesión cerrada correctamente", Toast.LENGTH_SHORT).show()
    }

    override fun onResume() {
        super.onResume()
        // Actualizar el encabezado del drawer cada vez que se vuelve a esta pantalla
        val navView = findViewById<NavigationView>(R.id.navigationView)
        actualizarEncabezadoDrawer(navView)
    }

    /**
     * Genera el hash SHA-256 de la contraseña en texto plano.
     * Esto proporciona la primera capa de protección; el servidor aplica bcrypt como segunda capa.
     */
    private fun hashSHA256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes  = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
