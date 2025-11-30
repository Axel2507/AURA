package com.example.aura.analisis_cuerpo.screens

import android.graphics.Bitmap
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.aura.analisis_cuerpo.logic.PoseAnalyzer
import com.example.aura.analisis_cuerpo.logic.BodyShapeFeatures
import com.example.aura.analisis_cuerpo.logic.PoseLandmarkerHelper
import com.example.aura.analisis_cuerpo.logic.SegmentacionBodyBox
import com.example.aura.analisis_cuerpo.logic.SegmentacionHelper
import com.example.aura.analisis_cuerpo.logic.Proporciones
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.math.sqrt
import android.graphics.BitmapFactory
import java.io.InputStream

@Composable
fun CamaraScreen3D(
    onFotoCapturada: (Bitmap) -> Unit,
    onMedidasDetectadas: (Proporciones) -> Unit = {},
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    // Helper de pose (modo IMAGE para el frame final)
    val poseHelper = remember { PoseLandmarkerHelper(context) }

    // Helper de segmentación (selfie_segmenter)
    val segmentacionHelper = remember { SegmentacionHelper(context) }

    // Últimas medidas de silueta (para debug / overlay en UI)
    var lastShapeFeatures by remember { mutableStateOf<BodyShapeFeatures?>(null) }

    // --------- Cargar modelo pose_landmarker_full.task ----------

    fun loadModelBytes(): ByteArray {
        val am = context.assets
        val candidates = listOf(
            "pose_landmarker_full.task/pose_landmarker_full.task",
            "pose_landmarker_full.task"
        )
        for (p in candidates) {
            try {
                am.open(p).use { return it.readBytes() }
            } catch (_: Throwable) {
            }
        }
        throw IllegalStateException("No se encontró pose_landmarker_full.task en assets.")
    }

    val baseOptions = remember {
        val bytes = loadModelBytes()
        val buf = ByteBuffer
            .allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
        buf.put(bytes)
        buf.rewind()
        BaseOptions.builder().setModelAssetBuffer(buf).build()
    }

    // --------- Holder thread-safe para el último resultado LIVE ----------

    class PoseResultHolder {
        @Volatile
        var lastResult: PoseLandmarkerResult? = null
    }

    val lastResultHolder = remember { PoseResultHolder() }

    // --------- Landmarkers (LIVE + IMAGE para referencias) ----------

    val landmarkerLive = remember {
        PoseLandmarker.createFromOptions(
            context,
            PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.LIVE_STREAM)
                .setMinPoseDetectionConfidence(0.5f)
                .setMinPosePresenceConfidence(0.5f)
                .setMinTrackingConfidence(0.5f)
                .setResultListener { r, _ ->
                    // Sólo actualizamos el holder, sin tocar estado Compose aquí
                    lastResultHolder.lastResult = r
                }
                .build()
        )
    }

    val landmarkerImage = remember {
        PoseLandmarker.createFromOptions(
            context,
            PoseLandmarker.PoseLandmarkerOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)
                .setMinPoseDetectionConfidence(0.5f)
                .setMinPosePresenceConfidence(0.5f)
                .build()
        )
    }

    // --------- Referencias de pose (assets/poses_referencia) ----------

    data class PoseRef(val name: String, val embedding: FloatArray)

    val referencias by produceState(initialValue = emptyList<PoseRef>(), landmarkerImage) {
        val out = mutableListOf<PoseRef>()
        try {
            val files = context.assets.list("poses_referencia")?.filter {
                it.endsWith(".png", true) ||
                        it.endsWith(".jpg", true) ||
                        it.endsWith(".jpeg", true)
            } ?: emptyList()

            files.forEach { fn ->
                context.assets.open("poses_referencia/$fn").use { inp ->
                    val bmp = BitmapFactory.decodeStream(inp) ?: return@forEach
                    val res = landmarkerImage.detect(BitmapImageBuilder(bmp).build())
                    val lm = res.landmarks().firstOrNull() ?: return@forEach
                    if (lm.isNotEmpty()) {
                        val emb = landmarksToEmbedding(
                            lm.map { Triple(it.x(), it.y(), it.z()) }
                        )
                        out += PoseRef(fn.substringBeforeLast('.'), emb)
                    }
                }
            }
        } catch (_: Throwable) {
        }
        value = out
    }

    // --------- CameraX ----------

    val cameraProvider = remember { ProcessCameraProvider.getInstance(context).get() }
    val previewView = remember { PreviewView(context) }
    val preview = remember {
        Preview.Builder().build().apply { setSurfaceProvider(previewView.surfaceProvider) }
    }
    var cameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }

    // --------- Estado de similitud y disparo automático (UI) ----------

    var bestName by remember { mutableStateOf<String?>(null) }
    var bestScore by remember { mutableStateOf(0f) }
    var holdMs by remember { mutableStateOf(0L) }
    var lastHoldStart by remember { mutableStateOf<Long?>(null) }

    var navigating by remember { mutableStateOf(false) }
    var pendingBmp by remember { mutableStateOf<Bitmap?>(null) }

    val threshold = 0.85f       // % de similitud con la pose guía
    val neededMs = 2_000L       // tiempo sosteniendo la pose

    val analyzer = remember(landmarkerLive, referencias) {
        ImageAnalysis.Builder()
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
    }

    // Analizador en background (live stream)
    LaunchedEffect(analyzer, referencias) {
        val executor = Executors.newSingleThreadExecutor()
        val refsSnapshot = referencias // lista normal, segura para usar en el hilo del analizador

        analyzer.setAnalyzer(executor) { proxy ->
            try {
                val frame = proxy.toBitmapYuv() ?: run {
                    proxy.close(); return@setAnalyzer
                }

                // Detectamos pose en tiempo real
                landmarkerLive.detectAsync(
                    BitmapImageBuilder(frame).build(),
                    System.currentTimeMillis()
                )

                val lm = lastResultHolder.lastResult?.landmarks()?.firstOrNull()
                if (!refsSnapshot.isNullOrEmpty() && lm != null && lm.isNotEmpty()) {
                    val embLive = landmarksToEmbedding(
                        lm.map { Triple(it.x(), it.y(), it.z()) }
                    )

                    var localBest = 0f
                    var localName: String? = null
                    refsSnapshot.forEach { ref ->
                        val s = similarity(embLive, ref.embedding)
                        if (s > localBest) {
                            localBest = s
                            localName = ref.name
                        }
                    }

                    val now = System.currentTimeMillis()

                    // Actualizamos estado y lógica de disparo en el hilo principal
                    scope.launch {
                        if (navigating) return@launch

                        bestScore = localBest
                        bestName = localName

                        if (localBest >= threshold) {
                            if (lastHoldStart == null) lastHoldStart = now
                            holdMs = now - (lastHoldStart ?: now)

                            if (holdMs >= neededMs) {
                                // Disparo "virtual" con el frame actual
                                navigating = true
                                pendingBmp = frame

                                runCatching { analyzer.clearAnalyzer() }
                                runCatching { cameraProvider.unbindAll() }
                                runCatching { landmarkerLive.close() }
                            }
                        } else {
                            lastHoldStart = null
                            holdMs = 0L
                        }
                    }
                } else {
                    scope.launch {
                        bestScore = 0f
                        bestName = null
                        lastHoldStart = null
                        holdMs = 0L
                    }
                }
            } catch (_: Throwable) {
            } finally {
                proxy.close()
            }
        }
    }

    // Bind / Unbind cámara
    DisposableEffect(cameraSelector) {
        cameraProvider.unbindAll()
        cameraProvider.bindToLifecycle(lifecycle, cameraSelector, preview, analyzer)
        onDispose {
            runCatching { analyzer.clearAnalyzer() }
            runCatching { cameraProvider.unbindAll() }
        }
    }

    // Cierre de helpers al salir de esta pantalla
    DisposableEffect(Unit) {
        onDispose {
            runCatching { landmarkerLive.close() }
            runCatching { landmarkerImage.close() }
            runCatching { poseHelper.close() }
            runCatching { segmentacionHelper.close() }
        }
    }

    // --------- UI ----------

    Box(Modifier.fillMaxSize()) {
        AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
                .background(Color.Black.copy(alpha = 0.55f), shape = CircleShape)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Coincidencia: ${(bestScore * 100).toInt()}% ${bestName?.let { "($it)" } ?: ""}",
                color = if (bestScore >= threshold) Color(0xFF00E676) else Color.White
            )
            if (bestScore >= threshold) {
                LinearProgressIndicator(
                    progress = { min(1f, holdMs.toFloat() / neededMs.toFloat()) },
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(6.dp),
                    trackColor = Color.DarkGray,
                    color = Color(0xFF00E676)
                )
            }

            // Overlay de debug con las medidas de silueta (0–100%)
            lastShapeFeatures?.let { f ->
                Text(
                    text = "H:${(f.shouldersWidthRatio * 100).toInt()}  " +
                            "C:${(f.waistWidthRatio * 100).toInt()}  " +
                            "Ca:${(f.hipsWidthRatio * 100).toInt()}  " +
                            "Mu:${(f.thighsWidthRatio * 100).toInt()}",
                    color = Color.LightGray
                )
            }
        }

        IconButton(
            onClick = {
                cameraSelector =
                    if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA)
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    else
                        CameraSelector.DEFAULT_BACK_CAMERA
            },
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(24.dp)
                .size(56.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Cached,
                contentDescription = "Cambiar cámara",
                tint = Color.White
            )
        }
    }

    // --------- Navegación segura + SEGMENTACIÓN + POSE ESTÁTICA ----------

    LaunchedEffect(navigating, pendingBmp) {
        if (navigating && pendingBmp != null) {
            val bmp = pendingBmp!!

            // 1) Segmentación + medición de silueta + recorte del cuerpo
            val fromSegmentation: Proporciones? = try {
                val features = segmentacionHelper.estimateBodyFeatures(bmp)
                lastShapeFeatures = features   // para overlay en UI

                features?.let {
                    Log.d(
                        "CamaraScreen3D",
                        "BodyShape -> shoulders=${it.shouldersWidthRatio}, " +
                                "waist=${it.waistWidthRatio}, " +
                                "hips=${it.hipsWidthRatio}, " +
                                "thighs=${it.thighsWidthRatio}"
                    )
                }

                val bmpForPose = if (features?.box != null) {
                    bmp.cropToBox(features.box)
                } else {
                    bmp
                }

                // Obtenemos proporciones desde pose (estática)…
                val p: Proporciones? = poseHelper.analyzeImage(bmpForPose)

                // …y le adjuntamos la info de silueta para el UseCase
                if (p != null) {
                    p.silueta = features
                }

                p
            } catch (e: Exception) {
                Log.e("CamaraScreen3D", "Error segmentando / analizando imagen estática", e)
                null
            }

            // 2) Respaldo: usamos el último resultado LIVE si lo anterior fue nulo
            val finalProporciones: Proporciones? = fromSegmentation ?: run {
                val lm = lastResultHolder.lastResult?.landmarks()?.firstOrNull()
                if (lm != null && lm.isNotEmpty()) {
                    PoseAnalyzer.calcularProporciones(lm)?.also { pLive ->
                        // También ligamos la última silueta si existe
                        if (lastShapeFeatures != null) {
                            pLive.silueta = lastShapeFeatures
                        }
                    }
                } else {
                    null
                }
            }

            if (finalProporciones != null) {
                Log.d(
                    "CamaraScreen3D",
                    "Proporciones finales -> " +
                            "hombros=${finalProporciones.hombros}, " +
                            "cintura=${finalProporciones.cintura}, " +
                            "cadera=${finalProporciones.cadera}, " +
                            "ratio=${finalProporciones.ratioHombroCadera}, " +
                            "silueta=${finalProporciones.silueta}"
                )
                onMedidasDetectadas(finalProporciones)
            } else {
                Log.w("CamaraScreen3D", "No se pudieron calcular proporciones (IMAGE + LIVE)")
            }

            // Navega a pantalla de cintura con la foto original
            onFotoCapturada(bmp)
        }
    }
}

