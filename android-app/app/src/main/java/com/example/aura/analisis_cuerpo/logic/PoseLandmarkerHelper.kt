package com.example.aura.analisis_cuerpo.logic

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.example.aura.analisis_cuerpo.logic.Proporciones
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarkerResult
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.apply
import kotlin.collections.firstNotNullOfOrNull
import kotlin.collections.firstOrNull
import kotlin.collections.isNotEmpty
import kotlin.io.readBytes
import kotlin.io.use
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.sqrt
import kotlin.run
import kotlin.runCatching
import kotlin.takeIf
import kotlin.text.trimIndent
import kotlin.to

class PoseLandmarkerHelper(private val context: Context) {

    companion object {
        private const val TAG = "POSE_HELPER"

        // Índices BlazePose
        private const val LEFT_SHOULDER = 11
        private const val RIGHT_SHOULDER = 12
        private const val LEFT_HIP = 23
        private const val RIGHT_HIP = 24
        private const val LEFT_ANKLE = 27
        private const val RIGHT_ANKLE = 28

        // Solo para LOG: qué tan rotada puede estar la pose
        private const val ANGULO_MAX_FRONTAL = 20f
    }

    @Volatile
    private var landmarker: PoseLandmarker? = null

    /** Carga el modelo desde assets, probando raíz y subcarpeta */
    private fun loadModelBuffer(): ByteBuffer {
        val candidates = listOf(
            "pose_landmarker_full.task",                          // raíz
            "pose_landmarker_full.task/pose_landmarker_full.task" // subcarpeta
        )
        val bytes = candidates.firstNotNullOfOrNull { path ->
            runCatching { context.assets.open(path).use { it.readBytes() } }.getOrNull()
        } ?: error(
            "No se encontró 'pose_landmarker_full.task' en assets (raíz ni subcarpeta)."
        )

        return ByteBuffer
            .allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .apply {
                put(bytes)
                rewind()
            }
    }

    /** Inicializa el landmarker en modo IMAGE (para bitmaps estáticos) */
    @Synchronized
    private fun initLandmarkerIfNeeded() {
        if (landmarker != null) return

        val baseOptions = BaseOptions.builder()
            .setModelAssetBuffer(loadModelBuffer())
            .build()

        val options = PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(baseOptions)
            .setRunningMode(RunningMode.IMAGE)
            .setMinPoseDetectionConfidence(0.5f)
            .setMinPosePresenceConfidence(0.5f)
            .build()

        landmarker = PoseLandmarker.createFromOptions(context, options)
        Log.d(TAG, "PoseLandmarker inicializado en modo IMAGE")
    }

    /**
     * Analiza un Bitmap y devuelve Proporciones (hombros, cintura aprox, cadera, ratio).
     * Devuelve null si no se detecta ninguna persona.
     */
    fun analyzeImage(bitmap: Bitmap): Proporciones? {
        initLandmarkerIfNeeded()

        val mpImage = BitmapImageBuilder(bitmap).build()
        val result: PoseLandmarkerResult = landmarker!!.detect(mpImage)

        val pose = result.landmarks().firstOrNull()?.takeIf { it.isNotEmpty() }
            ?: run {
                Log.w(TAG, "No se encontraron landmarks de pose en la imagen estática")
                return null
            }

        // Distancia 2D (ignoramos z para evitar ruido)
        fun dist2D(a: Int, b: Int): Float {
            val dx = pose[a].x() - pose[b].x()
            val dy = pose[a].y() - pose[b].y()
            return sqrt(dx * dx + dy * dy)
        }

        // Punto medio entre dos landmarks
        fun midPoint(a: Int, b: Int): Pair<Float, Float> {
            val mx = (pose[a].x() + pose[b].x()) / 2f
            val my = (pose[a].y() + pose[b].y()) / 2f
            return mx to my
        }

        // Ángulo de la línea AB en grados (solo LOG)
        fun angleDegrees(a: Int, b: Int): Float {
            val dx = pose[b].x() - pose[a].x()
            val dy = pose[b].y() - pose[a].y()
            val rad = atan2(dy, dx)
            return Math.toDegrees(rad.toDouble()).toFloat()
        }

        // ---- Medidas básicas en coordenadas normalizadas (0–1) ----
        val hombrosRaw = dist2D(LEFT_SHOULDER, RIGHT_SHOULDER)
        val caderaRaw  = dist2D(LEFT_HIP, RIGHT_HIP)

        // Altura aproximada: punto medio hombros -> punto medio tobillos
        val (sx, sy) = midPoint(LEFT_SHOULDER, RIGHT_SHOULDER)
        val (ax, ay) = midPoint(LEFT_ANKLE, RIGHT_ANKLE)
        val altura = sqrt((sx - ax) * (sx - ax) + (sy - ay) * (sy - ay))

        // Aproximación de altura de torso para sacar una "cintura" relativa
        val torsoIzq = dist2D(LEFT_SHOULDER, LEFT_HIP)
        val torsoDer = dist2D(RIGHT_SHOULDER, RIGHT_HIP)
        val cinturaRaw = ((torsoIzq + torsoDer) / 2f) * 0.6f

        // Normalizamos por altura para reducir efecto de zoom/distancia
        val factorAltura = if (altura > 1e-6f) altura else 1f
        val hombros = hombrosRaw / factorAltura
        val cadera  = caderaRaw / factorAltura
        val cintura = cinturaRaw / factorAltura

        // Ratio hombros/cadera
        val ratio = if (cadera > 1e-6f) hombros / cadera else 0f

        // ---- Logs de orientación ----
        val anguloHombros = angleDegrees(LEFT_SHOULDER, RIGHT_SHOULDER)
        val anguloCadera  = angleDegrees(LEFT_HIP, RIGHT_HIP)

        val poseNoFrontal =
            abs(anguloHombros) > ANGULO_MAX_FRONTAL || abs(anguloCadera) > ANGULO_MAX_FRONTAL

        if (poseNoFrontal) {
            Log.d(
                TAG,
                "Pose posiblemente no frontal (ángulo hombros=$anguloHombros, cadera=$anguloCadera)."
            )
        }

        // ---- Logs de medidas ----
        Log.d(
            TAG,
            """
            POSE (bitmap estático)
              hombrosRaw = $hombrosRaw
              caderaRaw  = $caderaRaw
              altura     = $altura
              torsoIzq   = $torsoIzq
              torsoDer   = $torsoDer
              cinturaRaw = $cinturaRaw
              factorAltura = $factorAltura
              -> hombrosNorm = $hombros
              -> caderaNorm  = $cadera
              -> cinturaNorm = $cintura
              -> ratioSH = $ratio
            """.trimIndent()
        )

        return Proporciones(
            hombros = hombros,
            cintura = cintura,   // relativa; la de cm viene del usuario
            cadera  = cadera,
            ratioHombroCadera = ratio
        )
    }

    fun close() {
        landmarker?.close()
        landmarker = null
        Log.d(TAG, "PoseLandmarker cerrado y recursos liberados")
    }
}
