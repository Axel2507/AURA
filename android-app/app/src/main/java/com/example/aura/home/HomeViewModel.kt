package com.example.aura.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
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

    private val _analisisColorimetria = MutableStateFlow(
        AnalisisPrevio(titulo = "Cargando...", fecha = "...", esPlaceholder = true)
    )
    val analisisColorimetria = _analisisColorimetria.asStateFlow()

    init {
        fetchUserData()
        fetchLatestColorimetryAnalisis()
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

    private fun fetchLatestColorimetryAnalisis() {
        val uid = auth.currentUser?.uid

        // ✅ CAMBIO 2: Si no hay usuario, no continuar
        if (uid == null) {
            Log.e(TAG, "fetchLatestColorimetryAnalisis: UID es nulo. Abortando.")
            _analisisColorimetria.value = AnalisisPrevio(
                titulo = "Realizar Análisis",
                fecha = "Inicia sesión para continuar",
                esPlaceholder = true
            )
            return
        }

        Log.d(TAG, "fetchLatestColorimetryAnalisis: Iniciando consulta para UID: $uid")

        viewModelScope.launch {
            try {
                val query = db.collection("Usuarios").document(uid)
                    .collection("AnalisisHechos")
                    .whereIn("tipo", listOf("Colorimetria", "colorimetria"))
                    .orderBy("fechaAnalisis", Query.Direction.DESCENDING)
                    .limit(1)

                val snapshot = query.get().await()
                Log.d(TAG, "fetchLatestColorimetryAnalisis: Documentos encontrados: ${snapshot.size()}")

                if (!snapshot.isEmpty) {
                    val doc = snapshot.documents.first()
                    val estacion = doc.getString("estacion") ?: "Resultado Guardado"
                    val timestamp = doc.getTimestamp("fechaAnalisis")
                    val fechaFormateada = if (timestamp != null) {
                        val sdf = SimpleDateFormat("d 'de' MMMM 'de' yyyy", Locale("es", "ES"))
                        sdf.format(timestamp.toDate())
                    } else {
                        "Fecha desconocida"
                    }
                    Log.d(TAG, "Documento encontrado! Estacion: $estacion, Fecha: $fechaFormateada")

                    _analisisColorimetria.value = AnalisisPrevio(
                        titulo = estacion,
                        fecha = fechaFormateada,
                        esPlaceholder = false
                    )
                } else {
                    Log.w(TAG, "No se encontró ningún análisis de 'Colorimetria'.")
                    _analisisColorimetria.value = AnalisisPrevio(
                        titulo = "Realizar Análisis",
                        fecha = "Descubre tu paleta ideal",
                        esPlaceholder = true
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "fetchLatestColorimetryAnalisis: ERROR: ${e.message}")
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
        _userData.value = UserData() // Resetea a usuario vacío
        _analisisColorimetria.value = AnalisisPrevio(
            titulo = "Cargando...",
            fecha = "...",
            esPlaceholder = true
        )
    }
    fun cargarDatos() {
        Log.d(TAG, "🔄 Recargando datos de usuario...")
        fetchUserData()
        fetchLatestColorimetryAnalisis()
    }
}