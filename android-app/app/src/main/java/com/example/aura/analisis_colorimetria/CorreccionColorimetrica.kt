package com.example.aura.analisis_colorimetria

import androidx.compose.ui.graphics.Color

class CorreccionColorimetrica {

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