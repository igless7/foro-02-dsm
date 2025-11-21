package com.monica.controlgastos

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.monica.controlgastos.databinding.ActivityRegisterBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    companion object {
        private const val TAG = "RegisterActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Inicializar Firebase
        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()

        // Configurar listeners
        setupClickListeners()
    }

    private fun setupClickListeners() {
        // Botón Registrar
        binding.btnRegister.setOnClickListener {
            registerUser()
        }

        // Texto para volver al Login
        binding.tvLogin.setOnClickListener {
            finish()
        }

        // Botón de regresar
        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    private fun registerUser() {
        val nombre = binding.etName.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()
        val confirmPassword = binding.etConfirmPassword.text.toString().trim()

        // Validaciones
        if (!validateInputs(nombre, email, password, confirmPassword)) return

        showLoading(true)

        // Crear usuario en Firebase Authentication
        auth.createUserWithEmailAndPassword(email, password)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "Usuario creado exitosamente")

                    val user = auth.currentUser

                    // Actualizar el perfil con el nombre
                    val profileUpdates = UserProfileChangeRequest.Builder()
                        .setDisplayName(nombre)
                        .build()

                    user?.updateProfile(profileUpdates)
                        ?.addOnCompleteListener { profileTask ->
                            if (profileTask.isSuccessful) {
                                Log.d(TAG, "Perfil actualizado")
                                // Crear documento de usuario en Firestore
                                createUserDocument(user.uid, nombre, email)
                            } else {
                                showLoading(false)
                                Log.e(TAG, "Error al actualizar perfil", profileTask.exception)
                                // Aún así navegamos porque la cuenta fue creada
                                navigateToMain()
                            }
                        }

                    // Enviar email de verificación (opcional)
                    user?.sendEmailVerification()
                        ?.addOnCompleteListener { emailTask ->
                            if (emailTask.isSuccessful) {
                                Log.d(TAG, "Email de verificación enviado")
                            }
                        }

                } else {
                    showLoading(false)
                    Log.e(TAG, "Error al registrar", task.exception)
                    handleRegistrationError(task.exception)
                }
            }
    }

    private fun createUserDocument(userId: String, nombre: String, email: String) {
        val userData = hashMapOf(
            "nombre" to nombre,
            "email" to email,
            "fechaRegistro" to System.currentTimeMillis()
        )

        firestore.collection("usuarios")
            .document(userId)
            .set(userData)
            .addOnSuccessListener {
                showLoading(false)
                Log.d(TAG, "Documento de usuario creado en Firestore")
                Toast.makeText(this, "¡Registro exitoso!", Toast.LENGTH_SHORT).show()
                navigateToMain()
            }
            .addOnFailureListener { e ->
                showLoading(false)
                Log.e(TAG, "Error al crear documento en Firestore", e)
                // Aún así navegamos porque la cuenta ya fue creada en Auth
                Toast.makeText(this, "Cuenta creada", Toast.LENGTH_SHORT).show()
                navigateToMain()
            }
    }

    private fun validateInputs(
        nombre: String,
        email: String,
        password: String,
        confirmPassword: String
    ): Boolean {
        var isValid = true

        // Validar nombre
        if (nombre.isEmpty()) {
            binding.etName.error = "El nombre es requerido"
            binding.etName.requestFocus()
            isValid = false
        } else if (nombre.length < 3) {
            binding.etName.error = "Mínimo 3 caracteres"
            binding.etName.requestFocus()
            isValid = false
        }

        // Validar email
        if (email.isEmpty()) {
            binding.etEmail.error = "El email es requerido"
            if (isValid) binding.etEmail.requestFocus()
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.etEmail.error = "Email inválido"
            if (isValid) binding.etEmail.requestFocus()
            isValid = false
        }

        // Validar contraseña
        if (password.isEmpty()) {
            binding.etPassword.error = "La contraseña es requerida"
            if (isValid) binding.etPassword.requestFocus()
            isValid = false
        } else if (password.length < 6) {
            binding.etPassword.error = "Mínimo 6 caracteres"
            if (isValid) binding.etPassword.requestFocus()
            isValid = false
        }

        // Validar confirmación de contraseña
        if (confirmPassword.isEmpty()) {
            binding.etConfirmPassword.error = "Confirma tu contraseña"
            if (isValid) binding.etConfirmPassword.requestFocus()
            isValid = false
        } else if (password != confirmPassword) {
            binding.etConfirmPassword.error = "Las contraseñas no coinciden"
            if (isValid) binding.etConfirmPassword.requestFocus()
            isValid = false
        }

        return isValid
    }

    private fun handleRegistrationError(exception: Exception?) {
        val message = when {
            exception?.message?.contains("email address is already in use") == true ->
                "Este email ya está registrado"
            exception?.message?.contains("weak password") == true ->
                "La contraseña es muy débil"
            exception?.message?.contains("badly formatted") == true ->
                "El formato del email es inválido"
            exception?.message?.contains("network") == true ->
                "Error de conexión. Verifica tu internet"
            else ->
                "Error: ${exception?.message}"
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun showLoading(show: Boolean) {
        binding.progressBar.visibility = if (show) View.VISIBLE else View.GONE
        binding.btnRegister.isEnabled = !show
    }

    private fun navigateToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}