/** ImageProxy -> Bitmap */
private fun ImageProxy.toBitmapYuv(): Bitmap? {
    if (format != ImageFormat.YUV_420_888 || planes.size < 3) return null

    val y = planes[0].buffer
    val u = planes[1].buffer
    val v = planes[2].buffer

    val ySize = y.remaining()
    val uSize = u.remaining()
    val vSize = v.remaining()

    val nv21 = ByteArray(ySize + uSize + vSize)
    y.get(nv21, 0, ySize)
    v.get(nv21, ySize, vSize)
    u.get(nv21, ySize + vSize, uSize)

    val yuv = YuvImage(nv21, ImageFormat.NV21, width, height, null)
    val out = ByteArrayOutputStream()
    yuv.compressToJpeg(Rect(0, 0, width, height), 90, out)
    val bytes = out.toByteArray()
    var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null

    val rot = imageInfo.rotationDegrees
    if (rot != 0) {
        val m = Matrix().apply { postRotate(rot.toFloat()) }
        bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }
    return bmp
}

/** Recorta usando caja normalizada [0,1]x[0,1] */
private fun Bitmap.cropToBox(box: SegmentacionBodyBox): Bitmap {
    val w = width
    val h = height
    if (w <= 0 || h <= 0) return this

    val left = (box.xMinNorm * w).toInt().coerceIn(0, w - 1)
    val top = (box.yMinNorm * h).toInt().coerceIn(0, h - 1)
    val right = (box.xMaxNorm * w).toInt().coerceIn(left + 1, w)
    val bottom = (box.yMaxNorm * h).toInt().coerceIn(top + 1, h)

    val cropWidth = right - left
    val cropHeight = bottom - top
    if (cropWidth <= 0 || cropHeight <= 0) return this

    return Bitmap.createBitmap(this, left, top, cropWidth, cropHeight)
}

