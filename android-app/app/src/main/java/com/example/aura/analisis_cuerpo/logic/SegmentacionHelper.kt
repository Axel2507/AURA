package com.example.aura.analisis_cuerpo.logic

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenter
import com.google.mediapipe.tasks.vision.imagesegmenter.ImageSegmenterResult
import java.nio.ByteBuffer
import kotlin.ranges.coerceAtLeast
import kotlin.ranges.coerceIn
import kotlin.ranges.until
import kotlin.run

/**
 * Caja normalizada del cuerpo detectado por la segmentación.
 * Los valores van de 0f a 1f respecto al ancho/alto de la imagen.
 */
data class SegmentacionBodyBox(
    val xMinNorm: Float,
    val yMinNorm: Float,
    val xMaxNorm: Float,
    val yMaxNorm: Float
) {
    val widthNorm: Float get() = xMaxNorm - xMinNorm
    val heightNorm: Float get() = yMaxNorm - yMinNorm
}

/**
 * Medidas simplificadas de la silueta extraídas de la máscara de segmentación.
 * Todos los anchos están normalizados al ancho de la caja del cuerpo (0–1).
 */
data class BodyShapeFeatures(
    val shouldersWidthRatio: Float,
    val waistWidthRatio: Float,
    val hipsWidthRatio: Float,
    val thighsWidthRatio: Float,
    val box: SegmentacionBodyBox
)

/**
 * Envuelve MediaPipe ImageSegmenter usando el modelo selfie_segmenter.tflite.
 * No sustituye tu pipeline de pose: solo te da info extra de silueta.
 */
class SegmentacionHelper(private val context: Context) {

    @Volatile
    private var imageSegmenter: ImageSegmenter? = null

    // ---------- Inicialización ----------

    @Synchronized
    private fun initSegmenterIfNeeded() {
        if (imageSegmenter != null) return

        try {
            val baseOptions = BaseOptions.builder()
                // El modelo debe estar en app/src/main/assets/selfie_segmenter.tflite
                .setModelAssetPath(MODEL_PATH)
                .build()

            val options = ImageSegmenter.ImageSegmenterOptions.builder()
                .setBaseOptions(baseOptions)
                .setRunningMode(RunningMode.IMAGE)       // trabajamos con Bitmaps estáticos
                .setOutputCategoryMask(true)             // queremos la máscara de categorías
                .setOutputConfidenceMasks(false)
                .build()

            imageSegmenter = ImageSegmenter.createFromOptions(context, options)
            Log.d(TAG, "ImageSegmenter inicializado correctamente")
        } catch (e: Exception) {
            Log.e(TAG, "Error inicializando ImageSegmenter", e)
            imageSegmenter = null
        }
    }

    // ---------- API pública ----------

    /**
     * Analiza el bitmap y devuelve una caja normalizada del cuerpo (si se encontró).
     *
     * - Usa la máscara de categoría para localizar los píxeles de persona.
     * - No modifica tu flujo actual; sólo te da datos extras para depurar y mejorar.
     */
    fun estimateBodyBox(bitmap: Bitmap): SegmentacionBodyBox? {
        initSegmenterIfNeeded()

        val segmenter = imageSegmenter ?: run {
            Log.e(TAG, "ImageSegmenter no inicializado. ¿Está $MODEL_PATH en assets?")
            return null
        }

        val mpImage = BitmapImageBuilder(bitmap).build()

        val result: ImageSegmenterResult = try {
            segmenter.segment(mpImage)
        } catch (e: Exception) {
            Log.e(TAG, "Error ejecutando segmentación", e)
            return null
        }

        val maskOpt = result.categoryMask()
        if (!maskOpt.isPresent) {
            Log.w(TAG, "No se obtuvo categoryMask en la segmentación.")
            return null
        }

        val maskMpImage: MPImage = maskOpt.get()
        val (box, foregroundPixels) = computeBoundingBoxFromMask(maskMpImage)

        if (box == null) {
            Log.w(TAG, "La máscara no contiene píxeles de persona (foreground).")
            return null
        }

        Log.d(TAG, "Caja cuerpo: $box, pixeles cuerpo: $foregroundPixels")
        return box
    }

