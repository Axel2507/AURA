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

data class UserData(
    val nombre: String = "Usuario",
    val apellidos: String = "",
    val correo: String = ""
)

data class AnalisisPrevio(
    val titulo: String,
    val subtitulo: String = "Colorimetría", // Este valor por defecto se sobreescribe
    val fecha: String,
    val esPlaceholder: Boolean = false
)

class HomeViewModel : ViewModel() {
    private val TAG = "HomeViewModel_AURA"
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()

    // --- ESTADO DE USUARIO ---
    private val _userData = MutableStateFlow(UserData())
    val userData = _userData.asStateFlow()

    // --- ESTADO DE COLORIMETRÍA ---
    private var listenerColorimetria: ListenerRegistration? = null
    private val _analisisColorimetria = MutableStateFlow(
        AnalisisPrevio(titulo = "Cargando...", subtitulo = "Colorimetría", fecha = "...", esPlaceholder = true)
    )
    val analisisColorimetria = _analisisColorimetria.asStateFlow()

    // --- NUEVO: ESTADO DE CORPORAL ---
    private var listenerCorporal: ListenerRegistration? = null
    private val _analisisCorporal = MutableStateFlow(
        AnalisisPrevio(titulo = "Cargando...", subtitulo = "Cuerpo", fecha = "...", esPlaceholder = true)
    )
    val analisisCorporal = _analisisCorporal.asStateFlow()

    init {
        fetchUserData()
        iniciarEscuchaColorimetria()
        iniciarEscuchaCorporal() // <--- Iniciamos la nueva escucha
    }

    private fun fetchUserData() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            _userData.value = UserData(nombre = "Invitado")
            return
        }

        viewModelScope.launch {
            try {
                // Nota: Asegúrate que tu colección de usuarios se llame igual en todos lados ("Usuarios" o "users")
                // Aquí mantengo "Usuarios" como lo tenías en tu código original
                val doc = db.collection("Usuarios").document(uid).get().await()
                val user = doc.toObject(UserData::class.java)
                _userData.value = user ?: UserData(nombre = "Usuario")
            } catch (e: Exception) {
                _userData.value = UserData(nombre = "Usuario")
                Log.e(TAG, "fetchUserData: Error: ${e.message}")
            }
        }
    }

    // --- ESCUCHA DE COLORIMETRÍA (Tu código original mantenido) ---
    private fun iniciarEscuchaColorimetria() {
        val uid = auth.currentUser?.uid ?: return

        listenerColorimetria?.remove()

        val query = db.collection("Usuarios").document(uid)
            .collection("AnalisisHechos")
            .whereIn("tipo", listOf("Colorimetria", "colorimetria"))
            .orderBy("fechaAnalisis", Query.Direction.DESCENDING)
            .limit(1)

        listenerColorimetria = query.addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener

            if (snapshot != null && !snapshot.isEmpty) {
                val doc = snapshot.documents.first()
                val estacionRaw = doc.getString("estacion") ?: "Resultado"
                val tituloFormateado = estacionRaw.replace("-", " ")
                val timestamp = doc.getTimestamp("fechaAnalisis")
                val fechaFormateada = formatearFecha(timestamp)

                _analisisColorimetria.value = AnalisisPrevio(
                    titulo = tituloFormateado,
                    subtitulo = "Colorimetría",
                    fecha = fechaFormateada,
                    esPlaceholder = false
                )
            } else {
                _analisisColorimetria.value = AnalisisPrevio(
                    titulo = "Realizar Análisis",
                    subtitulo = "Colorimetría",
                    fecha = "Descubre tu paleta",
                    esPlaceholder = true
                )
            }
        }
    }

    // --- NUEVO: ESCUCHA DE CORPORAL (Conectado a lo que hicimos antes) ---
    private fun iniciarEscuchaCorporal() {
        val uid = auth.currentUser?.uid ?: return

        listenerCorporal?.remove()

        // ⚠️ OJO AQUÍ: Estamos leyendo de donde guardamos en el paso anterior.
        // En el ViewModel de Corporal usamos: collection("users")...collection("historial_analisis")
        val query = db.collection("Usuarios").document(uid)
            .collection("AnalisisHechos")
            .whereEqualTo("tipo", "Corporal") // Filtramos solo los de cuerpo
            .orderBy("fechaAnalisis", Query.Direction.DESCENDING) // Ordenamos por fecha
            .limit(1)

        listenerCorporal = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                // AQUÍ TE SALDRÁ EL LINK PARA CREAR EL ÍNDICE EN LOGCAT
                Log.e(TAG, "Error escucha corporal: ${error.message}")
                return@addSnapshotListener
            }

            if (snapshot != null && !snapshot.isEmpty) {
                val doc = snapshot.documents.first()
                val resultado = doc.getString("resultado") ?: "Completado"
                val timestamp = doc.getTimestamp("fechaAnalisis")
                val fechaFormateada = formatearFecha(timestamp)

                _analisisCorporal.value = AnalisisPrevio(
                    titulo = resultado, // Ej: "Triángulo Invertido"
                    subtitulo = "Tipo de Cuerpo",
                    fecha = fechaFormateada,
                    esPlaceholder = false
                )
            } else {
                _analisisCorporal.value = AnalisisPrevio(
                    titulo = "Realizar Análisis",
                    subtitulo = "Tipo de Cuerpo",
                    fecha = "Conoce tu silueta",
                    esPlaceholder = true
                )
            }
        }
    }

    // Función auxiliar para no repetir código de fechas
    private fun formatearFecha(timestamp: com.google.firebase.Timestamp?): String {
        return if (timestamp != null) {
            val sdf = SimpleDateFormat("d 'de' MMMM", Locale("es", "ES"))
            sdf.format(timestamp.toDate())
        } else {
            "Reciente"
        }
    }

    fun limpiarDatos() {
        listenerColorimetria?.remove()
        listenerCorporal?.remove() // Limpiamos también el nuevo listener
        _userData.value = UserData()

        _analisisColorimetria.value = AnalisisPrevio("Cargando...", "Colorimetría", "...", true)
        _analisisCorporal.value = AnalisisPrevio("Cargando...", "Cuerpo", "...", true)
    }

    fun cargarDatos() {
        fetchUserData()
        iniciarEscuchaColorimetria()
        iniciarEscuchaCorporal()
    }

    override fun onCleared() {
        super.onCleared()
        listenerColorimetria?.remove()
        listenerCorporal?.remove()
    }
}