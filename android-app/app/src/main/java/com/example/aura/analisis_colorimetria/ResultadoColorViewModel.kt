package com.example.aura.analisis_colorimetria


import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

// Estado de la UI para esta pantalla
sealed class ResultadoColorUiState {
    object Loading : ResultadoColorUiState()
    // ¡Tendrá toda la info que 'PantallaResultado' necesita!
    data class Success(
        val estacion: String,
        val temperatura: String,
        val contraste: String,
        val colorPiel: Color,
        val colorOjos: Color,
        val colorCabello: Color,
        val datosEstacion: EstacionDetallada
    ) : ResultadoColorUiState()
    data class Error(val message: String) : ResultadoColorUiState()
}

class ResultadoColorViewModel : ViewModel() {

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val uid: String = auth.currentUser!!.uid
    private val TAG = "ResultadoColorVM_AURA"

    private val _uiState = MutableStateFlow<ResultadoColorUiState>(ResultadoColorUiState.Loading)
    val uiState = _uiState.asStateFlow()

    init {
        Log.d(TAG, "Iniciando ViewModel.")
        Log.d(TAG, "Buscando con UID: $uid")
        Log.d(TAG, "Modo: Buscando ÚLTIMO análisis de colorimetría.") // Log actualizado
        fetchLatestColorimetryAnalisis() // Nombre de función actualizado
    }

    private fun fetchLatestColorimetryAnalisis() {
        viewModelScope.launch {
            try {
                // TAREA 1: Buscar el ÚLTIMO análisis (la consulta del HomeViewModel)
                val query = db.collection("Usuarios").document(uid)
                    .collection("AnalisisHechos")
                    .whereIn("tipo", listOf("Colorimetria", "colorimetria"))
                    .orderBy("fechaAnalisis", Query.Direction.DESCENDING) // Ordena por el Timestamp
                    .limit(1)
                val snapshot = query.get().await()

                if (snapshot.isEmpty) {
                    Log.e(TAG, "¡No se encontró ningún análisis de 'Colorimetria'!")
                    _uiState.value = ResultadoColorUiState.Error("No se encontró el historial de análisis.")
                    return@launch
                }
                val analisisDoc = snapshot.documents.first()
                Log.d(TAG, "¡Documento encontrado! ID: ${analisisDoc.id}. Extrayendo datos...")

                // TAREA 2: Extraer los datos (igual que en tu código original)
                val estacion = analisisDoc.getString("estacion") ?: throw Exception("Documento no tiene 'estacion'")
                val colorPielHex = analisisDoc.getString("colorPielHex") ?: "#FFFFFF"
                val colorOjosHex = analisisDoc.getString("colorOjosHex") ?: "#FFFFFF"
                val colorCabelloHex = analisisDoc.getString("colorCabelloHex") ?: "#FFFFFF"
                val contraste = analisisDoc.getString("contraste") ?: "N/A"
                val temperatura = analisisDoc.getString("intensidad") ?: "N/A"

                // --- CAMBIO 3: Corregir la colección de paletas ---
                // Tu 'AnalisisColorimetriaViewModel' guarda en "PaletasDetalladas"
                // Este ViewModel debe LEER de "PaletasDetalladas", no de "Colorimetria"
                Log.d(TAG, "Buscando detalles de la estación '$estacion' en 'PaletasDetalladas'...")
                val estacionDoc = db.collection("PaletasDetalladas").document(estacion).get().await()

                val datosEstacion = estacionDoc.toObject(EstacionDetallada::class.java)

                if (datosEstacion == null) {
                    Log.e(TAG, "No se encontraron los detalles para la estación '$estacion' en 'PaletasDetalladas'.")
                    _uiState.value = ResultadoColorUiState.Error("No se encontraron los detalles para la estación '$estacion'.")
                    return@launch
                }

                // TAREA 4: ¡Éxito! Combinar todo en el estado de Resultado
                _uiState.value = ResultadoColorUiState.Success(
                    estacion = estacion,
                    temperatura = temperatura,
                    contraste = contraste,
                    colorPiel = Color.fromHex(colorPielHex),
                    colorOjos = Color.fromHex(colorOjosHex),
                    colorCabello = Color.fromHex(colorCabelloHex),
                    datosEstacion = datosEstacion
                )
                Log.d(TAG, "Carga exitosa para $estacion")
                Log.d("ResultadoColorVM", "Carga exitosa para $estacion")

            } catch (e: Exception) {
                Log.e("ResultadoColorVM", "Error al buscar: ${e.message}")
                _uiState.value = ResultadoColorUiState.Error(e.message ?: "Error desconocido")
            }
        }
    }
}