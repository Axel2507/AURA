package com.example.aura.features.analisiscorporal.domain.mediapipe

import android.content.Context
import android.graphics.Bitmap
import com.example.aura.features.analisiscorporal.domain.model.Proporciones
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
import kotlin.math.sqrt
import kotlin.runCatching
import kotlin.takeIf

class PoseLandmarkerHelper(private val context: Context) {

    @Volatile
    private var landmarker: PoseLandmarker? = null

    /** Carga el modelo desde assets, probando raíz y subcarpeta */
    private fun loadModelBuffer(): ByteBuffer {
        val candidates = listOf(
            "pose_landmarker_full.task",                                  // raíz
            "pose_landmarker_full.task/pose_landmarker_full.task"         // subcarpeta
        )
        val bytes = candidates.firstNotNullOfOrNull { path ->
            runCatching { context.assets.open(path).use { it.readBytes() } }.getOrNull()
        } ?: error(
            "No se encontró 'pose_landmarker_full.task' en assets (raíz ni subcarpeta)."
        )

        return ByteBuffer
            .allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .apply { put(bytes); rewind() }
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
    }

    /**
     * Analiza un Bitmap y devuelve Proporciones (hombros, cintura aprox, cadera, ratio).
     * Devuelve null si no se detecta ninguna persona.
     */
    fun analyzeImage(bitmap: Bitmap): Proporciones? {
        initLandmarkerIfNeeded()
        val mpImage = BitmapImageBuilder(bitmap).build()
        val result: PoseLandmarkerResult = landmarker!!.detect(mpImage)

        val pose = result.landmarks().firstOrNull()?.takeIf { it.isNotEmpty() } ?: return null

        fun dist(a: Int, b: Int): Float {
            val dx = pose[a].x() - pose[b].x()
            val dy = pose[a].y() - pose[b].y()
            val dz = pose[a].z() - pose[b].z()
            return sqrt(dx * dx + dy * dy + dz * dz)
        }

        val hombros = dist(11, 12)               // LEFT_SHOULDER - RIGHT_SHOULDER
        val cadera  = dist(23, 24)               // LEFT_HIP - RIGHT_HIP
        val cintura = ((dist(11, 23) + dist(12, 24)) / 2f) * 0.6f   // aproximación

        val ratio = if (cadera > 0f) hombros / cadera else 0f

        return Proporciones(
            hombros = hombros,
            cintura = cintura,       // ojo: la cintura final la provee el usuario; esto es sólo guía
            cadera  = cadera,
            ratioHombroCadera = ratio
        )
    }

    fun close() {
        landmarker?.close()
        landmarker = null
    }
}
