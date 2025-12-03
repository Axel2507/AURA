package com.example.aura.analisis_colorimetria

import android.graphics.Bitmap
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

enum class EstadoCalidad { OPTIMA, MUY_OSCURA, MUY_BRILLANTE }

class AnalisisColorimetriaViewModel() : ViewModel() {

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
                        EstadoCalidad.MUY_OSCURA -> "Muy oscuro. Busca luz natural."
                        EstadoCalidad.MUY_BRILLANTE -> " Mucho brillo. Evita sol directo."
                        else -> "Ajustando..."
                    }
                    activarCooldown(mensaje)
                    return@launch
                }

                // PASO B: Análisis de Nitidez (Usamos el original, sin filtros)
                val (calidadFoco, nitidez, exposicion) = evaluarCalidadImagen(bitmapOriginal, face)

                if (calidadFoco < 0.60f) {
                    activarCooldown(" Enfoca mejor el rostro")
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
                    _uiState.value = AnalisisColorimetriaUiState.Analizando(" Foto válida. Analizando...")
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
            val imagenDebug = generarImagenDebug(bitmap, face)

            // 1. PIEL
            val coloresPielCrudos = extraerColorPielExhaustivo(face, bitmap)
            Log.d("ColorExtraction", "Piel: ${coloresPielCrudos.size} píxeles extraídos")
            val coloresPiel = corrector.filtrarMejoresPixelesPiel(coloresPielCrudos)
            Log.d("ColorExtraction", "Piel: ${coloresPiel.size} píxeles después de filtrar")
            val colorPielFinal = calcularColorRobusto(coloresPiel, "PIEL")

            // 2. OJOS
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Analizando ojos...") }
            val coloresOjosCrudos = extraerColorOjosExhaustivo(face, bitmap)
            Log.d("ColorExtraction", "Ojos: ${coloresOjosCrudos.size} píxeles extraídos")
            val colorOjosFinal = calcularColorRobusto(coloresOjosCrudos, "OJOS")

            // 3. CABELLO (EXTRACCIÓN PURA, SIN MAQUILLAJE)
            withContext(Dispatchers.Main) { _uiState.value = AnalisisColorimetriaUiState.Analizando("Analizando cabello...") }
            val colorCabelloInt = analizarCabelloAvanzado(face, bitmap)
            val colorCabelloFinal = Color(colorCabelloInt)
            Log.d("ColorExtraction", "CABELLO FINAL (K-Means): ${colorToRGB(colorCabelloFinal)}")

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
        val coloresPiel = mutableListOf<Color>()

        fun extraerDePunto(landmarkId: Int) {
            val landmark = face.getLandmark(landmarkId) ?: return
            val point = landmark.position
            val radio = 18 // Aumentado de 15 a 18

            val startX = (point.x - radio).toInt().coerceIn(0, bitmap.width - 1)
            val endX = (point.x + radio).toInt().coerceIn(0, bitmap.width - 1)
            val startY = (point.y - radio).toInt().coerceIn(0, bitmap.height - 1)
            val endY = (point.y + radio).toInt().coerceIn(0, bitmap.height - 1)

            for (x in startX..endX) {
                for (y in startY..endY) {
                    val pixel = bitmap.getPixel(x, y)
                    val r = AndroidColor.red(pixel)
                    val g = AndroidColor.green(pixel)
                    val b = AndroidColor.blue(pixel)

                    val hsv = FloatArray(3)
                    AndroidColor.RGBToHSV(r, g, b, hsv)

                    // 🔹 Filtros mejorados para piel
                    val esColorPiel = hsv[0] in 0f..50f || hsv[0] in 330f..360f // Tonos piel
                    val saturacionOK = hsv[1] in 0.15f..0.6f // No gris ni muy saturado
                    val brilloOK = hsv[2] in 0.25f..0.95f

                    if (esColorPiel && saturacionOK && brilloOK) {
                        coloresPiel.add(Color(r / 255f, g / 255f, b / 255f))
                    }
                }
            }
        }

        extraerDePunto(FaceLandmark.LEFT_CHEEK)
        extraerDePunto(FaceLandmark.RIGHT_CHEEK)

        // 🔹 Fallback si no hay landmarks
        if (coloresPiel.isEmpty()) {
            val frente = face.getLandmark(FaceLandmark.NOSE_BASE)
            if (frente != null) extraerDePunto(FaceLandmark.NOSE_BASE)
        }

        return coloresPiel
    }

    private fun extraerColorOjosExhaustivo(face: Face, bitmap: Bitmap): List<Color> {
        val coloresOjos = mutableListOf<Color>()

        fun procesarOjo(contourId: Int) {
            val contour = face.getContour(contourId) ?: return
            val points = contour.points
            if (points.isEmpty()) return

            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }

            val centroX = (minX + maxX) / 2
            val centroY = (minY + maxY) / 2
            val anchoOjo = maxX - minX
            val altoOjo = maxY - minY

            // 🔹 MEJORA 1: Aumentar área de muestreo al 35% (antes 20%)
            val radioExterior = (minOf(anchoOjo, altoOjo) * 0.40f).toInt().coerceAtLeast(10)

            // 🔹 MEJORA 2: Excluir pupila central (15% del radio)
            val radioInterior = (radioExterior * 0.25f).toInt()

            val inicioX = (centroX - radioExterior).toInt().coerceIn(0, bitmap.width - 1)
            val finX = (centroX + radioExterior).toInt().coerceIn(0, bitmap.width - 1)
            val inicioY = (centroY - radioExterior).toInt().coerceIn(0, bitmap.height - 1)
            val finY = (centroY + radioExterior).toInt().coerceIn(0, bitmap.height - 1)

            for (x in inicioX..finX) {
                for (y in inicioY..finY) {
                    // 🔹 MEJORA 3: Excluir zona de pupila (anillo)
                    val distanciaAlCentro = Math.sqrt(
                        ((x - centroX) * (x - centroX) + (y - centroY) * (y - centroY)).toDouble()
                    ).toFloat()

                    // Solo tomar píxeles en el anillo del iris
                    if (distanciaAlCentro < radioInterior) continue

                    val pixel = bitmap.getPixel(x, y)
                    val r = AndroidColor.red(pixel)
                    val g = AndroidColor.green(pixel)
                    val b = AndroidColor.blue(pixel)

                    // 🔹 MEJORA 4: Filtros más estrictos
                    val brillo = (r + g + b) / 3

                    // Excluir reflejos (más sensible)
                    val esReflejo = (r > 200 && g > 200 && b > 200) || brillo > 220

                    // Excluir sombras muy oscuras y pupila
                    val esMuyOscuro = brillo < 20

                    // Excluir píxeles casi blancos (esclera)
                    val esEsclera = r > 180 && g > 180 && b > 180 &&
                            (abs(r - g) < 15 && abs(g - b) < 15)

                    if (!esReflejo && !esMuyOscuro && !esEsclera) {
                        // 🔹 MEJORA 5: Validar que sea color de iris realista
                        val hsv = FloatArray(3)
                        AndroidColor.RGBToHSV(r, g, b, hsv)

                        // Iris tiene saturación mínima (no gris puro)
                        // y brillo moderado
                        if (hsv[1] > 0.08f && hsv[2] in 0.15f..0.85f) {
                            coloresOjos.add(Color(r / 255f, g / 255f, b / 255f))
                        }
                    }
                }
            }

            Log.d("ColorExtraction", "Ojo $contourId: ${coloresOjos.size} píxeles válidos")
        }

        procesarOjo(FaceContour.LEFT_EYE)
        procesarOjo(FaceContour.RIGHT_EYE)

        return coloresOjos
    }
    // ==================== LÓGICA DE COLORES ====================

    private fun calcularColorRobusto(colores: List<Color>, tipo: String): Color {
        if (colores.isEmpty()) return Color.Gray

        return when (tipo) {
            "PIEL" -> {
                val coloresFiltrados = corrector.filtrarMejoresPixelesPiel(colores)
                val colorBase = calcularPromedioConClustering(coloresFiltrados)
                boostSaturacion(colorBase, 1.1f)
            }

            "CABELLO" -> {
                // Nueva lógica inteligente para cabello
                calcularColorCabelloInteligente(colores)
            }

            "OJOS" -> {
                calcularPromedioConClustering(colores)
            }

            else -> calcularPromedioConClustering(colores)
        }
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
    private fun calcularColorCabelloInteligente(colores: List<Color>): Color {
        if (colores.isEmpty()) return Color.Gray

        // PASO 1: Calcular luminancia de cada color
        val coloresConLum = colores.map { color ->
            val lum = colorToLuminance(color)
            Pair(color, lum)
        }

        // PASO 2: Análisis estadístico
        val luminancias = coloresConLum.map { it.second }.sorted()
        val lumMin = luminancias.first()
        val lumMax = luminancias.last()
        val rangoTotal = lumMax - lumMin

        // Calcular mediana
        val mediana = luminancias[luminancias.size / 2]

        Log.d("ColorExtraction", "Cabello - Min:$lumMin Max:$lumMax Rango:$rangoTotal Mediana:$mediana")

        // PASO 3: Detectar si el cabello es predominantemente oscuro
        val porcentajeOscuros = coloresConLum.count { it.second < 80f } / colores.size.toFloat()

        Log.d("ColorExtraction", "Cabello - ${(porcentajeOscuros * 100).toInt()}% de píxeles oscuros (<80 lum)")

        val coloresFiltrados = when {
            // CASO A: Cabello predominantemente oscuro (>60% bajo 80 lum)
            porcentajeOscuros > 0.6f -> {
                Log.d("ColorExtraction", "Detectado cabello OSCURO - usando píxeles <100 lum")

                // Solo tomar píxeles oscuros, ignorar reflejos
                coloresConLum.filter { it.second < 100f }.map { it.first }
            }

            // CASO B: Rango muy grande (>100) = Pelo teñido + raíz
            rangoTotal > 100f -> {
                Log.d("ColorExtraction", "Detectado posible cabello TEÑIDO - clustering")

                val umbralSeparacion = lumMin + (rangoTotal * 0.4f)
                val grupoOscuro = coloresConLum.filter { it.second < umbralSeparacion }
                val grupoClaro = coloresConLum.filter { it.second >= umbralSeparacion }

                // Si el grupo oscuro es mayoritario (>40%), es el color real
                val grupoMayoritario = if (grupoOscuro.size > colores.size * 0.4f) {
                    Log.d("ColorExtraction", "Usando grupo OSCURO (${grupoOscuro.size} píxeles)")
                    grupoOscuro
                } else {
                    Log.d("ColorExtraction", "Usando grupo CLARO (${grupoClaro.size} píxeles)")
                    grupoClaro
                }

                grupoMayoritario.map { it.first }
            }

            // CASO C: Rango medio (40-100) = Pelo natural con variación de luz
            rangoTotal in 40f..100f -> {
                Log.d("ColorExtraction", "Cabello natural con variación - eliminando extremos")

                val sorted = coloresConLum.sortedBy { it.second }
                val corte = (colores.size * 0.1).toInt().coerceAtLeast(1)

                sorted.drop(corte).dropLast(corte).map { it.first }
            }

            // CASO D: Rango pequeño (<40) = Pelo uniforme
            else -> {
                Log.d("ColorExtraction", "Cabello uniforme - usando todos")
                colores
            }
        }

        if (coloresFiltrados.isEmpty()) {
            Log.w("ColorExtraction", "⚠️ Sin colores después del filtrado")
            return calcularPromedioConClustering(colores)
        }

        Log.d("ColorExtraction", "Cabello: ${coloresFiltrados.size} píxeles finales de ${colores.size} originales")

        return calcularPromedioConClustering(coloresFiltrados)
    }

// ==================== MEJORA extraerColorCabelloExhaustivo ====================
// Reemplaza tu función actual por esta versión mejorada:

    private fun analizarCabelloAvanzado(face: Face, bitmap: Bitmap): Int {
        val muestrasFinales = mutableListOf<Int>()
        val box = face.boundingBox

        // Coordenadas de inicio: Centro de la frente (seguro que es piel)
        val centerX = box.centerX().toFloat()
        val startY = box.top + (box.height() * 0.15f) // 15% abajo del borde superior (frente)

        // Escaneamos 3 líneas verticales: Centro, Izquierda y Derecha (para las entradas)
        // Esto cubre si tiene raya en medio o peinado de lado.
        val xOffsets = listOf(0f, -box.width() * 0.15f, box.width() * 0.15f)

        for (offset in xOffsets) {
            val xActual = centerX + offset

            // --- LA MAGIA: CAMINAR HACIA ARRIBA ---
            // Vamos desde la frente (Y alto) hacia el borde de la foto (Y bajo)
            // Buscamos el cambio: Piel -> Pelo -> Fondo
            var encontroPelo = false
            var y = startY

            // Límite: No subir más allá del borde de la foto o un margen razonable arriba de la cabeza
            val limiteSuperior = (box.top - box.height() * 0.1f).coerceAtLeast(0f)

            while (y > limiteSuperior) {
                val pixel = try {
                    bitmap.getPixel(xActual.toInt(), y.toInt())
                } catch (e: Exception) { break }

                if (esFondo(pixel)) {
                    // Si tocamos fondo/pared, PARAMOS inmediatamente en esta línea.
                    // Ya no hay más pelo arriba.
                    break
                }

                if (esCabello(pixel)) {
                    encontroPelo = true
                    muestrasFinales.add(pixel)
                } else if (encontroPelo) {
                    // Si ya habíamos encontrado pelo y volvemos a encontrar "no cabello" (piel muy clara?),
                    // podría ser una raya o reflejo, seguimos un poco más.
                }

                y -= 4 // Subimos 4 píxeles en cada paso (optimización)
            }
        }

        // Si no encontramos nada (ej. calvo o gorra), devolvemos negro o gris oscuro
        if (muestrasFinales.isEmpty()) return android.graphics.Color.DKGRAY

        // Usamos tu K-Means filtrado que te pasé antes para limpiar el resultado final
        return procesarConKMeans(muestrasFinales)
    }

// --- FUNCIONES DE VALIDACIÓN (DETECTORES) ---

    // Detecta si el pixel es pared, cielo o luz blanca (Filtro de Temperatura)
    private fun esFondo(color: Int): Boolean {
        val r = android.graphics.Color.red(color)
        val g = android.graphics.Color.green(color)
        val b = android.graphics.Color.blue(color)
        val lum = (0.299 * r + 0.587 * g + 0.114 * b)

        // 1. Regla del Azul: Si tiene más Azul que Rojo, es fondo (pared, cielo, reflejo frío).
        // El pelo humano SIEMPRE es cálido (R > B).
        if (b > r + 5) return true

        // 2. Regla del Blanco Puro: Pared blanca quemada por la luz
        if (lum > 245) return true

        return false
    }

    // Detecta si el pixel tiene pinta de ser pelo (Oscuro o con textura, no piel)
    private fun esCabello(color: Int): Boolean {
        val r = android.graphics.Color.red(color)
        val g = android.graphics.Color.green(color)
        val b = android.graphics.Color.blue(color)

        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color, hsv)
        val h = hsv[0]; val s = hsv[1]; val v = hsv[2]

        // Definición de Piel típica (para descartarla)
        val esPiel = (h in 10f..45f) && (s in 0.2f..0.7f) && (v > 0.4f)

        // Definición de Fondo (reutilizamos lógica básica)
        val esFondoSimple = (b > r) || (v > 0.95f)

        // Es cabello si NO es piel y NO es fondo
        return !esPiel && !esFondoSimple
    }

    // Función auxiliar para tomar un área pequeña de 5x5 píxeles
    private fun tomarMuestra(bitmap: Bitmap, x: Float, y: Float): List<Int> {
        val lista = mutableListOf<Int>()
        if (x < 0 || y < 0 || x >= bitmap.width || y >= bitmap.height) return lista

        try {
            val pixel = bitmap.getPixel(x.toInt(), y.toInt())
            lista.add(pixel)
            // Agregamos vecinos para tener más datos
            if (x + 2 < bitmap.width) lista.add(bitmap.getPixel((x + 2).toInt(), y.toInt()))
            if (x - 2 > 0) lista.add(bitmap.getPixel((x - 2).toInt(), y.toInt()))
        } catch (e: Exception) { /* Ignorar bordes */ }
        return lista
    }
    private fun calcularPromedioConClustering(colores: List<Color>): Color {
        if (colores.isEmpty()) return Color.Gray

        val bins = HashMap<String, MutableList<Color>>()
        val precision = 0.05f

        for (c in colores) {
            val rKey = (c.red / precision).toInt()
            val gKey = (c.green / precision).toInt()
            val bKey = (c.blue / precision).toInt()
            val key = "$rKey-$gKey-$bKey"

            if (!bins.containsKey(key)) bins[key] = mutableListOf()
            bins[key]?.add(c)
        }

        val clusterGanador = bins.values.maxByOrNull { it.size } ?: colores

        var rSum = 0f; var gSum = 0f; var bSum = 0f
        for (c in clusterGanador) {
            rSum += c.red
            gSum += c.green
            bSum += c.blue
        }

        val count = clusterGanador.size.toFloat()
        val colorPromedio = Color(rSum / count, gSum / count, bSum / count)

        Log.d("ColorExtraction", "Cluster ganador: ${clusterGanador.size}/${colores.size} píxeles")

        // Aplicar ligero boost de oscuridad para compensar luz ambiental
        return boostOscuridad(colorPromedio, 0.92f)
    }

    private fun generarImagenDebug(bitmap: Bitmap, face: Face): Bitmap {
        val mutableBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = android.graphics.Canvas(mutableBitmap)

        // ===== PIEL (MEJILLAS) =====
        val paintPiel = android.graphics.Paint().apply {
            color = android.graphics.Color.GREEN
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 4f
        }

        face.getLandmark(FaceLandmark.LEFT_CHEEK)?.let { landmark ->
            canvas.drawCircle(landmark.position.x, landmark.position.y, 18f, paintPiel)
            canvas.drawText("PIEL IZQ", landmark.position.x - 40, landmark.position.y - 25,
                android.graphics.Paint().apply {
                    color = android.graphics.Color.GREEN
                    textSize = 20f
                })
        }

        face.getLandmark(FaceLandmark.RIGHT_CHEEK)?.let { landmark ->
            canvas.drawCircle(landmark.position.x, landmark.position.y, 18f, paintPiel)
            canvas.drawText("PIEL DER", landmark.position.x - 40, landmark.position.y - 25,
                android.graphics.Paint().apply {
                    color = android.graphics.Color.GREEN
                    textSize = 20f
                })
        }

        // ===== OJOS =====
        val paintOjo = android.graphics.Paint().apply {
            color = android.graphics.Color.CYAN
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = 3f
        }

        fun dibujarOjo(contourId: Int, label: String) {
            val contour = face.getContour(contourId) ?: return
            val points = contour.points
            if (points.isEmpty()) return

            val minX = points.minOf { it.x }
            val maxX = points.maxOf { it.x }
            val minY = points.minOf { it.y }
            val maxY = points.maxOf { it.y }
            val centroX = (minX + maxX) / 2
            val centroY = (minY + maxY) / 2
            val anchoOjo = maxX - minX
            val altoOjo = maxY - minY

            val radioExterior = (minOf(anchoOjo, altoOjo) * 0.35f)
            val radioInterior = (radioExterior * 0.15f)

            // Círculo exterior (área de muestreo)
            canvas.drawCircle(centroX, centroY, radioExterior, paintOjo)

            // Círculo interior (pupila excluida)
            canvas.drawCircle(centroX, centroY, radioInterior, android.graphics.Paint().apply {
                color = android.graphics.Color.RED
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 2f
            })

            canvas.drawText(label, centroX - 30, centroY - radioExterior - 10,
                android.graphics.Paint().apply {
                    color = android.graphics.Color.CYAN
                    textSize = 18f
                })
        }

        dibujarOjo(FaceContour.LEFT_EYE, "OJO IZQ")
        dibujarOjo(FaceContour.RIGHT_EYE, "OJO DER")

        // ===== CABELLO =====
        val paintCabello = android.graphics.Paint().apply {
            color = android.graphics.Color.YELLOW
            style = android.graphics.Paint.Style.FILL
            alpha = 150
        }

        val box = face.boundingBox
        val margenX = box.width() * 0.18f
        val margenY = box.height() * 0.05f

        // Zona superior
        val rootY = box.top + margenY
        val rootX = box.centerX().toFloat()
        canvas.drawCircle(rootX, rootY, 30f, paintCabello)
        canvas.drawText("CABELLO ARRIBA", rootX - 80, rootY - 40,
            android.graphics.Paint().apply {
                color = android.graphics.Color.YELLOW
                textSize = 18f
            })

        // Zonas laterales
        val sideY = box.top + (box.height() * 0.25f)
        val xIzq = box.left + margenX
        val xDer = box.right - margenX

        canvas.drawCircle(xIzq, sideY, 20f, paintCabello)
        canvas.drawCircle(xDer, sideY, 20f, paintCabello)
        canvas.drawText("SIEN", xIzq - 40, sideY - 25,
            android.graphics.Paint().apply {
                color = android.graphics.Color.YELLOW
                textSize = 16f
            })
        canvas.drawText("SIEN", xDer - 40, sideY - 25,
            android.graphics.Paint().apply {
                color = android.graphics.Color.YELLOW
                textSize = 16f
            })

        return mutableBitmap
    }
    private fun filtrarPielYReflejos(coloresCrudos: List<Color>): List<Color> {
        if (coloresCrudos.isEmpty()) return emptyList()

        val coloresValidos = coloresCrudos.filter { color ->
            val r = (color.red * 255).toInt()
            val g = (color.green * 255).toInt()
            val b = (color.blue * 255).toInt()

            val hsv = FloatArray(3)
            AndroidColor.RGBToHSV(r, g, b, hsv)

            val hue = hsv[0]
            val sat = hsv[1]
            val lum = (0.299 * r + 0.587 * g + 0.114 * b)

            // 1. DETECCIÓN DE PIEL (Rango general de pieles humanas)
            // Hue entre 0-40 (rojos/naranjas) y Saturación media (0.2 - 0.6)
            // Si cae aquí Y tiene buena luminosidad (>60), asumimos que es frente y lo BORRAMOS.
            val parecePiel = (hue < 40 || hue > 330) && (sat in 0.15f..0.65f) && (lum > 60)

            // 2. DETECCIÓN DE REFLEJOS/CANAS (Muy blancos)
            // Si la luminosidad es muy alta (>220) o saturación muy baja (<0.05) con luz alta
            val esBrillo = lum > 230 || (sat < 0.1f && lum > 180)

            // Nos quedamos con el pixel SI NO ES PIEL Y NO ES UN BRILLO EXTREMO
            !parecePiel && !esBrillo
        }

        // Si después de filtrar nos quedamos sin nada (ej. rubios muy claros que parecen piel),
        // relajamos el filtro y devolvemos los más oscuros de la lista original.
        if (coloresValidos.isEmpty()) {
            Log.w("ColorExtraction", "Filtro anti-piel eliminó todo. Usando fallback de oscuros.")
            return coloresCrudos.sortedBy { (it.red + it.green + it.blue) }.take((coloresCrudos.size * 0.5).toInt())
        }

        // PASO FINAL: Para cabello, preferimos los tonos más profundos y saturados,
        // no los brillantes (a diferencia de la piel).
        // Quitamos el 20% más brillante restante para asegurar pigmento puro.
        return coloresValidos.sortedBy { (it.red + it.green + it.blue) }
            .dropLast((coloresValidos.size * 0.2).toInt())
    }
    private fun procesarConKMeans(pixels: List<Int>): Int {
        if (pixels.isEmpty()) return android.graphics.Color.BLACK

        // 1. Convertir a HSV
        val hsvSamples = pixels.map { color ->
            val hsv = FloatArray(3)
            android.graphics.Color.colorToHSV(color, hsv)
            hsv // [0] Hue, [1] Sat, [2] Val
        }

        // 2. Ordenar por Brillo (Value) para separar Piel (Claro) de Pelo (Oscuro)
        val sortedByVal = hsvSamples.sortedBy { it[2] }

        // Si hay pocos datos, devolvemos el promedio directo
        if (sortedByVal.size < 10) {
            val promedio = promediarHSV(hsvSamples)
            return android.graphics.Color.HSVToColor(promedio) // <--- ESTO FALTABA
        }

        val mitad = sortedByVal.size / 2
        val grupoOscuro = sortedByVal.subList(0, mitad)
        val grupoClaro = sortedByVal.subList(mitad, sortedByVal.size)

        val promedioClaro = promediarHSV(grupoClaro)

        // Regla: Si el grupo claro parece piel, el grupo oscuro es definitivamente el pelo.
        // Piel: Hue [10-45], Sat [0.2-0.7]
        val claroEsPiel = (promedioClaro[0] in 10f..45f) && (promedioClaro[1] in 0.2f..0.7f)

        // DECISIÓN: ¿Qué grupo es el pelo?
        // Si el claro es piel, usamos el oscuro. Si no, usamos el que tenga menos brillo (generalmente pelo).
        val grupoCandidato = if (claroEsPiel) grupoOscuro else grupoOscuro

        // --- MEJORA CLAVE: EXTRAER EL PIGMENTO REAL ---
        // En lugar de promediar todo el grupo (que incluye sombras negras),
        // filtramos para quedarnos con los píxeles que tienen COLOR (Saturación).

        val pigmentoPuro = grupoCandidato.filter { hsv ->
            // Eliminamos lo muy oscuro (sombras profundas) y lo muy gris (sin color)
            val esSombra = hsv[2] < 0.15f
            val esGris = hsv[1] < 0.10f
            !esSombra && !esGris
        }

        // Si después de filtrar nos queda algo, usamos eso. Si no, volvemos al grupo completo.
        val grupoFinal = if (pigmentoPuro.isNotEmpty()) pigmentoPuro else grupoCandidato

        // Obtenemos el promedio del pigmento
        val hsvFinal = promediarHSV(grupoFinal)

        // BOOST DE SATURACIÓN:
        // El pelo digital siempre se ve más gris que en la realidad. Le damos vida.
        // Aumentamos la saturación un 15% para recuperar el color real.
        hsvFinal[1] = (hsvFinal[1] * 1.15f).coerceAtMost(1.0f)

        // Si el brillo es muy bajo (<20%) pero hay saturación, aclaramos un poco para que no se vea negro puro
        if (hsvFinal[2] < 0.2f && hsvFinal[1] > 0.2f) {
            hsvFinal[2] = 0.25f
        }

        return android.graphics.Color.HSVToColor(hsvFinal)
    }

    // Función auxiliar para promediar (se mantiene igual, pero la pongo por si acaso)
    // Devuelve [Hue, Saturation, Value]
    private fun promediarHSV(samples: List<FloatArray>): FloatArray {
        if (samples.isEmpty()) return floatArrayOf(0f, 0f, 0f)
        var hX = 0f; var hY = 0f
        var s = 0f; var v = 0f

        samples.forEach {
            val rad = Math.toRadians(it[0].toDouble())
            hX += Math.cos(rad).toFloat()
            hY += Math.sin(rad).toFloat()
            s += it[1]
            v += it[2]
        }

        val size = samples.size.toFloat()
        val avgH = Math.toDegrees(Math.atan2(hY.toDouble(), hX.toDouble())).toFloat()
        val finalH = if (avgH < 0) avgH + 360f else avgH

        return floatArrayOf(finalH, s / size, v / size)
    }
}