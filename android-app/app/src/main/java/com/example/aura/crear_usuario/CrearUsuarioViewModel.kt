package com.example.aura.crear_usuario

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

// EstadoRegistro (sin cambios)
sealed class EstadoRegistro {
    object Idle : EstadoRegistro()
    object Cargando : EstadoRegistro()
    object Exitoso : EstadoRegistro()
    data class Error(val mensaje: String) : EstadoRegistro()
}

class CrearUsuarioViewModel : ViewModel() {

    private val auth: FirebaseAuth = Firebase.auth
    private val db: FirebaseFirestore = Firebase.firestore

    private val _estadoRegistro = MutableStateFlow<EstadoRegistro>(EstadoRegistro.Idle)
    val estadoRegistro = _estadoRegistro.asStateFlow()

    // --- Función de registro ACTUALIZADA ---
    fun registrarUsuario(
        email: String,
        pass: String,
        nombre: String,
        apellidos: String,
        fechaNac: String
    ) {
        // 1. VALIDACIÓN BÁSICA DE CAMPOS VACÍOS
        if (email.isBlank() || pass.isBlank() || nombre.isBlank() || apellidos.isBlank()) {
            _estadoRegistro.value = EstadoRegistro.Error("Todos los campos son obligatorios.")
            return
        }

        // 2. VALIDACIÓN DE FECHA ESTRICTA
        if (!esFechaValida(fechaNac)) {
            _estadoRegistro.value = EstadoRegistro.Error("Ingresa una fecha válida (DD/MM/AAAA).")
            return
        }
        // Validación de campos vacíos
        if (email.isBlank() || pass.isBlank() || nombre.isBlank() || apellidos.isBlank() || fechaNac.isBlank()) {
            _estadoRegistro.value = EstadoRegistro.Error("Todos los campos son obligatorios.")
            return
        }

        // --- ¡NUEVO! Validación de contraseña segura ---
        if (pass.length < 8) {
            _estadoRegistro.value = EstadoRegistro.Error("La contraseña debe tener al menos 8 caracteres.")
            return
        }
        if (!pass.any { it.isDigit() }) {
            _estadoRegistro.value = EstadoRegistro.Error("La contraseña debe incluir al menos un número.")
            return
        }
        if (!pass.any { it.isUpperCase() }) {
            _estadoRegistro.value = EstadoRegistro.Error("La contraseña debe incluir al menos una mayúscula.")
            return
        }
        if (pass.all { it.isLetterOrDigit() }) {
            _estadoRegistro.value = EstadoRegistro.Error("La contraseña debe incluir al menos un carácter especial (ej. !@#$).")
            return
        }
        // --- Fin de la validación ---

        _estadoRegistro.value = EstadoRegistro.Cargando
        viewModelScope.launch {
            try {
                // 1. Crear usuario en Auth
                val authResult = auth.createUserWithEmailAndPassword(email, pass).await()
                val uid = authResult.user?.uid

                if (uid != null) {
                    // 2. Guardar datos en Firestore
                    val userData = hashMapOf(
                        "nombre" to nombre,
                        "apellidos" to apellidos,
                        "fechaNacimiento" to fechaNac,
                        "correo" to email,
                        "rol" to "cliente"
                    )

                    db.collection("Usuarios").document(uid)
                        .set(userData)
                        .await()

                    // 3. Notificar Éxito
                    _estadoRegistro.value = EstadoRegistro.Exitoso
                } else {
                    _estadoRegistro.value = EstadoRegistro.Error("Error al obtener el ID del usuario.")
                }

            } catch (e: Exception) {
                val mensajeError = e.localizedMessage ?: "Error desconocido"
                _estadoRegistro.value = EstadoRegistro.Error("Error: $mensajeError")
            }
        }
    }
    // --- FUNCIÓN AUXILIAR PARA VALIDAR FECHA ---
    private fun esFechaValida(fecha: String): Boolean {
        // Asumimos que la fecha llega limpia "DDMMAAAA" o formateada "DD/MM/AAAA"
        // Tu UI manda la fecha formateada visualmente, pero asegurémonos de limpiarla
        val fechaLimpia = fecha.replace("/", "")

        if (fechaLimpia.length != 8) return false

        return try {
            val formatter = DateTimeFormatter.ofPattern("ddMMuuuu")
                .withResolverStyle(ResolverStyle.STRICT) // STRICT evita fechas como 30 de Febrero
            val fechaParsed = LocalDate.parse(fechaLimpia, formatter)

            // Validar que no sea una fecha futura ni muy antigua (ej. año 1800)
            val hoy = LocalDate.now()
            fechaParsed.isBefore(hoy) && fechaParsed.year > 1900
        } catch (e: Exception) {
            false
        }
    }
}