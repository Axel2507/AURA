package com.example.aura.favoritos

import android.util.Log
import androidx.lifecycle.ViewModel
import com.example.aura.recomendaciones.Conjunto
import com.example.aura.recomendaciones.Prenda
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// --- Estados de la UI ---
sealed interface FavoritesUiState {
    object Cargando : FavoritesUiState
    data class Error(val mensaje: String) : FavoritesUiState
    data class Exito(
        val prendas: List<Prenda>,
        val conjuntos: List<Conjunto>
    ) : FavoritesUiState
    object Vacio : FavoritesUiState
}

class FavoritesViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<FavoritesUiState>(FavoritesUiState.Cargando)
    val uiState: StateFlow<FavoritesUiState> = _uiState

    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()
    private val TAG = "FAVORITES_DEBUG"

    init {
        cargarFavoritos()
    }

    private fun cargarFavoritos() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            _uiState.value = FavoritesUiState.Error("No hay sesión activa")
            return
        }

        Log.d(TAG, "Iniciando carga de favoritos para: ${currentUser.uid}")

        // Escuchamos en tiempo real
        db.collection("Usuarios").document(currentUser.uid)
            .collection("Favoritos")
            .orderBy("fechaGuardado", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "❌ Error al escuchar favoritos", e)
                    _uiState.value = FavoritesUiState.Error(e.message ?: "Error desconocido")
                    return@addSnapshotListener
                }

                if (snapshot == null || snapshot.isEmpty) {
                    Log.d(TAG, "📂 La colección de favoritos está vacía.")
                    _uiState.value = FavoritesUiState.Vacio
                    return@addSnapshotListener
                }

                val listaPrendas = mutableListOf<Prenda>()
                val listaConjuntos = mutableListOf<Conjunto>()

                Log.d(TAG, "📄 Procesando ${snapshot.documents.size} documentos...")

                // --- PROCESAMIENTO SEGURO ---
                for (doc in snapshot.documents) {
                    try {
                        val data = doc.data
                        if (data == null) continue

                        val tipoItem = data["tipoItem"] as? String

                        if (tipoItem == "prenda") {
                            // Conversión SEGURA de lista de colores
                            val rawColores = data["colores"] as? List<*>
                            val coloresSeguros = rawColores?.map { it.toString() } ?: emptyList()

                            val prenda = Prenda(
                                nombre = data["nombre"] as? String ?: "Prenda sin nombre",
                                tipo = data["subtipo"] as? String ?: "",
                                motivo = doc.id, // Usamos el ID del doc para poder borrarlo
                                urlImagen = data["urlImagen"] as? String ?: "",
                                colores = coloresSeguros
                            )
                            listaPrendas.add(prenda)

                        } else if (tipoItem == "outfit") {
                            // Conversión SEGURA de lista de imágenes
                            val rawImgs = data["imagenesPrendas"] as? List<*>
                            val urlsImagenes = rawImgs?.map { it.toString() } ?: emptyList()

                            // Creamos prendas "dummy" solo con la imagen para el carrusel visual
                            val prendasDelConjunto = urlsImagenes.map { url ->
                                Prenda("Parte del outfit", "", "", url, emptyList())
                            }

                            val conjunto = Conjunto(
                                titulo = data["titulo"] as? String ?: "Outfit guardado",
                                descripcion = doc.id, // Usamos el ID del doc para poder borrarlo
                                prendas = prendasDelConjunto
                            )
                            listaConjuntos.add(conjunto)
                        } else {
                            Log.w(TAG, "⚠️ Documento ${doc.id} tiene tipoItem desconocido: $tipoItem")
                        }

                    } catch (exception: Exception) {
                        // Si un documento falla, LO IGNORAMOS y seguimos con el siguiente.
                        // Esto evita que la app se cierre.
                        Log.e(TAG, "🔥 Error CRÍTICO procesando documento ${doc.id}", exception)
                    }
                }

                Log.d(TAG, "✅ Carga finalizada: ${listaPrendas.size} prendas, ${listaConjuntos.size} conjuntos.")
                _uiState.value = FavoritesUiState.Exito(listaPrendas, listaConjuntos)
            }
    }

    fun eliminarFavorito(docId: String) {
        val currentUser = auth.currentUser ?: return
        Log.d(TAG, "🗑️ Intentando eliminar documento: $docId")

        db.collection("Usuarios").document(currentUser.uid)
            .collection("Favoritos").document(docId)
            .delete()
            .addOnSuccessListener { Log.d(TAG, "✅ Favorito eliminado correctamente") }
            .addOnFailureListener { Log.e(TAG, "❌ Error al eliminar", it) }
    }
}