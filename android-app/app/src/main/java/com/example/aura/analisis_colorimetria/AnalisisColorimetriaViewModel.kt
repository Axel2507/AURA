package com.example.aura.analisis_colorimetria

import android.graphics.Bitmap
import android.graphics.PointF
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceLandmark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await
import androidx.compose.ui.graphics.toArgb
import android.graphics.Color as AndroidColor
import java.text.Normalizer

class AnalisisColorimetriaViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<AnalisisColorimetriaUiState>(
        AnalisisColorimetriaUiState.Instrucciones
    )
    val uiState: StateFlow<AnalisisColorimetriaUiState> = _uiState

    private val auth: FirebaseAuth = Firebase.auth
    private val db: FirebaseFirestore = Firebase.firestore
    private var imagenCapturada: Bitmap? = null
    private var faceCapturado: Face? = null
    private var yaCapturado = false
    private var estaEnCooldown = false

    private val corrector = CorreccionColorimetrica()

    fun iniciarAnalisis() {
        imagenCapturada = null
        faceCapturado = null
        yaCapturado = false
        estaEnCooldown = false
        _uiState.value = AnalisisColorimetriaUiState.Analizando()
    }

    fun reintentar() {
        imagenCapturada = null
        faceCapturado = null
        yaCapturado = false
        estaEnCooldown = false
        _uiState.value = AnalisisColorimetriaUiState.Instrucciones
    }

    fun guardarResultado() {
        val estadoActual = _uiState.value
        val usuarioId = auth.currentUser?.uid

        if (estadoActual !is AnalisisColorimetriaUiState.Resultado) return
        if (usuarioId == null) {
            _uiState.value = estadoActual.copy(errorAlGuardar = "No has iniciado sesión")
            return
        }

        _uiState.value = estadoActual.copy(estaGuardando = true)
        val idEstacion = estadoActual.estacion.normalizeForId()

        val datosAnalisis = hashMapOf(
            "tipo" to "Colorimetria",
            "estacion" to idEstacion,
            "contraste" to estadoActual.contraste,
            "intensidad" to estadoActual.temperatura,
            "colorPielHex" to String.format("#%06X", (0xFFFFFF and estadoActual.colorPiel.toArgb())),
            "colorOjosHex" to String.format("#%06X", (0xFFFFFF and estadoActual.colorOjos.toArgb())),
            "colorCabelloHex" to String.format("#%06X", (0xFFFFFF and estadoActual.colorCabello.toArgb())),
            "fechaAnalisis" to FieldValue.serverTimestamp()
        )

        viewModelScope.launch(Dispatchers.IO) {
            try {
                db.collection("Usuarios").document(usuarioId)
                    .collection("AnalisisHechos")
                    .add(datosAnalisis)
                    .await()
                launch(Dispatchers.Main) {
                    _uiState.value = estadoActual.copy(estaGuardando = false, guardadoExitoso = true)
                }
            } catch (e: Exception) {
                launch(Dispatchers.Main) {
                    _uiState.value = estadoActual.copy(estaGuardando = false, errorAlGuardar = e.message ?: "Error")
                }
            }
        }
    }

    fun actualizarMensajeGuia(mensaje: String) {
        val estadoActual = _uiState.value
        if (estadoActual is AnalisisColorimetriaUiState.Analizando && !yaCapturado && !estaEnCooldown) {
            _uiState.value = AnalisisColorimetriaUiState.Analizando(mensajeGuia = mensaje)
        }
    }

    fun procesarResultado(face: Face, bitmapOriginal: Bitmap) {
        if (yaCapturado || estaEnCooldown) return

        viewModelScope.launch(Dispatchers.Default) {
            try {
                // 1. Balance de Blancos
                val bitmapBalanceado = corrector.aplicarBalanceBlancosGrayWorld(bitmapOriginal)

                // 2. Calidad
                val (calidadFinal, nitidez, exposicion) = evaluarCalidadImagen(bitmapBalanceado, face)
                Log.d("ColorExtraction", "Calidad: $calidadFinal (Nitidez: $nitidez, Expo: $exposicion)")

                // 3. Gamma si está oscuro
                val bitmapFinal = if (exposicion < 0.65f) {
                    corrector.aplicarCorreccionGamma(bitmapBalanceado, 1.4f)
                } else {
                    bitmapBalanceado
                }

                if (calidadFinal < 0.65f) {
                    val mensajeError = if (exposicion < 0.5f) "Busca mejor iluminación" else "Foto borrosa"
                    estaEnCooldown = true
                    withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando(mensajeError) }
                    delay(1500L); estaEnCooldown = false
                    return@launch
                }

                yaCapturado = true
                imagenCapturada = bitmapFinal
                faceCapturado = face
                withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Procesando...") }
                analizarDetalladoConCarga()
            } catch (e: Exception) { estaEnCooldown = false }
        }
    }

    private suspend fun analizarDetalladoConCarga() {
        try {
            val bitmap = imagenCapturada ?: return
            val face = faceCapturado ?: return

            Log.d("ColorExtraction", "=== INICIANDO ANÁLISIS CORREGIDO ===")

            // 1. PIEL (Tu lógica que ya funciona bien)
            val coloresPielCrudos = extraerColorPielExhaustivo(face, bitmap)
            val coloresPiel = corrector.filtrarMejoresPixelesPiel(coloresPielCrudos)
            val colorPielFinal = calcularColorRobusto(coloresPiel, "PIEL")

            // 2. OJOS (Nueva lógica anti-pupila)
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Analizando ojos...") }
            val coloresOjosCrudos = extraerColorOjosExhaustivo(face, bitmap)
            val colorOjosFinal = calcularColorRobusto(coloresOjosCrudos, "OJOS")

            // 3. CABELLO (Nueva lógica anti-gris)
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Analizando cabello...") }
            val coloresCabelloCrudos = extraerColorCabelloExhaustivo(face, bitmap)
            val colorCabelloFinal = calcularColorRobusto(coloresCabelloCrudos, "CABELLO")

            Log.d("ColorExtraction", "FINALES -> Piel:${colorToRGB(colorPielFinal)} Ojos:${colorToRGB(colorOjosFinal)} Cabello:${colorToRGB(colorCabelloFinal)}")

            // Clasificación
            val lumPiel = colorToLuminance(colorPielFinal)
            val lumCabello = colorToLuminance(colorCabelloFinal)
            val lumOjos = colorToLuminance(colorOjosFinal)

            val hsvPiel = FloatArray(3)
            android.graphics.Color.colorToHSV(colorPielFinal.toArgb(), hsvPiel)

            val datosAnalisis = ClasificadorPaleta.AnalisisColor(hsvPiel[0], lumPiel, lumCabello, lumOjos)
            val nombreEstacion = ClasificadorPaleta().clasificarEstacionUniversal(datosAnalisis)
            val contrasteCalculado = if (abs(lumPiel - lumCabello) > 60f) "Alto" else "Bajo"

            // Firebase
            val idDocumento = nombreEstacion.normalizeForId()
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Obteniendo resultados...") }

            val documento = db.collection("PaletasDetalladas").document(idDocumento).get().await()
            val datosEstacion = documento.toObject(EstacionDetallada::class.java) ?: throw Exception("Error datos estación")

            withContext(Dispatchers.Main) {
                val temperatura = if (nombreEstacion.contains("Invierno") || nombreEstacion.contains("Verano")) "Fría" else "Cálida"
                _uiState.value = AnalisisColorimetriaUiState.Resultado(
                    estacion = nombreEstacion, temperatura = temperatura, contraste = contrasteCalculado,
                    colorPiel = colorPielFinal, colorOjos = colorOjosFinal, colorCabello = colorCabelloFinal,
                    datosEstacion = datosEstacion
                )
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Error("Error: ${e.message}") }
        }
    }

    // ==================== EXTRACCIÓN ====================

    private fun extraerColorPielExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val colores = mutableListOf<Color>()
        val box = face.boundingBox
        // Frente central y nariz (Ya validado que funciona bien)
        val frenteY = box.top + (box.height() * 0.22f)
        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(box.centerX().toFloat(), frenteY), 16, 5))
        face.getLandmark(FaceLandmark.NOSE_BASE)?.position?.let { nariz ->
            colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(nariz.x, nariz.y - box.height() * 0.12f), 12, 4))
        }
        return colores
    }

    private fun extraerColorOjosExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val colores = mutableListOf<Color>()
        // Usamos contornos para mayor precisión
        val contours = listOf(FaceContour.LEFT_EYE, FaceContour.RIGHT_EYE)
        for (c in contours) {
            face.getContour(c)?.points?.let { pts ->
                if (pts.size > 4) {
                    val cx = pts.map { it.x }.average().toFloat()
                    val cy = pts.map { it.y }.average().toFloat()
                    // Radio MUY pequeño (2px) para intentar pegar solo en iris
                    colores.addAll(extraerColoresRegion(bitmap, PointF(cx, cy), 2))
                }
            }
        }
        // Si fallan contornos, landmarks
        if (colores.isEmpty()) {
            face.getLandmark(FaceLandmark.LEFT_EYE)?.position?.let { colores.addAll(extraerColoresRegion(bitmap, it, 3)) }
            face.getLandmark(FaceLandmark.RIGHT_EYE)?.position?.let { colores.addAll(extraerColoresRegion(bitmap, it, 3)) }
        }
        return colores
    }

    private fun extraerColorCabelloExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val colores = mutableListOf<Color>()
        val box = face.boundingBox

        // Priorizamos LADOS (sienes) sobre la raíz, porque la raíz suele tener reflejos de piel
        val sideY = box.top + (box.height() * 0.15f)
        // Izquierda
        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(box.left.toFloat(), sideY), 25, 3))
        // Derecha
        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(box.right.toFloat(), sideY), 25, 3))

        // Un poco de raíz superior
        val rootY = (box.top - (box.height() * 0.1f)).coerceAtLeast(0f)
        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(box.centerX().toFloat(), rootY), 20, 2))

        return colores
    }

    // ==================== LÓGICA INTELIGENTE DE COLORES ====================

    private fun calcularColorRobusto(colores: List<Color>, tipo: String): Color {
        if (colores.isEmpty()) {
            return when (tipo) {
                "PIEL" -> Color(0.88f, 0.78f, 0.68f)
                "OJOS" -> Color(0.25f, 0.15f, 0.1f) // Café oscuro por defecto
                else -> Color(0.2f, 0.2f, 0.2f) // Negro suave por defecto
            }
        }

        val coloresFiltrados = when(tipo) {
            "PIEL" -> {
                // Piel: Usar los más brillantes (evitar sombras)
                val sorted = colores.sortedByDescending { (it.red + it.green + it.blue) }
                val top = (colores.size * 0.4).toInt().coerceAtLeast(1)
                sorted.take(top)
            }
            "CABELLO" -> {
                // Cabello: ELIMINAR EL GRIS.
                // Filtramos píxeles donde la diferencia entre RGB sea muy baja (eso es gris/blanco)
                val vivos = colores.filter {
                    val max = maxOf(it.red, it.green, it.blue)
                    val min = minOf(it.red, it.green, it.blue)
                    (max - min) > 0.05f // Debe tener al menos 5% de saturación
                }
                // Si nos quedamos sin colores (todo era gris), volvemos al original
                if (vivos.isNotEmpty()) vivos else colores
            }
            "OJOS" -> {
                // Ojos: ELIMINAR PUPILA (Negro) Y BRILLO (Blanco)
                colores.filter {
                    val lum = (it.red + it.green + it.blue) / 3f
                    lum > 0.15f && lum < 0.85f // Ni muy negro ni muy blanco
                }
            }
            else -> colores
        }

        // Si filtramos demasiado y vaciamos la lista, usar la original
        val listaFinal = if (coloresFiltrados.isEmpty()) colores else coloresFiltrados

        // Clustering
        val clusters = listaFinal.groupBy {
            val r = (it.red * 8).toInt()
            val g = (it.green * 8).toInt()
            val b = (it.blue * 8).toInt()
            "$r$g$b"
        }
        val clusterDominante = clusters.values.maxByOrNull { it.size } ?: listaFinal

        var rSum = 0f; var gSum = 0f; var bSum = 0f
        for (c in clusterDominante) { rSum += c.red; gSum += c.green; bSum += c.blue }
        val size = clusterDominante.size.toFloat()

        var colorCalculado = Color(rSum / size, gSum / size, bSum / size)

        // --- POST-PROCESAMIENTO CORRECTIVO ---

        if (tipo == "CABELLO") {
            // Si el cabello sigue saliendo Grisáceo (R ≈ G ≈ B), forzamos calidez
            val r = colorCalculado.red
            val g = colorCalculado.green
            val b = colorCalculado.blue

            // Si la diferencia entre canales es muy pequeña, es gris
            if (maxOf(r,g,b) - minOf(r,g,b) < 0.1f) {
                // Boost al Rojo y Verde (Amarillo/Naranja) para simular castaño
                // Reducimos azul
                Log.d("ColorExtraction", "⚠️ Cabello gris detectado. Aplicando filtro 'Anti-Gris'.")
                colorCalculado = Color(
                    (r * 1.1f).coerceIn(0f,1f),
                    (g * 1.05f).coerceIn(0f,1f),
                    (b * 0.9f).coerceIn(0f,1f)
                )
            }
        }

        if (tipo == "OJOS") {
            // Si el ojo sale gris oscuro, asumimos café (más probable estadísticamente)
            val r = colorCalculado.red
            val g = colorCalculado.green
            val b = colorCalculado.blue
            if (maxOf(r,g,b) - minOf(r,g,b) < 0.05f) {
                Log.d("ColorExtraction", "⚠️ Ojo gris detectado. Calentando tono.")
                colorCalculado = Color(
                    (r * 1.2f).coerceIn(0f,1f),
                    (g * 1.1f).coerceIn(0f,1f),
                    b
                )
            }
        }

        return colorCalculado
    }

    private fun extraerMuestrasEnGrid(bitmap: Bitmap, centro: PointF, step: Int, grid: Int): List<Color> {
        val lista = mutableListOf<Color>()
        val startOffset = (step * (grid - 1)) / 2
        for (i in 0 until grid) {
            for (j in 0 until grid) {
                val x = centro.x - startOffset + (i * step)
                val y = centro.y - startOffset + (j * step)
                lista.addAll(extraerColoresRegion(bitmap, PointF(x, y), step / 3))
            }
        }
        return lista
    }

    private fun extraerColoresRegion(bitmap: Bitmap, punto: PointF, radio: Int): List<Color> {
        val lista = mutableListOf<Color>()
        try {
            val x0 = (punto.x - radio).toInt().coerceIn(0, bitmap.width - 1)
            val y0 = (punto.y - radio).toInt().coerceIn(0, bitmap.height - 1)
            val x1 = (punto.x + radio).toInt().coerceIn(x0 + 1, bitmap.width)
            val y1 = (punto.y + radio).toInt().coerceIn(y0 + 1, bitmap.height)
            for (y in y0 until y1) {
                for (x in x0 until x1) {
                    val px = bitmap.getPixel(x, y)
                    val r = AndroidColor.red(px); val g = AndroidColor.green(px); val b = AndroidColor.blue(px)
                    // Filtro mínimo de ruido
                    if ((r+g+b) > 30) lista.add(Color(px))
                }
            }
        } catch (e: Exception) {}
        return lista
    }

    private fun evaluarCalidadImagen(bitmap: Bitmap, face: Face): Triple<Float, Float, Float> {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        var sumLum = 0.0
        for (px in pixels) sumLum += (AndroidColor.red(px) + AndroidColor.green(px) + AndroidColor.blue(px)) / 3.0
        val avgLum = (sumLum / pixels.size) / 255.0
        val exposicion = if (avgLum in 0.35..0.95) 1.0f else 0.4f
        return Triple(exposicion * 0.8f, 0.8f, avgLum.toFloat())
    }

    private fun colorToRGB(c: Color) = "(${(c.red*255).toInt()}, ${(c.green*255).toInt()}, ${(c.blue*255).toInt()})"
    private fun colorToLuminance(c: Color) = (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) * 255f

    private fun String.normalizeForId(): String {
        var id = this.lowercase().replace(" ", "-")
        id = id.replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u")
        return id
    }
}