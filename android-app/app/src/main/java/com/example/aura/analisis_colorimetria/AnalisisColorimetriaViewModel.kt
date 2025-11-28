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

// Enum único para el semáforo
enum class EstadoCalidad { OPTIMA, MUY_OSCURA, MUY_BRILLANTE }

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
                // PASO A: Verificar Luz (Esto está perfecto, mantenlo)
                val calidadLuz = verificarLuz(bitmapOriginal)

                if (calidadLuz != EstadoCalidad.OPTIMA) {
                    val mensaje = when(calidadLuz) {
                        EstadoCalidad.MUY_OSCURA -> "⚠️ Muy oscuro. Busca luz natural."
                        EstadoCalidad.MUY_BRILLANTE -> "⚠️ Mucho brillo. Evita sol directo."
                        else -> "Ajustando..."
                    }
                    activarCooldown(mensaje)
                    return@launch
                }

                // PASO B: Análisis de Nitidez (Usamos el original, sin filtros)
                val (calidadFoco, nitidez, exposicion) = evaluarCalidadImagen(bitmapOriginal, face)

                if (calidadFoco < 0.60f) {
                    activarCooldown("📷 Enfoca mejor el rostro")
                    return@launch
                }

                // --- CAMBIO IMPORTANTE ---
                // Eliminamos 'aplicarBalanceBlancosGrayWorld' y 'Gamma' temporalmente.
                // Para colorimetría, confiamos en el balance de blancos automático
                // que ya hizo la cámara del celular al capturar.

                val bitmapFinal = bitmapOriginal // Usamos la imagen pura

                // PASO E: Procesamiento Exitoso
                yaCapturado = true
                imagenCapturada = bitmapFinal
                faceCapturado = face

                withContext(Dispatchers.Main) {
                    _uiState.value = AnalisisColorimetriaUiState.Analizando("✅ Foto válida. Analizando...")
                }

                // Ahora sí, el análisis leerá los colores reales del usuario
                analizarDetalladoConCarga()

            } catch (e: Exception) {
                e.printStackTrace()
                estaEnCooldown = false
            }
        }
    }

    private suspend fun analizarDetalladoConCarga() {
        try {
            val bitmap = imagenCapturada ?: return
            val face = faceCapturado ?: return

            Log.d("ColorExtraction", "=== INICIANDO ANÁLISIS ===")

            // 1. PIEL
            val coloresPielCrudos = extraerColorPielExhaustivo(face, bitmap)
            val coloresPiel = corrector.filtrarMejoresPixelesPiel(coloresPielCrudos)
            val colorPielFinal = calcularColorRobusto(coloresPiel, "PIEL")

            // 2. OJOS
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Analizando ojos...") }
            val coloresOjosCrudos = extraerColorOjosExhaustivo(face, bitmap)
            val colorOjosFinal = calcularColorRobusto(coloresOjosCrudos, "OJOS")

            // 3. CABELLO (EXTRACCIÓN PURA, SIN MAQUILLAJE)
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Analizando cabello...") }
            val coloresCabelloCrudos = extraerColorCabelloExhaustivo(face, bitmap)
            val colorCabelloFinal = calcularColorRobusto(coloresCabelloCrudos, "CABELLO")

            Log.d("ColorExtraction", "FINALES -> Piel:${colorToRGB(colorPielFinal)} Ojos:${colorToRGB(colorOjosFinal)} Cabello:${colorToRGB(colorCabelloFinal)}")

            // Clasificación
            val lumPiel = colorToLuminance(colorPielFinal)
            val lumCabello = colorToLuminance(colorCabelloFinal)
            val lumOjos = colorToLuminance(colorOjosFinal)

            val maxLum = maxOf(lumPiel, lumCabello, lumOjos) + 1f
            Log.d("AURA_DEBUG", "--- VERIFICACIÓN PRE-CLASIFICADOR ---")
            Log.d("AURA_DEBUG", "Luminancia Piel Relativa: ${lumPiel/maxLum}")
            Log.d("AURA_DEBUG", "Luminancia Pelo Relativa: ${lumCabello/maxLum}")
            Log.d("AURA_DEBUG", "Diferencia Piel-Pelo: ${lumPiel - lumCabello}")

            val hsvPiel = FloatArray(3)
            android.graphics.Color.colorToHSV(colorPielFinal.toArgb(), hsvPiel)

            val datosAnalisis = ClasificadorPaleta.AnalisisColor(hsvPiel[0], lumPiel, lumCabello, lumOjos)

            // Llamada al clasificador
            val nombreEstacion = ClasificadorPaleta().clasificarEstacionUniversal(datosAnalisis)

            // Cálculo de contraste para mostrar en UI (solo informativo)
            val contrasteCalculado = if ( abs(lumPiel - lumCabello) > 60f) "Alto" else "Bajo"

            // Firebase
            val idDocumento = nombreEstacion.normalizeForId()
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Obteniendo resultados...") }

            val documento = db.collection("PaletasDetalladas").document(idDocumento).get().await()
            val datosEstacion = documento.toObject(EstacionDetallada::class.java) ?: throw Exception("Error datos estación")

            withContext(Dispatchers.Main) {
                val temperatura = if (nombreEstacion.contains("Invierno") || nombreEstacion.contains("Verano")) "Fría" else "Cálida"
                _uiState.value = AnalisisColorimetriaUiState.Resultado(
                    estacion = nombreEstacion,
                    temperatura = temperatura,
                    contraste = contrasteCalculado,
                    colorPiel = colorPielFinal,
                    colorOjos = colorOjosFinal,
                    colorCabello = colorCabelloFinal, // SE ENVÍA EL COLOR REAL (Sea negro o blanco)
                    datosEstacion = datosEstacion
                )
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Error("Error: ${e.message}") }
        }
    }

    // ==================== EXTRACCIÓN Y UTILIDADES ====================

    private fun extraerColorPielExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val coloresPiel  = mutableListOf<Color>()
        fun extraerDePunto(landmarkId: Int) {
            val landmark = face.getLandmark(landmarkId) ?: return
            val point = landmark.position
            val radio = 15
            val startX = (point.x - radio).toInt().coerceIn(0, bitmap.width - 1)
            val endX = (point.x + radio).toInt().coerceIn(0, bitmap.width - 1)
            val startY = (point.y - radio).toInt().coerceIn(0, bitmap.height - 1)
            val endY = (point.y + radio).toInt().coerceIn(0, bitmap.height - 1)

            for (x in startX..endX) {
                for (y in startY..endY) {
                    val pixel = bitmap.getPixel(x, y)
                    val r = android.graphics.Color.red(pixel)
                    val g = android.graphics.Color.green(pixel)
                    val b = android.graphics.Color.blue(pixel)
                    val hsv = FloatArray(3)
                    android.graphics.Color.RGBToHSV(r, g, b, hsv)
                    if (hsv[2] in 0.25f..0.95f && hsv[1] > 0.15f) {
                        coloresPiel.add(Color(r / 255f, g / 255f, b / 255f))
                    }
                }
            }
        }

        val cheekLeft = face.getLandmark(FaceLandmark.LEFT_CHEEK)
        val cheekRight = face.getLandmark(FaceLandmark.RIGHT_CHEEK)

        if (cheekLeft != null && cheekRight != null) {
            extraerDePunto(FaceLandmark.LEFT_CHEEK)
            extraerDePunto(FaceLandmark.RIGHT_CHEEK)
        } else {
            val bounds = face.boundingBox
            // Fallback lógica simple si no hay landmarks (raro en performance mode accurate)
        }
        return coloresPiel
    }

    private fun extraerColorOjosExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val coloresOjos = mutableListOf<Color>()
        fun procesarOjo(contourId: Int) {
            val contour = face.getContour(contourId) ?: return
            val points = contour.points
            if (points.isEmpty()) return

            val minX = points.minOf { it.x }; val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }; val maxY = points.maxOf { it.y }
            val centroX = (minX + maxX) / 2
            val centroY = (minY + maxY) / 2
            val anchoOjo = maxX - minX; val altoOjo = maxY - minY

            // Solo iris (20% central)
            val radioMuestreo = (minOf(anchoOjo, altoOjo) * 0.2f).toInt().coerceAtLeast(2)
            val inicioX = (centroX - radioMuestreo).toInt().coerceIn(0, bitmap.width - 1)
            val finX = (centroX + radioMuestreo).toInt().coerceIn(0, bitmap.width - 1)
            val inicioY = (centroY - radioMuestreo).toInt().coerceIn(0, bitmap.height - 1)
            val finY = (centroY + radioMuestreo).toInt().coerceIn(0, bitmap.height - 1)

            for (x in inicioX..finX) {
                for (y in inicioY..finY) {
                    val pixel = bitmap.getPixel(x, y)
                    val r = android.graphics.Color.red(pixel)
                    val g = android.graphics.Color.green(pixel)
                    val b = android.graphics.Color.blue(pixel)
                    val esReflejo = r > 230 && g > 230 && b > 230
                    if (!esReflejo) {
                        coloresOjos.add(Color(r / 255f, g / 255f, b / 255f))
                    }
                }
            }
        }
        procesarOjo(FaceContour.LEFT_EYE)
        procesarOjo(FaceContour.RIGHT_EYE)
        return coloresOjos
    }

    private fun extraerColorCabelloExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val colores = mutableListOf<Color>()
        val box = face.boundingBox

        // CÁLCULO DE COORDENADAS SEGUROS (Para no tocar la pared)

        // 1. LATERALES (Sienes):
        // En lugar de usar el borde exacto (box.left), nos metemos un 15% hacia adentro
        // para asegurar que tocamos pelo y no el fondo.
        val margenSeguridadX = box.width() * 0.15f
        val sideY = box.top + (box.height() * 0.20f) // Bajamos al 20% de la altura (zona sienes)

        val xIzquierda = box.left + margenSeguridadX
        val xDerecha = box.right - margenSeguridadX

        // Tomamos muestras izquierda y derecha
        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(xIzquierda, sideY), 20, 2))
        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(xDerecha, sideY), 20, 2))

        // 2. RAÍZ / ARRIBA:
        // CAMBIO CRÍTICO: Antes tenías (box.top - 0.1f). Eso subía a la pared.
        // AHORA: Usamos (box.top). El boundingBox de MLKit suele cortar justo en la frente alta.
        // Bajamos un 2% extra para asegurar tocar raíz de pelo.
        val rootY = box.top + (box.height() * 0.02f)

        colores.addAll(extraerMuestrasEnGrid(bitmap, PointF(box.centerX().toFloat(), rootY), 20, 3))

        return colores
    }

    // ==================== LÓGICA DE COLORES ====================

    private fun calcularColorRobusto(colores: List<Color>, tipo: String): Color {
        if (colores.isEmpty()) return Color.Gray
        val coloresValidos = when (tipo) {
            "PIEL" -> colores
            "CABELLO" -> colores.sortedBy { (it.red + it.green + it.blue) }.dropLast((colores.size * 0.3).toInt())
            "OJOS" -> colores
            else -> colores
        }
        if (coloresValidos.isEmpty()) return colores.firstOrNull() ?: Color.Gray

        val bins = HashMap<String, MutableList<Color>>()
        val precision = 0.05f
        for (c in coloresValidos) {
            val rKey = (c.red / precision).toInt()
            val gKey = (c.green / precision).toInt()
            val bKey = (c.blue / precision).toInt()
            val key = "$rKey-$gKey-$bKey"
            if (!bins.containsKey(key)) bins[key] = mutableListOf()
            bins[key]?.add(c)
        }

        val clusterGanador = bins.values.maxByOrNull { it.size } ?: coloresValidos
        var rSum = 0f; var gSum = 0f; var bSum = 0f
        for (c in clusterGanador) { rSum += c.red; gSum += c.green; bSum += c.blue }
        val count = clusterGanador.size.toFloat()
        val colorBase = Color(rSum / count, gSum / count, bSum / count)

        return if (tipo == "PIEL") boostSaturacion(colorBase, 1.1f)
        else if (tipo == "CABELLO") boostOscuridad(colorBase, 0.9f)
        else colorBase
    }

    private fun boostSaturacion(c: Color, factor: Float): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt(), hsv)
        hsv[1] = (hsv[1] * factor).coerceIn(0f, 1f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun boostOscuridad(c: Color, factor: Float): Color {
        return Color((c.red * factor).coerceIn(0f, 1f), (c.green * factor).coerceIn(0f, 1f), (c.blue * factor).coerceIn(0f, 1f))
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
                    if ((r+g+b) > 30) lista.add(Color(px))
                }
            }
        } catch (e: Exception) {}
        return lista
    }

    private fun colorToRGB(c: Color) = "(${(c.red*255).toInt()}, ${(c.green*255).toInt()}, ${(c.blue*255).toInt()})"
    private fun colorToLuminance(c: Color) = (0.299f * c.red + 0.587f * c.green + 0.114f * c.blue) * 255f

    private fun String.normalizeForId(): String {
        var id = this.lowercase().replace(" ", "-")
        id = id.replace("á", "a").replace("é", "e").replace("í", "i").replace("ó", "o").replace("ú", "u")
        return id
    }

    // --- SEMÁFORO OPTIMIZADO Y ÚNICO ---
    private fun verificarLuz(bitmap: Bitmap): EstadoCalidad {
        var sumLum = 0L
        var count = 0
        val step = 10
        val centerX = bitmap.width / 2
        val centerY = bitmap.height / 2
        val r = (bitmap.width.coerceAtMost(bitmap.height) * 0.2).toInt()

        val startX = (centerX - r).coerceAtLeast(0)
        val endX = (centerX + r).coerceAtMost(bitmap.width - 1)
        val startY = (centerY - r).coerceAtLeast(0)
        val endY = (centerY + r).coerceAtMost(bitmap.height - 1)

        for (x in startX..endX step step) {
            for (y in startY..endY step step) {
                val px = bitmap.getPixel(x, y)
                val red = (px shr 16) and 0xFF
                val green = (px shr 8) and 0xFF
                val blue = px and 0xFF
                val lum = (red + green + blue) / 3
                sumLum += lum
                count++
            }
        }

        val avg = if (count > 0) sumLum / count else 0
        // Umbrales tolerantes para interiores
        return when {
            avg < 15 -> EstadoCalidad.MUY_OSCURA
            avg > 240 -> EstadoCalidad.MUY_BRILLANTE
            else -> EstadoCalidad.OPTIMA
        }
    }

    private suspend fun activarCooldown(mensaje: String) {
        estaEnCooldown = true
        withContext(Dispatchers.Main) {
            _uiState.value = AnalisisColorimetriaUiState.Analizando(mensaje)
        }
        delay(1500L)
        estaEnCooldown = false
    }

    private fun evaluarCalidadImagen(bitmap: Bitmap, face: Face): Triple<Float, Float, Float> {
        var sumLum = 0L
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        val step = 20
        var count = 0
        for (i in pixels.indices step step) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            sumLum += (r + g + b) / 3
            count++
        }
        val avgLum = if (count > 0) sumLum / count else 0
        val exposicionNorm = avgLum / 255f
        val calidad = if (exposicionNorm in 0.3..0.9) 1.0f else 0.4f
        return Triple(calidad, 1.0f, exposicionNorm)
    }
}