    /**
     * Igual que [estimateBodyBox] pero además calcula anchos relativos
     * en hombros / cintura / cadera / muslos a partir de la máscara.
     */
    fun estimateBodyFeatures(bitmap: Bitmap): BodyShapeFeatures? {
        initSegmenterIfNeeded()

        val segmenter = imageSegmenter ?: run {
            Log.e(TAG, "ImageSegmenter no inicializado. ¿Está $MODEL_PATH en assets?")
            return null
        }

        val mpImage = BitmapImageBuilder(bitmap).build()

        val result: ImageSegmenterResult = try {
            segmenter.segment(mpImage)
        } catch (e: Exception) {
            Log.e(TAG, "Error ejecutando segmentación (features)", e)
            return null
        }

        val maskOpt = result.categoryMask()
        if (!maskOpt.isPresent) {
            Log.w(TAG, "No se obtuvo categoryMask en la segmentación (features).")
            return null
        }

        val maskMpImage: MPImage = maskOpt.get()
        val (box, foregroundPixels) = computeBoundingBoxFromMask(maskMpImage)

        if (box == null) {
            Log.w(TAG, "La máscara no contiene píxeles de persona (features).")
            return null
        }

        val features = computeBodyShapeFeatures(maskMpImage, box)

        Log.d(
            TAG,
            "BodyShapeFeatures -> fgPixels=$foregroundPixels, " +
                    "shoulders=${features.shouldersWidthRatio}, " +
                    "waist=${features.waistWidthRatio}, " +
                    "hips=${features.hipsWidthRatio}, " +
                    "thighs=${features.thighsWidthRatio}"
        )

        return features
    }

    /**
     * Libera recursos cuando ya no uses la segmentación.
     * (Puedes llamarlo al cerrar la pantalla de análisis corporal).
     */
    @Synchronized
    fun close() {
        imageSegmenter?.close()
        imageSegmenter = null
    }

    // ---------- Lógica interna ----------

