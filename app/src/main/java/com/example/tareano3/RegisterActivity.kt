package com.example.tareano3

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.MessageDigest

/**
 * Pantalla de Registro de Usuario.
 * Solicita nombre completo, email y contraseña (con confirmación).
 * La contraseña se encripta con SHA-256 antes de enviarla al servidor,
 * donde se vuelve a encriptar con bcrypt (doble capa de seguridad).
 */
class RegisterActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // Enlazar vistas del layout
        val etNombre          = findViewById<EditText>(R.id.etRegNombre)
        val etEmail           = findViewById<EditText>(R.id.etRegEmail)
        val etPassword        = findViewById<EditText>(R.id.etRegPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etRegConfirmPassword)
        val btnRegistrar      = findViewById<Button>(R.id.btnRegister)
        val tvMessage         = findViewById<TextView>(R.id.tvRegMessage)
        val progressBar       = findViewById<ProgressBar>(R.id.progressBarReg)

        // Configurar Retrofit
        val retrofit = Retrofit.Builder()
            .baseUrl("http://10.0.2.2:5000")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
        val apiService = retrofit.create(ApiService::class.java)

        btnRegistrar.setOnClickListener {
            val nombre   = etNombre.text.toString().trim()
            val email    = etEmail.text.toString().trim()
            val pass     = etPassword.text.toString()
            val confirm  = etConfirmPassword.text.toString()

            // Validaciones locales antes de la llamada HTTP
            if (nombre.isEmpty()) {
                tvMessage.text = "El nombre completo es requerido"
                tvMessage.setTextColor(Color.RED)
                return@setOnClickListener
            }
            if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                tvMessage.text = "Ingresa un correo electrónico válido"
                tvMessage.setTextColor(Color.RED)
                return@setOnClickListener
            }
            if (pass.length < 6) {
                tvMessage.text = "La contraseña debe tener al menos 6 caracteres"
                tvMessage.setTextColor(Color.RED)
                return@setOnClickListener
            }
            if (pass != confirm) {
                tvMessage.text = "Las contraseñas no coinciden"
                tvMessage.setTextColor(Color.RED)
                return@setOnClickListener
            }

            tvMessage.text = "Registrando..."
            tvMessage.setTextColor(Color.GRAY)
            progressBar.visibility = View.VISIBLE
            btnRegistrar.isEnabled = false

            // Encriptar la contraseña con SHA-256 (primera capa de seguridad)
            val passwordHash = hashSHA256(pass)
            val request = RegisterRequest(nombre, email, passwordHash)

            apiService.registerUser(request).enqueue(object : Callback<RegisterResponse> {
                override fun onResponse(
                    call: Call<RegisterResponse>,
                    response: Response<RegisterResponse>
                ) {
                    progressBar.visibility = View.GONE
                    btnRegistrar.isEnabled = true

                    if (response.isSuccessful) {
                        Toast.makeText(
                            this@RegisterActivity,
                            "¡Cuenta creada! Ahora inicia sesión 🌸",
                            Toast.LENGTH_LONG
                        ).show()
                        // Regresar a la pantalla de login
                        startActivity(Intent(this@RegisterActivity, MainActivity::class.java))
                        finish()
                    } else {
                        val msg = when (response.code()) {
                            409  -> "El email ya está registrado"
                            400  -> "Datos inválidos. Revisa los campos"
                            else -> "Error en el servidor (${response.code()})"
                        }
                        tvMessage.text = msg
                        tvMessage.setTextColor(Color.RED)
                    }
                }

                override fun onFailure(call: Call<RegisterResponse>, t: Throwable) {
                    progressBar.visibility = View.GONE
                    btnRegistrar.isEnabled = true
                    tvMessage.text = "Sin conexión con el servidor. Verifica que el backend esté activo."
                    tvMessage.setTextColor(Color.RED)
                }
            })
        }
    }

    /**
     * Genera el hash SHA-256 de la contraseña en texto plano.
     * El servidor aplica bcrypt sobre este hash como segunda capa de protección.
     */
    private fun hashSHA256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes  = digest.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
