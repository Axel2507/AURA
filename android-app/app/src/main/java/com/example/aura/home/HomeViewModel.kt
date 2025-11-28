package com.example.aura.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.Query
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.Date

data class UserData(
    val nombre: String = "Usuario",
    val apellidos: String = "",
    val correo: String = ""
)

data class AnalisisPrevio(
    val titulo: String,
    val subtitulo: String = "Colorimetría",
    val fecha: String,
    val esPlaceholder: Boolean = false
)

class HomeViewModel : ViewModel() {
    private val TAG = "HomeViewModel_AURA"
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    private val _userData = MutableStateFlow(UserData())
    val userData = _userData.asStateFlow()
    private var listenerColorimetria: ListenerRegistration? = null

    private val _analisisColorimetria = MutableStateFlow(
        AnalisisPrevio(titulo = "Cargando...", fecha = "...", esPlaceholder = true)
    )
    val analisisColorimetria = _analisisColorimetria.asStateFlow()

    init {
        fetchUserData()
        iniciarEscuchaAnalisisEnTiempoReal()
    }

    private fun fetchUserData() {
        val uid = auth.currentUser?.uid
        Log.d(TAG, "fetchUserData: Usando UID: $uid")

        // ✅ CAMBIO 1: Si no hay usuario, no continuar
        if (uid == null) {
            _userData.value = UserData(nombre = "Invitado")
            Log.w(TAG, "fetchUserData: No hay usuario autenticado")
            return
        }

        viewModelScope.launch {
            try {
                val doc = db.collection("Usuarios").document(uid).get().await()
                val user = doc.toObject(UserData::class.java)
                _userData.value = user ?: UserData(nombre = "Usuario")
                Log.d(TAG, "fetchUserData: Éxito. Nombre: ${user?.nombre}")
            } catch (e: Exception) {
                _userData.value = UserData(nombre = "Usuario")
                Log.e(TAG, "fetchUserData: Error: ${e.message}")
            }
        }
    }


    private fun iniciarEscuchaAnalisisEnTiempoReal() {
        val uid = auth.currentUser?.uid

        if (uid == null) {
            _analisisColorimetria.value = AnalisisPrevio(
                titulo = "Realizar Análisis",
                fecha = "Inicia sesión",
                esPlaceholder = true
            )
            return
        }

        // 1. Removemos cualquier listener anterior para evitar duplicados
        listenerColorimetria?.remove()

        Log.d(TAG, "🎧 Iniciando escucha en tiempo real para: $uid")

        val query = db.collection("Usuarios").document(uid)
            .collection("AnalisisHechos")
            .whereIn("tipo", listOf("Colorimetria", "colorimetria"))
            .orderBy("fechaAnalisis", Query.Direction.DESCENDING)
            .limit(1)

        // 2. Usamos addSnapshotListener en lugar de get().await()
        listenerColorimetria = query.addSnapshotListener { snapshot, error ->

            if (error != null) {
                Log.e(TAG, "Error escuchando análisis: ${error.message}")
                return@addSnapshotListener
            }

            if (snapshot != null && !snapshot.isEmpty) {
                // ¡HAY DATOS NUEVOS O CAMBIARON!
                val doc = snapshot.documents.first()

                // Formateamos el nombre para que se vea bonito (ej: invierno-oscuro -> Invierno Oscuro)
                val estacionRaw = doc.getString("estacion") ?: "Resultado"
                val tituloFormateado = estacionRaw.replace("-", " ").uppercase()

                val timestamp = doc.getTimestamp("fechaAnalisis")
                val fechaFormateada = if (timestamp != null) {
                    val sdf = SimpleDateFormat("d 'de' MMMM", Locale("es", "ES"))
                    sdf.format(timestamp.toDate())
                } else {
                    "Reciente"
                }

                _analisisColorimetria.value = AnalisisPrevio(
                    titulo = tituloFormateado,
                    fecha = fechaFormateada,
                    esPlaceholder = false
                )
                Log.d(TAG, "✅ UI Actualizada en tiempo real: $tituloFormateado")

            } else {
                // NO HAY ANÁLISIS AÚN
                _analisisColorimetria.value = AnalisisPrevio(
                    titulo = "Realizar Análisis",
                    fecha = "Descubre tu paleta ideal",
                    esPlaceholder = true
                )
            }
        }
    }
    fun limpiarDatos() {
        Log.d(TAG, "🧹 Limpiando datos del ViewModel")
        listenerColorimetria?.remove()
        _userData.value = UserData()

        // CORRECCIÓN AQUÍ: Usamos argumentos nombrados
        _analisisColorimetria.value = AnalisisPrevio(
            titulo = "Cargando...",
            fecha = "...",
            esPlaceholder = true
        )
    }
    fun cargarDatos() {
        Log.d(TAG, "🔄 Recargando datos de usuario...")
        fetchUserData()
        iniciarEscuchaAnalisisEnTiempoReal()
    }
    override fun onCleared() {
        super.onCleared()
        listenerColorimetria?.remove()
    }
}