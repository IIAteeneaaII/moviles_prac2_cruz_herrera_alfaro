package com.example.tareano3

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val etUsername = findViewById<EditText>(R.id.etUsername)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val btnLogin = findViewById<Button>(R.id.btnLogin)
        val tvMessage = findViewById<TextView>(R.id.tvMessage)
        val tvApiStatus = findViewById<TextView>(R.id.tvApiStatus)

        // 10.0.2.2 es la dirección especial del emulador de Android para acceder al localhost
        val retrofit = Retrofit.Builder()
            .baseUrl("http://10.0.2.2:5000")
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val apiService = retrofit.create(ApiService::class.java)

        // Ejercicio 1 – Verificar que la API está activa al iniciar la app
        apiService.getStatus().enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                if (response.isSuccessful) {
                    val msg = response.body()?.message ?: "API activa"
                    tvApiStatus.text = "✅ Servidor: $msg"
                    tvApiStatus.setTextColor(android.graphics.Color.rgb(0, 128, 0))
                } else {
                    tvApiStatus.text = "⚠️ El servidor respondió con error ${response.code()}"
                    tvApiStatus.setTextColor(android.graphics.Color.rgb(200, 100, 0))
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                tvApiStatus.text = "❌ Sin conexión con el servidor"
                tvApiStatus.setTextColor(android.graphics.Color.RED)
            }
        })

        btnLogin.setOnClickListener {
            val user = etUsername.text.toString().trim()
            val pass = etPassword.text.toString().trim()

            if (user.isEmpty() || pass.isEmpty()) {
                tvMessage.text = "Llena ambos campos"
                tvMessage.setTextColor(Color.RED)
                return@setOnClickListener
            }

            tvMessage.text = "Iniciando sesión..."
            tvMessage.setTextColor(Color.GRAY)

            // Empaquetamos la petición de Login
            val request = LoginRequest(user, pass)

            apiService.loginUser(request).enqueue(object : Callback<LoginResponse> {
                override fun onResponse(call: Call<LoginResponse>, response: Response<LoginResponse>) {
                    if (response.isSuccessful) {
                        // ¡LOGIN EXITOSO!
                        // Creamos el Intent para viajar a WelcomeActivity
                        val intent = Intent(this@MainActivity, WelcomeActivity::class.java)
                        // Le metemos el nombre de usuario a la maleta del viaje
                        intent.putExtra("USERNAME", user)
                        // Arrancamos el viaje
                        startActivity(intent)

                        // Limpiamos el mensaje por si el usuario regresa atrás
                        tvMessage.text = ""
                    } else {
                        // LOGIN FALLIDO (contraseña incorrecta o usuario no existe)
                        tvMessage.text = "Error: Credenciales incorrectas"
                        tvMessage.setTextColor(Color.RED)
                    }
                }

                override fun onFailure(call: Call<LoginResponse>, t: Throwable) {
                    // Ejercicio 4 – Manejo de errores de red: mensaje amigable sin crashear
                    tvMessage.text = "Sin conexión con el servidor. Verifica que el backend esté activo."
                    tvMessage.setTextColor(Color.RED)
                }
            })
        }

        val btnGoToRegister = findViewById<Button>(R.id.btnGoToRegister)

        btnGoToRegister.setOnClickListener {
            // Viajamos a la pantalla de Registro
            val intent = Intent(this@MainActivity, RegisterActivity::class.java)
            startActivity(intent)
        }
    }
}