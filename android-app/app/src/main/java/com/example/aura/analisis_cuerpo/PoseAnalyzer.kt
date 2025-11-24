package com.example.aura.features.analisiscorporal.data

import com.example.aura.features.analisiscorporal.domain.model.Proporciones
import com.google.mediapipe.tasks.components.containers.NormalizedLandmark
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseLandmark
import kotlin.math.hypot

object PoseAnalyzer {

    // === MediaPipe (PoseLandmarkerResult.landmarks().first()) ===
    fun calcularProporciones(landmarks: List<NormalizedLandmark>): Proporciones? {
        // índices BlazePose: 11=left shoulder, 12=right shoulder, 23=left hip, 24=right hip
        if (landmarks.size <= 24) return null

        val lShoulder = landmarks[11]
        val rShoulder = landmarks[12]
        val lHip = landmarks[23]
        val rHip = landmarks[24]

        val anchoHombros = dist(lShoulder.x(), lShoulder.y(), rShoulder.x(), rShoulder.y())
        val anchoCadera  = dist(lHip.x(),       lHip.y(),       rHip.x(),       rHip.y())
        if (anchoCadera <= 1e-6f) return null

        return Proporciones(
            hombros = anchoHombros,
            cintura = 0f, // la ingresará el usuario en la pantalla de cintura
            cadera  = anchoCadera,
            ratioHombroCadera = anchoHombros / anchoCadera
        )
    }

    // === (Opcional) Overload ML Kit, por compatibilidad con tu código anterior ===
    fun calcularProporcionesMlkit(pose: Pose): Proporciones? {
        val hombroIzq = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)?.position ?: return null
        val hombroDer = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)?.position ?: return null
        val caderaIzq = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)?.position ?: return null
        val caderaDer = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)?.position ?: return null

        val anchoHombros = dist(hombroIzq.x, hombroIzq.y, hombroDer.x, hombroDer.y)
        val anchoCadera  = dist(caderaIzq.x, caderaIzq.y, caderaDer.x, caderaDer.y)
        if (anchoCadera <= 1e-6f) return null

        return Proporciones(
            hombros = anchoHombros,
            cintura = 0f,
            cadera  = anchoCadera,
            ratioHombroCadera = anchoHombros / anchoCadera
        )
    }

    private fun dist(x1: Float, y1: Float, x2: Float, y2: Float): Float =
        hypot(x1 - x2, y1 - y2)
}
