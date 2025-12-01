package com.example.aura.analisis_cuerpo

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aura.analisis_cuerpo.logic.Proporciones
import com.example.aura.analisis_cuerpo.logic.CalcularTipoCuerpoUseCase
import com.example.aura.analisis_cuerpo.logic.InfoTipoCuerpo
import com.example.aura.analisis_cuerpo.logic.obtenerInfoCuerpo
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class AnalisisCorporalViewModel : ViewModel() {

    companion object {
        private const val TAG = "AnalisisVM"
    }

    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
    private val calcularTipo = CalcularTipoCuerpoUseCase()

    private val _uiState = MutableStateFlow<AnalisisUiState>(AnalisisUiState.Instrucciones)
    val uiState: StateFlow<AnalisisUiState> = _uiState.asStateFlow()

    private var proporcionesInternas: Proporciones? = null

    // Datos del análisis listo para guardar
    private var datosPendientesDeGuardar: HashMap<String, Any>? = null

    fun onIniciar() {
        proporcionesInternas = null
        datosPendientesDeGuardar = null
        _uiState.value = AnalisisUiState.Analizando
    }

    fun onFotoCapturada(bmp: Bitmap) {
        _uiState.value = AnalisisUiState.Cintura(foto = bmp)
    }

    fun onMedidasDetectadas(p: Proporciones) {
        proporcionesInternas = p
    }

    fun onCalcular(valorCintura: String) {
        val entrada = valorCintura.trim().replace(',', '.')
        val cinturaCm = entrada.toFloatOrNull()

        if (cinturaCm == null || cinturaCm <= 0f) {
            _uiState.value = AnalisisUiState.Error("Ingresa una medida válida.")
            return
        }

        val p = proporcionesInternas
        if (p == null) {
            _uiState.value = AnalisisUiState.Error("Aún no se obtuvo la pose 3D.")
            return
        }

        _uiState.value = AnalisisUiState.Loading

        viewModelScope.launch(Dispatchers.IO) {
            try {
                // 1) Cálculo matemático del tipo de cuerpo
                val nombreTipoCuerpo = calcularTipo(p, cinturaCm)

                // 2) Obtener toda la info desde Firestore (con fallback local)
                val infoCompleta = obtenerInfoTipoCuerpoDesdeFirebase(nombreTipoCuerpo)

                // 3) Preparar datos para AnalisisHechos
                datosPendientesDeGuardar = hashMapOf(
                    "tipo" to "Corporal",
                    "resultado" to infoCompleta.titulo,
                    "resultado_tecnico" to nombreTipoCuerpo,
                    "fechaAnalisis" to FieldValue.serverTimestamp(),
                    "detalles" to hashMapOf(
                        "cintura_cm" to cinturaCm,
                        "ancho_hombros" to p.hombros,
                        "ancho_cadera" to p.cadera,
                        "ratio_cuerpo" to (p.hombros / p.cadera)
                    )
                )

                // 4) Mostrar resultado
                _uiState.value = AnalisisUiState.Resultado(infoCompleta)

            } catch (e: Exception) {
                Log.e(TAG, "Error en el cálculo o carga de datos", e)
                _uiState.value = AnalisisUiState.Error("Ocurrió un error: ${e.message}")
            }
        }
    }

    fun onGuardar(onSuccess: () -> Unit) {
        val datos = datosPendientesDeGuardar
        val uid = auth.currentUser?.uid

        if (datos == null || uid == null) {
            Log.e(TAG, "No hay datos para guardar o usuario no logueado")
            onSuccess()
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.collection("Usuarios")
                    .document(uid)
                    .collection("AnalisisHechos")
                    .add(datos)
                    .await()

                Log.d(TAG, "✅ Guardado exitoso manual")
                launch(Dispatchers.Main) { onSuccess() }

            } catch (e: Exception) {
                Log.e(TAG, "❌ Error guardando (Permisos o Red)", e)
                launch(Dispatchers.Main) { onSuccess() }
            }
        }
    }

    fun onReiniciar() {
        proporcionesInternas = null
        datosPendientesDeGuardar = null
        _uiState.value = AnalisisUiState.Instrucciones
    }

    // ---------- LECTURA COMPLETA DESDE FIRESTORE ----------

    private fun mapearTipoAFirestoreId(tipo: String): String {
        return when (tipo) {
            "Triangulo Invertido", "Triángulo Invertido" -> "triangulo-invertido"
            "Triangulo", "Triángulo", "Triángulo (Pera)", "Triangulo (Pera)" -> "triangulo-pera"
            "Reloj de Arena", "Reloj de arena" -> "reloj-de-arena"
            "Rectangulo", "Rectángulo" -> "rectangulo"
            "Ovalo", "Óvalo", "Circulo", "Círculo" -> "circulo"
            else -> tipo.lowercase().replace(" ", "-")
        }
    }

    private suspend fun obtenerInfoTipoCuerpoDesdeFirebase(tipo: String): InfoTipoCuerpo {
        val docId = mapearTipoAFirestoreId(tipo)

        return try {
            val snapshot = db.collection("TiposDeCuerpo")
                .document(docId)
                .get()
                .await()

            if (snapshot.exists()) {
                val titulo = snapshot.getString("nombre") ?: tipo
                val descripcion = snapshot.getString("descripcion") ?: ""
                val objetivo = snapshot.getString("objetivo") ?: ""

                val prendasClaveAny = snapshot.get("prendasClave") as? List<*>
                val prendasClave = prendasClaveAny
                    ?.mapNotNull { it as? String }
                    ?: emptyList()

                val evitarAny = snapshot.get("evitar") as? List<*>
                val evitar = evitarAny
                    ?.mapNotNull { it as? String }
                    ?: emptyList()

                InfoTipoCuerpo(
                    titulo = titulo,
                    descripcion = descripcion,
                    recomendaciones = prendasClave,
                    evitar = evitar,
                    objetivo = objetivo
                )
            } else {
                Log.w(TAG, "No existe doc para tipo $tipo, uso fallback local")
                obtenerInfoCuerpo(tipo)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo tipo de cuerpo $tipo desde Firestore", e)
            obtenerInfoCuerpo(tipo)
        }
    }
}
