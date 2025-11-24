package com.example.aura.home
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// Estado para saber si la UI está cargando, exitosa o falló
sealed class MisDatosUiState {
    object Loading : MisDatosUiState()
    object Success : MisDatosUiState()
    data class Error(val message: String) : MisDatosUiState()
}

class MisDatosViewModel : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    // --- Estados de los campos de texto ---
    private val _email = MutableStateFlow("")
    val email = _email.asStateFlow()

    private val _nombre = MutableStateFlow("")
    val nombre = _nombre.asStateFlow()

    private val _apellidos = MutableStateFlow("")
    val apellidos = _apellidos.asStateFlow()

    private val _fechaNac = MutableStateFlow("")
    val fechaNac = _fechaNac.asStateFlow()

    // --- Estado general de la UI ---
    private val _uiState = MutableStateFlow<MisDatosUiState>(MisDatosUiState.Loading)
    val uiState = _uiState.asStateFlow()

    // --- Eventos para mostrar "Toasts" (mensajes) ---
    private val _toastEvent = MutableSharedFlow<String>()
    val toastEvent = _toastEvent.asSharedFlow()

    init {
        fetchUserData()
    }

    private fun fetchUserData() {
        viewModelScope.launch {
            _uiState.value = MisDatosUiState.Loading
            val user = auth.currentUser
            if (user == null) {
                _uiState.value = MisDatosUiState.Error("No se encontró usuario")
                return@launch
            }

            // 1. Obtenemos el Email desde Auth
            _email.value = user.email ?: "Email no disponible"

            // 2. Obtenemos el resto de datos desde Firestore
            try {
                val doc = db.collection("Usuarios").document(user.uid).get().await()
                _nombre.value = doc.getString("nombre") ?: ""
                _apellidos.value = doc.getString("apellidos") ?: ""
                _fechaNac.value = doc.getString("fechaNac") ?: ""
                _uiState.value = MisDatosUiState.Success
            } catch (e: Exception) {
                _uiState.value = MisDatosUiState.Error("Error al cargar datos: ${e.message}")
            }
        }
    }

    fun onNombreChange(nuevoNombre: String) {
        _nombre.value = nuevoNombre
    }

    fun onApellidosChange(nuevosApellidos: String) {
        _apellidos.value = nuevosApellidos
    }

    fun onFechaNacChange(nuevaFecha: String) {
        _fechaNac.value = nuevaFecha
    }

    /**
     * Guarda los datos personales (Nombre, Apellidos, FechaNac) en Firestore.
     */
    fun onSaveDatosPersonales(nombre: String, apellidos: String, fechaNac: String) {
        val uid = auth.currentUser?.uid ?: return

        viewModelScope.launch {
            try {
                val updates = mapOf(
                    "nombre" to nombre,
                    "apellidos" to apellidos,
                    "fechaNac" to fechaNac
                )
                db.collection("Usuarios").document(uid).update(updates).await()

                // Actualizamos los estados locales
                _nombre.value = nombre
                _apellidos.value = apellidos
                _fechaNac.value = fechaNac

                _toastEvent.emit("¡Datos actualizados con éxito!")
            } catch (e: Exception) {
                _toastEvent.emit("Error al guardar: ${e.message}")
            }
        }
    }

    /**
     * Envía un email para restablecer la contraseña.
     * Esta es la forma más simple y segura de manejarlo.
     */
    fun onSendPasswordReset() {
        val userEmail = _email.value
        if (userEmail.isBlank()) {
            viewModelScope.launch { _toastEvent.emit("Error: Email no encontrado") }
            return
        }

        viewModelScope.launch {
            try {
                auth.sendPasswordResetEmail(userEmail).await()
                _toastEvent.emit("¡Revisa tu email para cambiar la contraseña!")
            } catch (e: Exception) {
                _toastEvent.emit("Error: ${e.message}")
            }
        }
    }
}