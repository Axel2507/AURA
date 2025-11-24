package com.example.aura.analisis_colorimetria

import android.Manifest
import android.graphics.Bitmap
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.camera.core.ImageProxy
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.Face
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import android.util.Log
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.material3.MaterialTheme
import kotlin.math.roundToInt
import androidx.compose.ui.platform.LocalView
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun PantallaAnalisisVivo(
    mensajeGuia: String,
    onImagenCapturada: (Face, Bitmap) -> Unit,
    onMensajeGuiaActualizado: (String) -> Unit,
    onBackClick: () -> Unit
) {

    // Obtenemos el contexto y lo convertimos a nuestra Activity
    val context = LocalContext.current
    val activity = (context as? android.app.Activity)

    // Usamos este "efecto" para cambiar la orientación
    // cuando la pantalla aparece y limpiarla cuando desaparece.
    DisposableEffect(activity) {
        if (activity != null) {
            // Guardamos la orientación que tenía el usuario ANTES de entrar
            val originalOrientation = activity.requestedOrientation

            // 1. Al entrar: Forzamos la pantalla a modo Vertical
            activity.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT

            // 2. Al salir (onDispose): Restauramos la orientación original
            //    (así el resto de tu app sí puede rotar si el usuario quiere)
            onDispose {
                activity.requestedOrientation = originalOrientation
            }
        } else {
            // Si no se pudo obtener la activity, onDispose no hace nada
            onDispose {}
        }
    }
    val faceDetectorOptions = remember {
    FaceDetectorOptions.Builder()

        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)

        .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)

        .setLandmarkMode(FaceDetectorOptions.LANDMARK_MODE_ALL)

        .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)

        .enableTracking()

        .build()

    }
    val faceDetector = remember {
        FaceDetection.getClient(faceDetectorOptions)
    }
    var ultimoMensajeDetectado by remember { mutableStateOf("") }
    var tiempoUltimoCambio by remember { mutableStateOf(0L) }
    val UMBRAL_ESTABILIDAD_MS = 800L

    // 1. ---- LÓGICA DE PERMISOS ----
    val cameraPermissionState = rememberPermissionState(
        permission = Manifest.permission.CAMERA
    )

    LaunchedEffect(Unit) {
        cameraPermissionState.launchPermissionRequest()
    }
    val status = cameraPermissionState.status
    Box(modifier = Modifier.fillMaxSize()) {

    when (status) {
        // --- ¡PERMISO CONCEDIDO! ---
        is PermissionStatus.Granted -> {
            Box(modifier = Modifier.fillMaxSize()) {

                CameraPreview( // <-- Aquí está la cámara
                    modifier = Modifier.fillMaxSize(),
                    onAnalisis = { imageProxy ->
                        @androidx.annotation.OptIn(ExperimentalGetImage::class)
                        val mediaImage = imageProxy.image
                        if (mediaImage != null) {
                            val image = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees
                            )
                            faceDetector.process(image)
                                .addOnSuccessListener { faces ->
                                    val face = faces.firstOrNull()
                                    val (mensajeError, esExito) = if (face == null) {
                                        Pair("No se detecta un rostro", false)
                                    } else {
                                        val anchoImagen = imageProxy.width
                                        val altoImagen = imageProxy.height
                                        val estadoOvalo = estaEnOvalo(face, anchoImagen, altoImagen)
                                        val estadoLuz = estaBienIluminado(imageProxy)
                                        when {
                                            estadoOvalo != "OK" -> Pair(estadoOvalo, false)
                                            !esRostroCentrado(face) -> Pair("Mantén tu rostro derecho", false)
                                            !esExpresionNeutra(face) -> Pair("Mantén una expresión neutra", false)
                                            !sonOjosAbiertos(face) -> Pair("Por favor, abre ambos ojos", false)
                                            estadoLuz != "OK" -> Pair(estadoLuz, false)
                                            else -> Pair("Perfecto, quédate así...", true)
                                        }
                                    }
                                    val ahora = System.currentTimeMillis()
                                    if (mensajeError == ultimoMensajeDetectado) {
                                        if (ahora - tiempoUltimoCambio > UMBRAL_ESTABILIDAD_MS) {
                                            if (mensajeGuia != mensajeError) {
                                                onMensajeGuiaActualizado(mensajeError)
                                            }
                                        }
                                    } else {
                                        ultimoMensajeDetectado = mensajeError
                                        tiempoUltimoCambio = ahora
                                    }
                                    if (esExito && face != null) {
                                        onMensajeGuiaActualizado(mensajeError)
                                        try {
                                            val bitmap = imageProxyToBitmap(imageProxy)
                                            onImagenCapturada(face, bitmap)
                                        } catch (e: Exception) {
                                            onMensajeGuiaActualizado("Error al capturar imagen")
                                        }
                                    }
                                    imageProxy.close()
                                }
                                .addOnFailureListener {
                                    onMensajeGuiaActualizado("Error del analizador")
                                    imageProxy.close()
                                }
                        } else {
                            imageProxy.close()
                        }
                    }
                )

                // El Overlay con el Óvalo (Sin cambios, tu lógica es perfecta)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val ovalWidth = size.width * 0.75f
                    val ovalHeight = ovalWidth * 1.3f
                    val ovalLeft = (size.width - ovalWidth) / 2
                    val ovalTop = (size.height - ovalHeight) / 2

                    drawRect(color = Color.Black.copy(alpha = 0.5f))
                    drawOval(
                        color = Color.Transparent,
                        topLeft = Offset(x = ovalLeft, y = ovalTop),
                        size = Size(ovalWidth, ovalHeight),
                        blendMode = BlendMode.Clear
                    )
                    drawOval(
                        color = Color.White.copy(alpha = 0.8f),
                        topLeft = Offset(x = ovalLeft, y = ovalTop),
                        size = Size(ovalWidth, ovalHeight),
                        style = Stroke(width = 4.dp.toPx())
                    )
                }

                // Los Mensajes de Guía (Sin cambios, tu estilo es perfecto para esto)
                Text(
                    text = mensajeGuia,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 60.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 32.dp)
                        .background(
                            Color.Black.copy(alpha = 0.6f),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(vertical = 12.dp, horizontal = 16.dp),
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }

        // --- PERMISO DENEGADO ---
        is PermissionStatus.Denied -> {
            if (status.shouldShowRationale) {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                        // ¡CAMBIO DE ESTILO!
                        Text(
                            "AURA necesita acceso a tu cámara para analizar tus colores.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { cameraPermissionState.launchPermissionRequest() }) {
                            Text("Otorgar Permiso")
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background), contentAlignment = Alignment.Center) {
                    // ¡CAMBIO DE ESTILO!
                    Text("Permiso denegado. Por favor, habilita la cámara para AURA desde la Configuración de tu teléfono.",
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
            IconButton(
                onClick = onBackClick
            ) { // <-- 3. Bloque de contenido del botón
                Icon( // <-- El Icon AHORA SÍ ESTÁ DENTRO
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Volver",
                    tint = Color.White
                )
            }
    }
}
@Composable
fun CameraPreview(
    modifier: Modifier = Modifier,
    onAnalisis: (ImageProxy) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    // --- ¡ARREGLO DE ROTACIÓN 1! ---
    // Obtenemos la rotación actual de la pantalla
    val view = LocalView.current
    val displayRotation = remember(view) { view.display.rotation }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
            }
            val executor = ContextCompat.getMainExecutor(ctx)

            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()

                // --- ¡ARREGLO DE ROTACIÓN 2! ---
                // Le decimos al Preview (lo que ves) que use la rotación de la pantalla
                val preview = Preview.Builder()
                    .setTargetRotation(displayRotation) // <-- ¡AQUÍ!
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                // --- ¡ARREGLO DE ROTACIÓN 3! ---
                // Le decimos al Analizador (lo que lee ML Kit) que también use la rotación
                val imageAnalysis = ImageAnalysis.Builder()
                    .setTargetRotation(displayRotation) // <-- ¡Y AQUÍ!
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also {
                        it.setAnalyzer(executor) { imageProxy ->
                            onAnalisis(imageProxy)
                        }
                    }

                val cameraSelector = CameraSelector.Builder()
                    .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                    .build()

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    cameraSelector,
                    preview,
                    imageAnalysis
                )
            }, executor)

            previewView
        },
        modifier = modifier
    )
}

