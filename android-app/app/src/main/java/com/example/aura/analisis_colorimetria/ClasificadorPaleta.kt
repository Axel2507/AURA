package com.example.aura.analisis_colorimetria

import android.util.Log

class ClasificadorPaleta {

    data class AnalisisColor(
        val huePiel: Float,
        val luminanciaPiel: Float,
        val luminanciaPelo: Float,
        val luminanciaOjos: Float // ¡Ahora sí la vamos a usar!
    )

    fun clasificarEstacionUniversal(datos: AnalisisColor): String {
        Log.e("AURA_DEBUG", "=== CLASIFICACIÓN FINAL 4.0 (PRIORIDAD OJOS) ===")

        // 1. CORRECCIÓN DE HUE (Igual)
        val hueCorregido = if (datos.huePiel > 42f && datos.huePiel < 70f) {
            datos.huePiel - 20f
        } else {
            datos.huePiel
        }

        // --- ANÁLISIS DE RASGOS ---

        // A. PELO
        val esPeloClaroReal = datos.luminanciaPelo > 110f
        val esPeloMuyProfundo = datos.luminanciaPelo < 65f

        // B. OJOS (EL ANCLA)
        // < 65 es un café bastante oscuro o negro.
        val esOjoOscuro = datos.luminanciaOjos < 65f

        // C. CONTRASTE
        val diffPielPelo = datos.luminanciaPiel - datos.luminanciaPelo

        // 2. DEFINICIÓN DE CATEGORÍA "DEEP" (PROFUNDA) - AJUSTADA
        // Eres profundo si:
        // A. Tu pelo es naturalmente negro (<65).
        // B. OJO: Tienes ojos oscuros Y tu pelo no es rubio platino (<140).
        //    (Esto captura a los Otoños Profundos con balayage/luces).
        val esEstacionProfunda = esPeloMuyProfundo ||
                (esOjoOscuro && datos.luminanciaPelo < 140f)

        // 3. TEMPERATURA
        val esFrio = hueCorregido < 18f || hueCorregido > 350f

        // 4. ESTACIONES CLARAS (LIGHT) - EL VETO
        // Para ser Light, necesitas Pelo Claro Y NO TENER OJOS OSCUROS.
        // Aquí estaba el error: Tu pelo (133) activaba esto, pero tus ojos (48) deberían prohibirlo.
        val esEstacionClara = esPeloClaroReal && datos.luminanciaPiel > 130f && !esOjoOscuro


        // --- ÁRBOL DE DECISIÓN ---

        val resultado = if (esFrio) {
            // === RAMA FRÍA ===
            when {
                esEstacionClara -> "Verano Claro"

                // Invierno requiere alto contraste o profundidad total
                diffPielPelo > 130f && datos.luminanciaPiel > 180f -> "Invierno Brillante"
                esEstacionProfunda -> "Invierno Oscuro"

                else -> "Verano Suave"
            }
        } else {
            // === RAMA CÁLIDA ===
            when {
                // Solo entras aquí si tus ojos son claros/medios
                esEstacionClara -> "Primavera Clara"

                // Primavera Brillante: Contraste alto, pero sin la "pesadez" de los ojos oscuros
                !esPeloMuyProfundo && !esOjoOscuro && diffPielPelo > 115f -> "Primavera Brillante"

                // OTOÑO OSCURO (Aquí caerás tú ahora)
                // Tienes Ojos Oscuros (True) + Pelo < 140 (True) -> esEstacionProfunda = True.
                // Eres Cálido -> Caes directo aquí.
                esEstacionProfunda -> "Otoño Oscuro"

                // Si no eres profundo, pero hay contraste
                diffPielPelo > 60f -> "Otoño Verdadero"

                else -> "Otoño Suave"
            }
        }

        // Logs para que veas por qué tomó la decisión
        Log.d("AURA_DEBUG", "Rasgos: OjoOscuro=$esOjoOscuro | Pelo=${datos.luminanciaPelo} | Profundo=$esEstacionProfunda")

        return resultado
    }
}