package com.example.aura.crear_usuario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

sealed class EstadoLogin {
    object Idle : EstadoLogin()
    object Cargando : EstadoLogin()
    object Exitoso : EstadoLogin()
    data class Error(val mensaje: String) : EstadoLogin()
    data class EmailResetEnviado(val mensaje: String) : EstadoLogin()
}

class LoginViewModel : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    private val _estadoLogin = MutableStateFlow<EstadoLogin>(EstadoLogin.Idle)
    val estadoLogin = _estadoLogin.asStateFlow()

    fun loginEmailPassword(email: String, pass: String) {
        if (email.isBlank() || pass.isBlank()) {
            _estadoLogin.value = EstadoLogin.Error("Correo y contraseña no pueden estar vacíos.")
            return
        }

        _estadoLogin.value = EstadoLogin.Cargando
        viewModelScope.launch {
            try {
                auth.signInWithEmailAndPassword(email, pass).await()
                _estadoLogin.value = EstadoLogin.Exitoso
            } catch (e: Exception) {
                _estadoLogin.value = EstadoLogin.Error(e.localizedMessage ?: "Error desconocido")
            }
        }
    }



    fun firebaseAuthConGoogle(idToken: String) {
        _estadoLogin.value = EstadoLogin.Cargando
        viewModelScope.launch {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val authResult = auth.signInWithCredential(credential).await()

                val user = authResult.user
                val isNewUser = authResult.additionalUserInfo?.isNewUser ?: false

                if (isNewUser && user != null) {
                    val nombreCompleto = user.displayName ?: "Usuario Google"
                    val partes = nombreCompleto.split(" ", limit = 2)
                    val nombre = partes.getOrNull(0) ?: ""
                    val apellidos = partes.getOrNull(1) ?: ""

                    val userData = hashMapOf(
                        "nombre" to nombre,
                        "apellidos" to apellidos,
                        "correo" to (user.email ?: ""),
                        "fechaNac" to ""
                    )

                    db.collection("Usuarios").document(user.uid).set(userData).await()
                }

                _estadoLogin.value = EstadoLogin.Exitoso
            } catch (e: Exception) {
                _estadoLogin.value = EstadoLogin.Error(e.localizedMessage ?: "Error de autenticación con Google")
            }
        }
    }

    fun resetPassword(email: String) {
        if (email.isBlank()) {
            _estadoLogin.value = EstadoLogin.Error("Ingresa tu email para restablecer la contraseña.")
            return
        }

        _estadoLogin.value = EstadoLogin.Cargando
        viewModelScope.launch {
            try {
                auth.sendPasswordResetEmail(email).await()
                _estadoLogin.value = EstadoLogin.EmailResetEnviado("Correo enviado. Revisa tu bandeja de entrada.")
            } catch (e: Exception) {
                _estadoLogin.value = EstadoLogin.Error(e.localizedMessage ?: "Error al enviar correo")
            }
        }
    }

    fun resetearEstado() {
        _estadoLogin.value = EstadoLogin.Idle
    }
}