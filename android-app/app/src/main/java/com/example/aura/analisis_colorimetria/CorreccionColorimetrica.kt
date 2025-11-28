package com.example.aura.analisis_colorimetria

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import kotlin.math.max
import kotlin.math.min

class CorreccionColorimetrica {

    /**
     * 1. BALANCE DE BLANCOS "VIBRANTE"
     * En lugar de forzar gris (que mata la piel), solo corregimos si hay un tinte EXTREMO.
     * Si la foto está bien, la deja casi igual pero sube un poco la saturación.
     */
    fun aplicarBalanceBlancosGrayWorld(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var sumR = 0L; var sumG = 0L; var sumB = 0L; var count = 0

        // Muestreo rápido
        val step = 5
        for (i in pixels.indices step step) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            // Ignoramos extremos
            if ((r + g + b) / 3 in 20..245) {
                sumR += r; sumG += g; sumB += b; count++
            }
        }

        if (count == 0) return bitmap

        val avgR = sumR / count.toFloat()
        val avgG = sumG / count.toFloat()
        val avgB = sumB / count.toFloat()

        // Cuidado aquí: No forzamos al gris absoluto.
        // Solo equilibramos si un canal está MUY desviado (>20% de diferencia)
        val maxChannel = maxOf(avgR, avgG, avgB)

        // Ganancias suaves
        val gainR = (maxChannel / avgR).coerceIn(0.9f, 1.1f)
        val gainG = (maxChannel / avgG).coerceIn(0.9f, 1.1f)
        val gainB = (maxChannel / avgB).coerceIn(0.9f, 1.1f)

        val newPixels = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val alpha = (p shr 24) and 0xFF
            var r = ((p shr 16) and 0xFF) * gainR
            var g = ((p shr 8) and 0xFF) * gainG
            var b = (p and 0xFF) * gainB

            // --- TRUCO DEL EXPERTO: BOOST DE SATURACIÓN ---
            // Aumentamos la saturación un 10% aquí mismo para quitar lo "gris"
            // (Simplificado: alejamos los canales entre sí)
            val gray = (r + g + b) / 3
            r = gray + (r - gray) * 1.15f // 15% más saturación
            g = gray + (g - gray) * 1.15f
            b = gray + (b - gray) * 1.15f

            newPixels[i] = (alpha shl 24) or
                    (r.toInt().coerceIn(0, 255) shl 16) or
                    (g.toInt().coerceIn(0, 255) shl 8) or
                    b.toInt().coerceIn(0, 255)
        }

        return Bitmap.createBitmap(newPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * ELIMINAMOS LA CORRECCIÓN GAMMA.
     * Era la culpable de que tu pelo negro se viera gris.
     * Dejamos la función vacía o retornando el original por si la llamas en otro lado.
     */
    fun aplicarCorreccionGamma(bitmap: Bitmap, gamma: Float): Bitmap {
        return bitmap // ¡No hacemos nada! Dejamos el contraste natural.
    }

    /**
     * ESTRATEGIA PELO:
     * Si el pelo es oscuro, BUSCAMOS LO OSCURO.
     * Ignoramos el 50% más claro (brillos).
     */
    fun procesarColorCabello(colores: List<Color>): List<Color> {
        if (colores.isEmpty()) return emptyList()
        val ordenados = colores.sortedBy { (it.red + it.green + it.blue) }

        // Tomamos el 40% más oscuro.
        // Esto elimina el brillo de la lámpara pero deja suficiente data para ver el color.
        val puntoCorte = (colores.size * 0.20).toInt().coerceAtLeast(1)
        return ordenados.take(puntoCorte)
    }

    fun procesarColorOjos(colores: List<Color>): List<Color> {
        return colores.filter {
            val lum = (it.red + it.green + it.blue) / 3f
            lum < 0.7f // Quitar blanco del ojo
        }
    }
    /**
     * ESTRATEGIA "BUSCA LA LUZ":
     * La piel real es la que recibe luz. Las sombras y la barba ensucian el color.
     * Aquí ordenamos por brillo y tomamos solo la parte ILUMINADA.
     */
    fun filtrarMejoresPixelesPiel(coloresCrudos: List<Color>): List<Color> {
        if (coloresCrudos.isEmpty()) return emptyList()

        // 1. Filtrado de seguridad (Eliminar negros puros y blancos puros)
        val validos = coloresCrudos.filter {
            val lum = (it.red + it.green + it.blue) / 3f
            lum > 0.12f && lum < 0.95f
        }

        if (validos.isEmpty()) return coloresCrudos

        // 2. ORDENAR POR BRILLO (De Mayor a Menor)
        val ordenados = validos.sortedByDescending { (it.red + it.green + it.blue) }

        // 3. TOMAR EL 40% SUPERIOR (Los pómulos/frente iluminados)
        // Ignoramos el 60% de abajo (sombras, barba, cuello).
        val puntoCorte = (validos.size * 0.4).toInt().coerceAtLeast(1)

        return ordenados.take(puntoCorte)
    }
}