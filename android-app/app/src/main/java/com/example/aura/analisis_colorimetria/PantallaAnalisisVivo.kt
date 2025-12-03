package com.example.aura.analisis_colorimetria

import android.Manifest
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import java.io.ByteArrayOutputStream
import java.util.concurrent.Executors
import java.nio.ByteBuffer
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.AspectRatio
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
    onBackClick: () -> Unit,
    colorBotonBack: Color = MaterialTheme.colorScheme.onBackground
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

        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)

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
                        Log.v("Bitmap", "Frame recibido: ${imageProxy.width}x${imageProxy.height}")
                        if (mediaImage != null) {
                            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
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
                                            Log.d("Bitmap", "Condiciones perfectas, iniciando conversión...")
                                            val bitmap = imageProxy.convertirABitmapPropio()
                                            if (bitmap != null) {
                                                Log.d("Bitmap", " Bitmap generado: ${bitmap.width}x${bitmap.height}")
                                                onImagenCapturada(face, bitmap)
                                            } else {
                                                Log.e("Bitmap", " El Bitmap llegó nulo")
                                            }

                                        } catch (e: Exception) {
                                            Log.e("Bitmap", " Error fatal capturando", e)
                                            onMensajeGuiaActualizado("Error al capturar imagen")
                                        }
                                    }
                                    imageProxy.close()
                                }
                                .addOnFailureListener { e ->
                                    Log.e("Bitmap", " Error MLKit", e)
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
                    tint = colorBotonBack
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
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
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

                // 1. RESOLUCIÓN 1080P (Alta calidad, pero fluida)
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            android.util.Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                        )
                    )
                    .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
                    .build()

                // 2. Preview
                val preview = Preview.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setTargetRotation(displayRotation)
                    .build()
                    .also {
                        it.setSurfaceProvider(previewView.surfaceProvider)
                    }

                // 3. Control de FPS del Analizador
                var ultimoAnalisis = 0L
                val intervaloAnalisis = 250L // 100ms = 10 FPS de análisis (Suficiente para detectar rostro)

                val imageAnalysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setTargetRotation(displayRotation)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { analysis ->
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            val ahora = System.currentTimeMillis()
                            // Si el sistema va muy rápido, saltamos cuadros para no trabar la UI
                            if (ahora - ultimoAnalisis < intervaloAnalisis) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            ultimoAnalisis = ahora
                            onAnalisis(imageProxy)
                        }
                    }

                val cameraSelector = CameraSelector.Builder()
                    .requireLensFacing(CameraSelector.LENS_FACING_FRONT)
                    .build()

                try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        preview,
                        imageAnalysis
                    )
                } catch (e: Exception) {
                    Log.e("CameraPreview", "Error bind", e)
                }
            }, executor)

            previewView
        },
        modifier = modifier
    )
    // CAMBIO 3: Matar el hilo cuando salimos de la pantalla
    DisposableEffect(Unit) {
        onDispose {
            cameraExecutor.shutdown()
        }
    }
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
// Analiza la luminancia DIRECTAMENTE del buffer para no trabar la cámara
@androidx.annotation.OptIn(ExperimentalGetImage::class)
private fun estaBienIluminado(imageProxy: ImageProxy): String {
    val plane = imageProxy.planes[0]
    val buffer = plane.buffer

    // NO creamos ByteArray ni arrays nuevos (Esto elimina el lag por Garbage Collection)

    var sumLum = 0L
    var count = 0

    // Saltamos píxeles agresivamente para velocidad (1 de cada 20)
    // Esto es suficiente para medir luz ambiental sin procesar millones de datos.
    val step = 20

    val width = imageProxy.width
    val height = imageProxy.height
    val pixelStride = plane.pixelStride
    val rowStride = plane.rowStride

    // Analizamos solo el centro (50% de la imagen) para ignorar esquinas oscuras
    val marginX = width / 4
    val marginY = height / 4

    // Lectura directa de memoria
    for (y in marginY until (height - marginY) step step) {
        val rowOffset = y * rowStride
        for (x in marginX until (width - marginX) step step) {
            // Acceso directo al buffer (ByteBuffer)
            val index = rowOffset + (x * pixelStride)

            if (index < buffer.capacity()) {
                // Convertimos byte a unsigned int (0-255)
                val lum = buffer.get(index).toInt() and 0xFF
                sumLum += lum
                count++
            }
        }
    }

    if (count == 0) return "Analizando..."

    val avgLum = sumLum / count.toDouble()

    // --- REGLAS DE LUZ PERMISIVAS ---

    // 1. Umbral Mínimo: Bajamos a 15.
    // Las cámaras modernas ven bien en oscuridad. Si hay 15 de luz, podemos trabajar.
    if (avgLum < 15) {
        return "Muy oscuro, acércate a la luz"
    }

    // 2. Umbral Máximo: Subimos a 240.
    // Solo avisamos si está literalmente "quemada" (blanco puro).
    if (avgLum > 240) {
        return "Demasiada luz, evita el sol directo"
    }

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
// CAMBIAMOS EL NOMBRE AQUÍ: de 'toBitmap' a 'convertirABitmapPropio'
fun ImageProxy.convertirABitmapPropio(): Bitmap? {
    val start = System.currentTimeMillis()
    Log.d("AURA_CONVERTER", "Inicio conversión PROPIA (Fix Samsung)") // Nuevo Log

    try {
        // 1. Obtener datos crudos (Usando la función de corrección manual)
        val nv21 = yuv420ThreePlanesToNV21(this.planes, this.width, this.height)

        // 2. Compresión
        val yuvImage = YuvImage(nv21, ImageFormat.NV21, this.width, this.height, null)
        val out = ByteArrayOutputStream()
        yuvImage.compressToJpeg(Rect(0, 0, this.width, this.height), 100, out)
        val imageBytes = out.toByteArray()

        // 3. Decodificación
        val bitmapRaw = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
        if (bitmapRaw == null) return null

        // --- 4. ROTACIÓN (EL PASO QUE FALTABA) ---
        // Obtenemos la rotación real de la imagen (suele ser 270 o 90 en selfie)
        val rotationDegrees = this.imageInfo.rotationDegrees

        val bitmapFinal = if (rotationDegrees != 0) {
            val matrix = android.graphics.Matrix()
            matrix.postRotate(rotationDegrees.toFloat())

            // Recreamos el bitmap rotado
            Bitmap.createBitmap(
                bitmapRaw,
                0, 0,
                bitmapRaw.width,
                bitmapRaw.height,
                matrix,
                true
            )
        } else {
            bitmapRaw
        }

        // Diagnóstico (Ahora sí debe coincidir con la realidad)
        /*
        val cx = bitmapFinal.width / 2
        val cy = bitmapFinal.height / 2
        val pixel = bitmapFinal.getPixel(cx, cy)
        val r = (pixel shr 16) and 0xFF
        val g = (pixel shr 8) and 0xFF
        val b = pixel and 0xFF
        Log.d("AURA_CONVERTER", " Conversión + Rotación ($rotationDegrees°). Centro: R=$r G=$g B=$b")
        */

        return bitmapFinal

    } catch (e: Exception) {
        Log.e("AURA_CONVERTER", " Error fatal en conversión", e)
        return null
    }
}

// Función auxiliar de limpieza (Sin cambios lógicos, solo funciona)
// Reemplaza TU función 'yuv420ThreePlanesToNV21' (al final del archivo) por esta:
private fun yuv420ThreePlanesToNV21(
    planes: Array<ImageProxy.PlaneProxy>,
    width: Int,
    height: Int
): ByteArray {
    val imageSize = width * height
    val out = ByteArray(imageSize + 2 * (imageSize / 4))

    val yBuffer = planes[0].buffer
    val uBuffer = planes[1].buffer
    val vBuffer = planes[2].buffer

    val rowStrideY = planes[0].rowStride
    val rowStrideUV = planes[1].rowStride
    val pixelStrideUV = planes[1].pixelStride

    // 1. Copiar Y (Brillo) - Esto no cambia
    var pos = 0
    if (rowStrideY == width) {
        yBuffer.get(out, 0, imageSize)
        pos = imageSize
    } else {
        for (row in 0 until height) {
            yBuffer.position(row * rowStrideY)
            yBuffer.get(out, pos, width)
            pos += width
        }
    }

    // 2. Copiar UV (Color)
    val uvHeight = height / 2
    val uvWidth = width / 2

    // Guardamos posiciones iniciales
    val vStart = vBuffer.position()
    val uStart = uBuffer.position()

    for (row in 0 until uvHeight) {
        val rowOffset = row * rowStrideUV
        for (col in 0 until uvWidth) {
            val pixelOffset = col * pixelStrideUV
            val index = rowOffset + pixelOffset

            // --- AQUÍ ESTÁ EL CAMBIO MÁGICO PARA SAMSUNG ---
            // Tu código original tenía: V primero, luego U.
            // Para arreglar la piel roja, invertimos el orden:

            val vByte = vBuffer.get(vStart + index)
            val uByte = uBuffer.get(uStart + index)

            out[pos++] = vByte // V (Rojo/Cr) VA PRIMERO
            out[pos++] = uByte // U (Azul/Cb) VA DESPUÉS
        }
    }
    return out
}
