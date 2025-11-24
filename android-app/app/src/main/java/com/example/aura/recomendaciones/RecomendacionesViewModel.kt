package com.example.aura.recomendaciones

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FieldValue

// --- Modelos de Datos ---
data class Prenda(
    val nombre: String,
    val tipo: String,
    val motivo: String,
    val urlImagen: String,
    val colores: List<String>
)

data class Conjunto(
    val titulo: String,
    val descripcion: String,
    val prendas: List<Prenda>
)

// --- Estados de la UI ---
sealed interface RecomendacionesUiState {
    object Idle : RecomendacionesUiState
    object Cargando : RecomendacionesUiState
    data class Error(val mensaje: String) : RecomendacionesUiState
    data class Exito(
        val prendasSueltas: List<Prenda>,
        val conjuntos: List<Conjunto>
    ) : RecomendacionesUiState
}

class RecomendacionesViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<RecomendacionesUiState>(RecomendacionesUiState.Idle)
    val uiState: StateFlow<RecomendacionesUiState> = _uiState

    private val db = FirebaseFirestore.getInstance()
    private val functions = FirebaseFunctions.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val TAG = "AURA_DEBUG" // Filtra por este tag en Logcat

    fun obtenerRecomendaciones() {
        viewModelScope.launch {
            _uiState.value = RecomendacionesUiState.Cargando

            // 1. Verificar Autenticación localmente
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Log.e(TAG, "❌ ERROR FATAL: No hay usuario logueado en la App.")
                _uiState.value = RecomendacionesUiState.Error("Debes iniciar sesión primero.")
                return@launch
            }

            Log.d(TAG, "🟢 Iniciando petición para el UID: ${currentUser.uid}")
            Log.d(TAG, "📡 Llamando a Cloud Function 'generarRecomendaciones'...")

            try {
                // 2. Llamada a la Cloud Function
                val resultado = functions.getHttpsCallable("generarRecomendaciones")
                    .call()
                    .await()

                // 3. Imprimir la respuesta CRUDA del servidor (Esto es lo más importante)
                val datos = resultado.data as? Map<String, Any>
                Log.d(TAG, "📩 Respuesta RAW del servidor: $datos")

                if (datos == null) {
                    Log.e(TAG, "❌ La respuesta data es NULL.")
                    _uiState.value = RecomendacionesUiState.Error("El servidor no devolvió datos.")
                    return@launch
                }

                val status = datos["status"] as? String

                if (status == "success") {
                    Log.d(TAG, "✅ Status SUCCESS. Procesando listas...")

                    // --- Parseo Prendas Sueltas ---
                    val rawPrendas = datos["prendasSueltas"] as? List<Map<String, Any>> ?: emptyList()
                    val listaPrendas = rawPrendas.map { mapToPrenda(it) }
                    Log.d(TAG, "👗 Prendas parseadas: ${listaPrendas.size}")

                    // --- Parseo Conjuntos ---
                    val rawConjuntos = datos["conjuntosArmados"] as? List<Map<String, Any>> ?: emptyList()
                    val listaConjuntos = rawConjuntos.map { mapConjunto ->
                        Conjunto(
                            titulo = mapConjunto["tituloConjunto"] as? String ?: "Conjunto",
                            descripcion = mapConjunto["descripcion"] as? String ?: "",
                            prendas = (mapConjunto["prendas"] as? List<Map<String, Any>> ?: emptyList()).map { mapToPrenda(it) }
                        )
                    }
                    Log.d(TAG, "✨ Conjuntos parseados: ${listaConjuntos.size}")

                    _uiState.value = RecomendacionesUiState.Exito(listaPrendas, listaConjuntos)

                } else {
                    // Aquí es donde capturamos tu error actual
                    val mensajeError = datos["mensajeError"] as? String
                        ?: "Error desconocido (Status: $status)"

                    // Si el mensaje es el que mencionas, es problema de Firestore
                    Log.e(TAG, "❌ Error devuelto por el servidor: $mensajeError")
                    _uiState.value = RecomendacionesUiState.Error(mensajeError)
                }

            } catch (e: Exception) {
                // Errores de red, permisos, etc.
                Log.e(TAG, "🔥 EXCEPCIÓN LOCAL: ${e.message}", e)
                _uiState.value = RecomendacionesUiState.Error("Fallo de conexión: ${e.message}")
            }
        }
    }

    private fun mapToPrenda(map: Map<String, Any>): Prenda {
        return Prenda(
            nombre = map["nombrePrenda"] as? String ?: "Sin nombre",
            tipo = map["tipoPrenda"] as? String ?: "general",
            motivo = map["motivo"] as? String ?: "",
            urlImagen = map["urlImagen"] as? String ?: "", // Si viene vacío, Coil mostrará gris
            colores = (map["coloresSugeridos"] as? List<String>) ?: emptyList()
        )
    }
    fun guardarFavorito(prenda: Prenda) {
        val currentUser = auth.currentUser
        if (currentUser == null) return // Seguridad básica

        Log.d(TAG, "❤️ Guardando en favoritos: ${prenda.nombre}")

        // Creamos el mapa de datos a guardar
        val favoritoData = hashMapOf(
            "nombrePrenda" to prenda.nombre,
            "urlImagen" to prenda.urlImagen,
            "tipo" to prenda.tipo,
            "motivo" to prenda.motivo,
            // Guardamos la fecha para poder ordenar por "más recientes" luego
            "fechaGuardado" to FieldValue.serverTimestamp()
        )

        // Guardamos en la subcolección "Favoritos" del usuario
        db.collection("Usuarios").document(currentUser.uid)
            .collection("Favoritos")
            .add(favoritoData)
            .addOnSuccessListener {
                Log.d(TAG, "✅ Guardado con ID: ${it.id}")
                // Aquí podrías actualizar un estado para mostrar un Toast o cambiar el color del icono
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Error al guardar favorito", e)
            }
    }
}