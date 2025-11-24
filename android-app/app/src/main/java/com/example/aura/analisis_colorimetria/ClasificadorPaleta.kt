package com.example.aura.analisis_colorimetria

import android.util.Log
import kotlin.math.abs

class ClasificadorPaleta {

    data class AnalisisColor(
        val huePiel: Float,
        val luminanciaPiel: Float,
        val luminanciaPelo: Float,
        val luminanciaOjos: Float
    )

    fun clasificarEstacionUniversal(datos: AnalisisColor): String {
        Log.e("AURA_DEBUG", "================ INICIO CLASIFICACIÓN ================")
        Log.d("AURA_DEBUG", "1. DATOS CRUDOS:")
        Log.d("AURA_DEBUG", "   -> Hue Piel: ${datos.huePiel}°")
        Log.d("AURA_DEBUG", "   -> Lum Piel: ${datos.luminanciaPiel}")
        Log.d("AURA_DEBUG", "   -> Lum Pelo: ${datos.luminanciaPelo}")

        // --- 1. CÁLCULO DE VARIABLES ---

        // TEMPERATURA
        val esFrio = datos.huePiel < 20f || datos.huePiel > 335f

        // PROFUNDIDAD
        val esPielOscura = datos.luminanciaPiel < 120f
        val esPielMedia = datos.luminanciaPiel in 120f..190f
        val esPielClara = datos.luminanciaPiel > 190f

        // CONTRASTE (Ajustado para tu app)
        val deltaContraste = abs(datos.luminanciaPiel - datos.luminanciaPelo)
        val esAltoContraste = deltaContraste > 110f
        val esBajoContraste = deltaContraste < 50f

        // INTENSIDAD
        val esMuyCalido = datos.huePiel in 30f..50f
        val esMuyFrio = datos.huePiel in 340f..360f || datos.huePiel in 0f..15f

        // --- 2. ÁRBOL DE DECISIÓN (Nombres ajustados a tu Firebase) ---

        val resultado = if (esFrio) {
            when {
                // 1. INVIERNO BRILLANTE
                esAltoContraste -> "Invierno Brillante"

                // 2. INVIERNO OSCURO (Antes Profundo) - Coincide con 'invierno-oscuro'
                esPielOscura || (esPielMedia && datos.luminanciaPelo < 40f) -> "Invierno Oscuro"

                // 3. INVIERNO FRÍO
                esMuyFrio && !esBajoContraste -> "Invierno Frío"

                // 4. VERANO CLARO
                esPielClara && datos.luminanciaPelo > 120f -> "Verano Claro"

                // 5. VERANO FRÍO
                !esBajoContraste -> "Verano Frío"

                // 6. VERANO SUAVE
                else -> "Verano Suave"
            }
        } else {
            when {
                // 1. PRIMAVERA BRILLANTE
                esAltoContraste -> "Primavera Brillante"

                // 2. OTOÑO OSCURO (Antes Profundo) - Coincide con 'otono-oscuro'
                esPielOscura || (esPielMedia && datos.luminanciaPelo < 50f) -> "Otoño Oscuro"

                // 3. PRIMAVERA CLARA
                esPielClara && datos.luminanciaPelo > 130f -> "Primavera Clara"

                // 4. PRIMAVERA CÁLIDA
                esMuyCalido && datos.luminanciaPiel > 140f -> "Primavera Cálida"

                // 5. OTOÑO CÁLIDO
                esMuyCalido -> "Otoño Cálido"

                // 6. OTOÑO SUAVE
                else -> "Otoño Suave"
            }
        }

        Log.e("AURA_DEBUG", "RESULTADO FINAL: $resultado")
        return resultado
    }
}