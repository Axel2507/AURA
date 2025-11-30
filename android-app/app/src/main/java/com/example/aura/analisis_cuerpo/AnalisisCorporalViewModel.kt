package com.example.aura.analisis_cuerpo

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aura.analisis_cuerpo.logic.Proporciones
import com.example.aura.analisis_cuerpo.logic.CalcularTipoCuerpoUseCase
import com.example.aura.analisis_cuerpo.logica.InfoTipoCuerpo
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlin.text.replace
import kotlin.text.toFloatOrNull
import kotlin.text.trim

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

    // VARIABLE NUEVA: Aquí guardaremos los datos temporalmente hasta que el usuario decida guardar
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

    // PASO 1: Calcular SOLO calcula, NO guarda en base de datos todavía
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
                // Cálculo matemático
                val nombreTipoCuerpo = calcularTipo(p, cinturaCm)
                val infoCompleta = obtenerInfoCuerpoReal(nombreTipoCuerpo)

                // PREPARAMOS LOS DATOS PERO NO LOS ENVIAMOS AÚN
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

                // Solo mostramos el resultado
                _uiState.value = AnalisisUiState.Resultado(infoCompleta)

            } catch (e: Exception) {
                Log.e(TAG, "Error en el cálculo", e)
                _uiState.value = AnalisisUiState.Error("Ocurrió un error: ${e.message}")
            }
        }
    }

    // PASO 2: Función NUEVA para guardar cuando se presiona el botón
    fun onGuardar(onSuccess: () -> Unit) {
        val datos = datosPendientesDeGuardar
        val uid = auth.currentUser?.uid

        if (datos == null || uid == null) {
            Log.e(TAG, "No hay datos para guardar o usuario no logueado")
            onSuccess() // Salimos de todas formas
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

                // Avisamos a la UI que ya terminó para navegar atrás
                launch(Dispatchers.Main) { onSuccess() }

            } catch (e: Exception) {
                Log.e(TAG, "❌ Error guardando (Permisos o Red)", e)
                // Opcional: Mostrar error en UI, pero por ahora salimos
                launch(Dispatchers.Main) { onSuccess() }
            }
        }
    }

    fun onReiniciar() {
        proporcionesInternas = null
        datosPendientesDeGuardar = null
        _uiState.value = AnalisisUiState.Instrucciones
    }

    // ... (Tu función obtenerInfoCuerpoReal sigue aquí abajo igual) ...
    private fun obtenerInfoCuerpoReal(tipo: String): InfoTipoCuerpo {
        // ... copia el contenido de la función que te di antes ...
        // Para resumir aquí, usa el mismo 'when' que te pasé en la respuesta anterior
        return when (tipo) {
            "Triangulo Invertido" -> InfoTipoCuerpo("Triángulo Invertido", "Descripción...", listOf("Tip 1"))
            else -> InfoTipoCuerpo(tipo, "Descripción...", listOf("Tip 1"))
        }
    }
}