// --- FUNCIONES 'HELPER'

// Revisa si la cabeza está inclinada o girada
private fun esRostroCentrado(face: Face): Boolean {
    val anguloY = face.headEulerAngleY // Giro (izquierda/derecha)
    val anguloZ = face.headEulerAngleZ // Inclinación (de lado)

    // Aceptamos un margen de 12 grados
    return (anguloY > -8 && anguloY < 8) && (anguloZ > -8 && anguloZ < 8)
}

// Analiza la luminancia (brillo) de la imagen
@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun estaBienIluminado(imageProxy: ImageProxy): String {
    val yBuffer = imageProxy.planes[0].buffer
    val yData = ByteArray(yBuffer.remaining())
    yBuffer.get(yData)

    var luminanciaTotal = 0.0
    val luminancias = DoubleArray(yData.size)
    for (i in yData.indices) {
        val luminancia = (yData[i].toInt() and 0xFF).toDouble()
        luminancias[i] = luminancia
        luminanciaTotal += luminancia
    }

    val luminanciaPromedio = luminanciaTotal / yData.size

    // Aceptamos un promedio de brillo entre 50 y 200 (ajusta si es necesario)
    var sumOfSquares = 0.0
    for (luminancia in luminancias) {
        val diff = luminancia - luminanciaPromedio
        sumOfSquares += diff * diff
    }
    val varianza = sumOfSquares / yData.size
    val stdDev = Math.sqrt(varianza) // Desviación Estándar
    // --- REGLAS DE LUZ ---
    // 1. ¿Está demasiado oscuro?
    if (luminanciaPromedio < 30) {
        return "Busca un lugar con más luz"
    }
    // 2. ¿Está demasiado brillante (saturado)?
    if (luminanciaPromedio > 200) {
        return "Evita la luz directa, es demasiado brillante"
    }
    // 3. ¿La luz es muy dispareja (contrastada)?
    if (stdDev > 75) { // 60 es un umbral de "alto contraste", puedes ajustarlo
        return "La luz no es uniforme. Evita las sombras."
    }

    // ¡La luz es buena!
    return "OK"
}
private fun sonOjosAbiertos(face: Face): Boolean {
    // Si ML Kit no nos da los datos, asumimos que no
    if (face.leftEyeOpenProbability == null || face.rightEyeOpenProbability == null) {
        return false
    }

    // Pedimos una confianza de más del 85% para ambos ojos
    return face.leftEyeOpenProbability!! > 0.85f && face.rightEyeOpenProbability!! > 0.85f
}
private fun esExpresionNeutra(face: Face): Boolean {
    // Si ML Kit no nos da los datos, lo pasamos (somos optimistas)
    if (face.smilingProbability == null) {
        return true
    }

    // Pedimos que la probabilidad de sonreír sea menor al 30%
    return face.smilingProbability!! < 0.3f
}
private fun estaEnOvalo(
    face: Face,
    imageWidth: Int,
    imageHeight: Int
): String {
    val box = face.boundingBox

    // --- 1. Verificación de Tamaño ---
    // El ancho de la cara debe ser una fracción específica del ancho de la imagen
    // Esto asegura que el usuario no esté ni muy lejos ni muy cerca.
    // (Ajusta estos valores si es necesario)
    val anchoRostroRelativo = box.width().toFloat() / imageWidth.toFloat()

    if (anchoRostroRelativo < 0.35f) { // 35%
        return "Acércate un poco más"
    }
    if (anchoRostroRelativo > 0.65f) { // 65%
        return "Aléjate un poco"
    }

    // --- 2. Verificación de Posición (Centro) ---
    // El centro de la cara debe estar en el centro de la imagen
    val centroXImagen = imageWidth / 2
    val centroYImagen = imageHeight / 2

    // Calculamos qué tan lejos está el centro de la cara del centro de la imagen
    val deltaX = Math.abs(box.centerX() - centroXImagen)
    val deltaY = Math.abs(box.centerY() - centroYImagen)

    // Permitimos una desviación del 15% del ancho/alto
    if (deltaX > (imageWidth * 0.20f)) {
        return "Mueve tu rostro al centro (horizontal)"
    }
    if (deltaY > (imageHeight * 0.20f)) {
        return "Mueve tu rostro al centro (vertical)"
    }

    return "OK"
}
@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap {
    val image = imageProxy.image ?: throw IllegalStateException("Image is null")

    val startTime = System.currentTimeMillis()
    Log.d("ImageConversion", "🔧 Iniciando conversión manual (Samsung-compatible)")

    val width = imageProxy.width
    val height = imageProxy.height

    // Obtener planos YUV
    val yPlane = image.planes[0]
    val uPlane = image.planes[1]
    val vPlane = image.planes[2]

    val yBuffer = yPlane.buffer
    val uBuffer = uPlane.buffer
    val vBuffer = vPlane.buffer

    // Información de stride (para Samsung es diferente)
    val yRowStride = yPlane.rowStride
    val uvRowStride = uPlane.rowStride
    val uvPixelStride = uPlane.pixelStride

    Log.d("ImageConversion", "Dimensiones: ${width}x${height}")
    Log.d("ImageConversion", "Y Row Stride: $yRowStride, Pixel Stride: ${yPlane.pixelStride}")
    Log.d("ImageConversion", "UV Row Stride: $uvRowStride, Pixel Stride: $uvPixelStride")

    // Crear bitmap de salida
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    // Rebobinar buffers por seguridad
    yBuffer.rewind()
    uBuffer.rewind()
    vBuffer.rewind()

    // Convertir píxel por píxel
    var pixelesConvertidos = 0

    for (y in 0 until height) {
        for (x in 0 until width) {
            try {
                // Índice en el plano Y (full resolution)
                val yIndex = y * yRowStride + x

                // Para YUV 4:2:0, los planos U y V están submuestreados 2x2
                val uvRow = y / 2
                val uvCol = x / 2
                val uvIndex = uvRow * uvRowStride + uvCol * uvPixelStride

                // Leer valores YUV
                val yValue = (yBuffer.get(yIndex).toInt() and 0xFF)
                val uValue = (uBuffer.get(uvIndex).toInt() and 0xFF) - 128
                val vValue = (vBuffer.get(uvIndex).toInt() and 0xFF) - 128

                // Conversión YUV → RGB usando fórmula ITU-R BT.601
                // Esta es la fórmula estándar que usa Android
                var r = (yValue + 1.370705f * vValue).roundToInt()
                var g = (yValue - 0.337633f * uValue - 0.698001f * vValue).roundToInt()
                var b = (yValue + 1.732446f * uValue).roundToInt()

                // Clamp a rango válido [0, 255]
                r = r.coerceIn(0, 255)
                g = g.coerceIn(0, 255)
                b = b.coerceIn(0, 255)

                // Crear píxel ARGB (Alpha=255, opaco)
                val pixel = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

                // Establecer en el bitmap
                bitmap.setPixel(x, y, pixel)
                pixelesConvertidos++

            } catch (e: Exception) {
                // Si hay error en un píxel, usar gris
                Log.w("ImageConversion", "Error en píxel [$x,$y]: ${e.message}")
                bitmap.setPixel(x, y, 0xFF808080.toInt()) // Gris
            }
        }
    }

    val elapsed = System.currentTimeMillis() - startTime
    Log.d("ImageConversion", "✅ Conversión completada")
    Log.d("ImageConversion", "   Píxeles procesados: $pixelesConvertidos de ${width * height}")
    Log.d("ImageConversion", "   Tiempo: ${elapsed}ms")

    // 🔍 LOG: Muestrea el centro para validar colores
    val centerX = width / 2
    val centerY = height / 2

    Log.d("ImageConversion", "--- Muestra de píxeles del centro ---")
    for (i in -1..1) {
        for (j in -1..1) {
            val x = centerX + i * 50
            val y = centerY + j * 50
            if (x in 0 until width && y in 0 until height) {
                val pixel = bitmap.getPixel(x, y)
                val r = android.graphics.Color.red(pixel)
                val g = android.graphics.Color.green(pixel)
                val b = android.graphics.Color.blue(pixel)
                Log.d("ImageConversion", "  [$x,$y] RGB=($r,$g,$b)")
            }
        }
    }

    return bitmap
}


