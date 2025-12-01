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

    private val _favoritosIds = MutableStateFlow<Set<String>>(emptySet())
    val favoritosIds: StateFlow<Set<String>> = _favoritosIds
    private val db = FirebaseFirestore.getInstance()
    private val functions = FirebaseFunctions.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val TAG = "AURA_DEBUG"

    fun obtenerRecomendaciones() {
        viewModelScope.launch {
            _uiState.value = RecomendacionesUiState.Cargando

            val currentUser = auth.currentUser
            if (currentUser == null) {
                _uiState.value = RecomendacionesUiState.Error("Debes iniciar sesión primero.")
                return@launch
            }

            try {
                // Llamada a la Cloud Function
                val resultado = functions.getHttpsCallable("generarRecomendaciones")
                    .call()
                    .await()

                val datos = resultado.data as? Map<String, Any>

                if (datos == null) {
                    _uiState.value = RecomendacionesUiState.Error("El servidor no devolvió datos.")
                    return@launch
                }

                val status = datos["status"] as? String

                if (status == "success") {
                    // --- Parseo Prendas Sueltas ---
                    val rawPrendas = datos["prendasSueltas"] as? List<Map<String, Any>> ?: emptyList()
                    val listaPrendas = rawPrendas.map { mapToPrenda(it) }

                    // --- Parseo Conjuntos ---
                    val rawConjuntos = datos["conjuntosArmados"] as? List<Map<String, Any>> ?: emptyList()
                    val listaConjuntos = rawConjuntos.map { mapConjunto ->
                        Conjunto(
                            titulo = mapConjunto["tituloConjunto"] as? String ?: "Conjunto",
                            descripcion = mapConjunto["descripcion"] as? String ?: "",
                            prendas = (mapConjunto["prendas"] as? List<Map<String, Any>> ?: emptyList()).map { mapToPrenda(it) }
                        )
                    }

                    _uiState.value = RecomendacionesUiState.Exito(listaPrendas, listaConjuntos)

                } else {
                    val mensajeError = datos["mensajeError"] as? String ?: "Error desconocido"
                    _uiState.value = RecomendacionesUiState.Error(mensajeError)
                }

            } catch (e: Exception) {
                Log.e(TAG, "🔥 EXCEPCIÓN: ${e.message}", e)
                _uiState.value = RecomendacionesUiState.Error("Fallo de conexión: ${e.message}")
            }
        }
    }

    private fun mapToPrenda(map: Map<String, Any>): Prenda {
        return Prenda(
            nombre = map["nombrePrenda"] as? String ?: "Sin nombre",
            tipo = map["tipoPrenda"] as? String ?: "general",
            motivo = map["motivo"] as? String ?: "",
            urlImagen = map["urlImagen"] as? String ?: "",
            colores = (map["coloresSugeridos"] as? List<String>) ?: emptyList()
        )
    }

    // =========================================================
    //  NUEVA LÓGICA DE FAVORITOS (Prendas y Conjuntos)
    // =========================================================

    /**
     * Guarda una PRENDA individual en la colección Favoritos
     */
    // =========================================================
    //  LÓGICA CORREGIDA: EVITAR DUPLICADOS (USAR .set EN VEZ DE .add)
    // =========================================================

    fun guardarPrendaFavorita(prenda: Prenda) {
        val currentUser = auth.currentUser ?: return

        val favoritoData = hashMapOf(
            "tipoItem" to "prenda",
            "nombre" to prenda.nombre,
            "subtipo" to prenda.tipo,
            "motivo" to prenda.motivo,
            "urlImagen" to prenda.urlImagen,
            "colores" to prenda.colores,
            "fechaGuardado" to FieldValue.serverTimestamp()
        )

        // TRUCO: Creamos un ID único usando el nombre de la prenda.
        // Reemplazamos espacios o barras por seguridad, aunque Firestore suele aguantarlos.
        val uniqueId = "prenda_${prenda.nombre.replace("/", "-")}"

        db.collection("Usuarios").document(currentUser.uid)
            .collection("Favoritos")
            .document(uniqueId) // <--- USAMOS UN ID FIJO
            .set(favoritoData)  // <--- .set() SOBRESCRIBE SI YA EXISTE
            .addOnSuccessListener {
                Log.d(TAG, "✅ Favorito guardado/actualizado (Sin duplicados)")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Error al guardar favorito", e)
            }
    }

    fun guardarConjuntoFavorito(conjunto: Conjunto) {
        val currentUser = auth.currentUser ?: return

        val urlsPrendas = conjunto.prendas.map { it.urlImagen }

        val favoritoData = hashMapOf(
            "tipoItem" to "outfit",
            "titulo" to conjunto.titulo,
            "descripcion" to conjunto.descripcion,
            "imagenesPrendas" to urlsPrendas,
            "fechaGuardado" to FieldValue.serverTimestamp()
        )

        // TRUCO: ID único basado en el título del conjunto
        val uniqueId = "outfit_${conjunto.titulo.replace("/", "-")}"

        db.collection("Usuarios").document(currentUser.uid)
            .collection("Favoritos")
            .document(uniqueId) // <--- ID FIJO
            .set(favoritoData)  // <--- SOBRESCRIBE
            .addOnSuccessListener {
                Log.d(TAG, "✅ Conjunto guardado/actualizado (Sin duplicados)")
            }
            .addOnFailureListener { e ->
                Log.e(TAG, "❌ Error al guardar conjunto", e)
            }
    }
    fun togglePrendaFavorita(prenda: Prenda) {
        val currentUser = auth.currentUser ?: return

        // Generamos el mismo ID único que usamos antes
        val idUnico = "prenda_${prenda.nombre.replace("/", "-")}"

        val listaActual = _favoritosIds.value.toMutableSet()

        if (listaActual.contains(idUnico)) {
            // A) YA ESTABA LIKEADO -> LO QUITAMOS (Borrar de DB y de la lista visual)
            listaActual.remove(idUnico)
            _favoritosIds.value = listaActual // Actualiza UI rápido

            db.collection("Usuarios").document(currentUser.uid)
                .collection("Favoritos").document(idUnico).delete()

        } else {
            // B) NO ESTABA -> LO GUARDAMOS (Guardar en DB y añadir a lista visual)
            listaActual.add(idUnico)
            _favoritosIds.value = listaActual // Actualiza UI rápido

            val favoritoData = hashMapOf(
                "tipoItem" to "prenda",
                "nombre" to prenda.nombre,
                "subtipo" to prenda.tipo,
                "motivo" to prenda.motivo,
                "urlImagen" to prenda.urlImagen,
                "colores" to prenda.colores,
                "fechaGuardado" to FieldValue.serverTimestamp()
            )
            db.collection("Usuarios").document(currentUser.uid)
                .collection("Favoritos").document(idUnico).set(favoritoData)
        }
    }
    fun toggleConjuntoFavorito(conjunto: Conjunto) {
        val currentUser = auth.currentUser ?: return
        val idUnico = "outfit_${conjunto.titulo.replace("/", "-")}"

        val listaActual = _favoritosIds.value.toMutableSet()

        if (listaActual.contains(idUnico)) {
            // Quitar
            listaActual.remove(idUnico)
            _favoritosIds.value = listaActual
            db.collection("Usuarios").document(currentUser.uid)
                .collection("Favoritos").document(idUnico).delete()
        } else {
            // Guardar
            listaActual.add(idUnico)
            _favoritosIds.value = listaActual

            val urlsPrendas = conjunto.prendas.map { it.urlImagen }
            val favoritoData = hashMapOf(
                "tipoItem" to "outfit",
                "titulo" to conjunto.titulo,
                "descripcion" to conjunto.descripcion,
                "imagenesPrendas" to urlsPrendas,
                "fechaGuardado" to FieldValue.serverTimestamp()
            )
            db.collection("Usuarios").document(currentUser.uid)
                .collection("Favoritos").document(idUnico).set(favoritoData)
        }
    }
}