/* ===== Embedding + similitud para comparación de pose ===== */

private fun landmarksToEmbedding(points: List<Triple<Float, Float, Float>>): FloatArray {
    if (points.isEmpty()) return FloatArray(0)

    val center = if (points.size > 24) {
        val l = points[23]; val r = points[24]
        Triple((l.first + r.first) / 2f, (l.second + r.second) / 2f, (l.third + r.third) / 2f)
    } else {
        val cx = points.sumOf { it.first.toDouble() }.toFloat() / points.size
        val cy = points.sumOf { it.second.toDouble() }.toFloat() / points.size
        val cz = points.sumOf { it.third.toDouble() }.toFloat() / points.size
        Triple(cx, cy, cz)
    }

    val scale = listOf(11, 12, 23, 24).filter { it < points.size }
        .map { dist3(points[it], center) }
        .ifEmpty { points.map { dist3(it, center) } }
        .average().toFloat().coerceAtLeast(1e-3f)

    val out = FloatArray(points.size * 3)
    var i = 0
    points.forEach {
        out[i++] = (it.first - center.first) / scale
        out[i++] = (it.second - center.second) / scale
        out[i++] = (it.third - center.third) / scale
    }
    return out
}

private fun dist3(a: Triple<Float, Float, Float>, b: Triple<Float, Float, Float>): Float {
    val dx = a.first - b.first
    val dy = a.second - b.second
    val dz = a.third - b.third
    return sqrt(dx * dx + dy * dy + dz * dz)
}

private fun similarity(a: FloatArray, b: FloatArray): Float {
    if (a.isEmpty() || b.isEmpty()) return 0f
    val n = min(a.size, b.size)
    var mse = 0f
    for (i in 0 until n) {
        val d = a[i] - b[i]; mse += d * d
    }
    mse /= n
    return (1f / (1f + mse)).coerceIn(0f, 1f)
}