    /**
     * A partir de la máscara (MPImage) calculamos:
     *  - bounding box (min/max X,Y)
     *  - número de píxeles de foreground (por si quieres loguearlo)
     *
     * Para Selfie Segmenter:
     *  - label 0 suele ser fondo
     *  - label > 0 => persona
     */
    private fun computeBoundingBoxFromMask(
        maskMpImage: MPImage
    ): Pair<SegmentacionBodyBox?, Int> {

        val width = maskMpImage.width
        val height = maskMpImage.height

        if (width <= 0 || height <= 0) {
            Log.w(TAG, "computeBoundingBoxFromMask: tamaño de máscara inválido ($width x $height)")
            return Pair(null, 0)
        }

        // ByteBuffer con un byte por píxel
        val buffer: ByteBuffer = ByteBufferExtractor.extract(maskMpImage)
        buffer.rewind()

        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1
        var foregroundCount = 0

        for (y in 0 until height) {
            val rowOffset = y * width
            for (x in 0 until width) {
                val index = rowOffset + x
                val label: Int = buffer.get(index).toInt() and 0xFF  // 0..255

                // Consideramos foreground todo lo que no sea 0
                if (label != 0) {
                    foregroundCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < 0 || maxY < 0) {
            // No se encontró ningún píxel de persona
            return Pair(null, 0)
        }

        // Normalizamos la caja a [0,1]
        val xMinNorm = minX.toFloat() / width.toFloat()
        val xMaxNorm = (maxX + 1).toFloat() / width.toFloat()
        val yMinNorm = minY.toFloat() / height.toFloat()
        val yMaxNorm = (maxY + 1).toFloat() / height.toFloat()

        val box = SegmentacionBodyBox(
            xMinNorm = xMinNorm,
            yMinNorm = yMinNorm,
            xMaxNorm = xMaxNorm,
            yMaxNorm = yMaxNorm
        )

        return Pair(box, foregroundCount)
    }

    /**
     * Calcula anchos relativos (0–1) en varios niveles verticales dentro de la caja del cuerpo.
     * Niveles aproximados (desde la parte superior de la caja):
     *   - 0.20 -> hombros
     *   - 0.45 -> cintura
     *   - 0.70 -> cadera
     *   - 0.90 -> muslos
     */
    private fun computeBodyShapeFeatures(
        maskMpImage: MPImage,
        box: SegmentacionBodyBox
    ): BodyShapeFeatures {

        val width = maskMpImage.width
        val height = maskMpImage.height

        if (width <= 0 || height <= 0) {
            Log.w(TAG, "computeBodyShapeFeatures: tamaño de máscara inválido ($width x $height)")
            return BodyShapeFeatures(
                shouldersWidthRatio = 0f,
                waistWidthRatio = 0f,
                hipsWidthRatio = 0f,
                thighsWidthRatio = 0f,
                box = box
            )
        }

        val buffer: ByteBuffer = ByteBufferExtractor.extract(maskMpImage)
        buffer.rewind()

        // Caja en coordenadas de píxel (inclusive)
        val xMinBox = (box.xMinNorm * width).toInt().coerceIn(0, width - 1)
        val xMaxBox = (box.xMaxNorm * width).toInt()
            .coerceIn(xMinBox + 1, width) - 1 // inclusive

        val yMinBox = (box.yMinNorm * height).toInt().coerceIn(0, height - 1)
        val yMaxBox = (box.yMaxNorm * height).toInt()
            .coerceIn(yMinBox + 1, height) - 1 // inclusive

        val boxWidthPx = (xMaxBox - xMinBox + 1).toFloat().coerceAtLeast(1f)
        val boxHeightPx = (yMaxBox - yMinBox + 1).toFloat().coerceAtLeast(1f)

        fun widthAt(level: Float): Float {
            // Nivel vertical dentro de la caja (0=arriba, 1=abajo)
            val centerY = (yMinBox + level * (boxHeightPx - 1f))
                .toInt()
                .coerceIn(yMinBox, yMaxBox)
            val halfWindow = (boxHeightPx * 0.03f).toInt().coerceAtLeast(1) // ±3% de la altura

            val yStart = kotlin.comparisons.maxOf(yMinBox, centerY - halfWindow)
            val yEnd = kotlin.comparisons.minOf(yMaxBox, centerY + halfWindow)

            var minXFound = xMaxBox
            var maxXFound = xMinBox - 1

            for (y in yStart..yEnd) {
                val rowOffset = y * width
                for (x in xMinBox..xMaxBox) {
                    val index = rowOffset + x
                    val label: Int = buffer.get(index).toInt() and 0xFF
                    if (label != 0) {
                        if (x < minXFound) minXFound = x
                        if (x > maxXFound) maxXFound = x
                    }
                }
            }

            if (maxXFound < minXFound) return 0f
            val widthPx = (maxXFound - minXFound + 1).toFloat()
            return (widthPx / boxWidthPx).coerceIn(0f, 1f)
        }

        val shoulders = widthAt(0.20f)
        val waist = widthAt(0.45f)
        val hips = widthAt(0.70f)
        val thighs = widthAt(0.90f)

        return BodyShapeFeatures(
            shouldersWidthRatio = shoulders,
            waistWidthRatio = waist,
            hipsWidthRatio = hips,
            thighsWidthRatio = thighs,
            box = box
        )
    }

    companion object {
        private const val TAG = "SegmentacionHelper"
        private const val MODEL_PATH = "selfie_segmenter.tflite"
    }
}
