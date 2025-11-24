package com.example.aura.analisis_colorimetria

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import android.util.Log
import kotlin.math.pow

class CorreccionColorimetrica {

    /**
     * PASO 1: Balance de Blancos (Ya lo tenías)
     */
    fun aplicarBalanceBlancosGrayWorld(bitmap: Bitmap): Bitmap {
        // ... (Mismo código de Gray World que te pasé antes, no cambies nada aquí) ...
        // Solo asegúrate de que devuelva el bitmap balanceado
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        var sumR = 0L; var sumG = 0L; var sumB = 0L; var count = 0
        for (pixel in pixels) {
            val r = AndroidColor.red(pixel)
            val g = AndroidColor.green(pixel)
            val b = AndroidColor.blue(pixel)
            if ((r+g+b)/3 in 20..240) {
                sumR += r; sumG += g; sumB += b; count++
            }
        }
        if (count == 0) return bitmap
        val avgR = sumR / count.toFloat(); val avgG = sumG / count.toFloat(); val avgB = sumB / count.toFloat()
        val avgGray = (avgR + avgG + avgB) / 3f
        val gainR = (avgGray / avgR).coerceIn(0.8f, 1.2f)
        val gainG = (avgGray / avgG).coerceIn(0.8f, 1.2f)
        val gainB = (avgGray / avgB).coerceIn(0.8f, 1.2f)

        val newPixels = IntArray(pixels.size)
        for (i in pixels.indices) {
            val r = AndroidColor.red(pixels[i]); val g = AndroidColor.green(pixels[i]); val b = AndroidColor.blue(pixels[i])
            val newR = (r * gainR).coerceIn(0f, 255f).toInt()
            val newG = (g * gainG).coerceIn(0f, 255f).toInt()
            val newB = (b * gainB).coerceIn(0f, 255f).toInt()
            newPixels[i] = AndroidColor.argb(AndroidColor.alpha(pixels[i]), newR, newG, newB)
        }
        return Bitmap.createBitmap(newPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * PASO NUEVO: Corrección Gamma
     * Aclara las zonas medias/oscuras sin quemar los blancos.
     * Vital para fotos con poca luz como la que me mostraste.
     */
    fun aplicarCorreccionGamma(bitmap: Bitmap, gamma: Float = 1.5f): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        // Pre-calcular tabla de gamma para velocidad
        val gammaTable = IntArray(256)
        for (i in 0..255) {
            gammaTable[i] = ((i / 255.0).pow(1.0 / gamma) * 255.0).toInt().coerceIn(0, 255)
        }

        val newPixels = IntArray(pixels.size)
        for (i in pixels.indices) {
            val alpha = AndroidColor.alpha(pixels[i])
            val r = gammaTable[AndroidColor.red(pixels[i])]
            val g = gammaTable[AndroidColor.green(pixels[i])]
            val b = gammaTable[AndroidColor.blue(pixels[i])]
            newPixels[i] = AndroidColor.argb(alpha, r, g, b)
        }
        return Bitmap.createBitmap(newPixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /**
     * FILTRO PIEL ACTUALIZADO:
     * Ahora rechaza tajantemente colores muy oscuros (Luminancia < 45).
     * Esto evitará que tu app diga que la piel es #0E0B0B.
     */
    fun filtrarMejoresPixelesPiel(coloresCrudos: List<Color>): List<Color> {
        val posiblesPiel = coloresCrudos.filter { esPielReal(it) }
        if (posiblesPiel.isEmpty()) return emptyList()
        return filtrarOutliersIQR(posiblesPiel)
    }

    private fun esPielReal(color: Color): Boolean {
        val r = (color.red * 255).toInt()
        val g = (color.green * 255).toInt()
        val b = (color.blue * 255).toInt()

        // 1. REGLA DE ORO: La piel no es negra pura.
        // Si el promedio RGB es menor a 45, es sombra o pelo, IGNORAR.
        val luminancia = (r + g + b) / 3
        if (luminancia < 45) return false

        // 2. Regla RGB básica: R > G > B (siempre en piel humana, incluso oscura)
        if (!(r > g && g > b)) return false

        // 3. YCbCr para matiz
        val cr = (0.500 * r - 0.419 * g - 0.081 * b + 128).toInt()
        val cb = (-0.169 * r - 0.331 * g + 0.500 * b + 128).toInt()

        return (cr in 133..173) && (cb in 77..127)
    }

    // (Mantén tus otras funciones: procesarColorOjos, procesarColorCabello, filtrarOutliersIQR igual que antes)
    fun procesarColorOjos(colores: List<Color>) = colores.filter {
        val lum = (it.red+it.green+it.blue)/3
        lum > 0.05f // Solo quitar negro absoluto
    }

    fun procesarColorCabello(colores: List<Color>) = colores.filter {
        val lum = (it.red+it.green+it.blue)/3
        lum < 0.9f // Quitar brillos extremos
    }

    private fun filtrarOutliersIQR(colores: List<Color>): List<Color> {
        if (colores.size < 5) return colores
        val luminosidades = colores.map { (it.red + it.green + it.blue) / 3f }
        val sorted = luminosidades.sorted()
        val q1 = sorted[(sorted.size * 0.25).toInt()]
        val q3 = sorted[(sorted.size * 0.75).toInt()]
        val iqr = q3 - q1
        val lowerBound = q1 - 1.5f * iqr
        val upperBound = q3 + 1.5f * iqr
        return colores.filterIndexed { index, _ -> luminosidades[index] in lowerBound..upperBound }
    }
}