package com.example.aura.analisis_cuerpo.logic

import android.util.Log
import com.example.aura.analisis_cuerpo.logic.Proporciones
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.ranges.coerceAtLeast
import kotlin.ranges.rangeTo
import kotlin.text.format

class CalcularTipoCuerpoUseCase {

    companion object {
        // --- UMBRALES ANTRÓPOMETRICOS (en cm, se afinan después si quieres) ---
        private const val CINTURA_RELOJ_MAX = 70f   // cintura muy marcada
        private const val CINTURA_MEDIA_MAX = 85f   // cintura media

        // --- UMBRALES VISUALES (silueta normalizada 0–1) ---
        // diferencia mínima hombros–cadera para que uno "domine"
        private const val DELTA_DOMINANTE = 0.06f   // 6%

        // relación cintura / base (S,H) para considerar cintura muy marcada
        private const val WAIST_REL_MARKED = 0.75f  // < 75% de S/H -> marcada
        private const val WAIST_REL_SOFT   = 0.90f  // > 90% de S/H -> casi recta

        // --- RESPALDO SOLO CON POSE (sin silueta) ---
        private const val RATIO_INVERTED_MIN = 1.20f   // hombros > cadera de forma clara
        private const val RATIO_PEAR_MAX     = 0.85f   // cadera > hombros de forma clara
        private const val RATIO_SYMM_MIN     = 0.90f
        private const val RATIO_SYMM_MAX     = 1.10f
    }

    /**
     * Decide tipo de cuerpo usando:
     *
     * 1) Si hay silueta (segmentación):
     *    - shouldersWidthRatio / hipsWidthRatio / waistWidthRatio
     *    - cintura en cm (cinturaCm)
     *
     * 2) Si NO hay silueta:
     *    - ratioHombroCadera de la pose (MediaPipe)
     *    - cintura en cm (cinturaCm)
     *
     * Tipos que devolvemos:
     *  - "Triángulo invertido"
     *  - "Pera"
     *  - "Reloj de arena"
     *  - "Rectángulo"
     */
    operator fun invoke(proporciones: Proporciones, cinturaCm: Float): String {
        val sil = proporciones.silueta
        val ratioPose = proporciones.ratioHombroCadera

        if (cinturaCm <= 0f) {
            Log.w("TipoCuerpo", "Cintura inválida ($cinturaCm), devolviendo Rectángulo por seguridad")
            return "Rectángulo"
        }

        return if (sil != null) {
            // ======================================================
            // 1) CLASIFICACIÓN CON SILUETA (segmentación)
            // ======================================================
            val shoulders = sil.shouldersWidthRatio
            val hips = sil.hipsWidthRatio
            val waistW = sil.waistWidthRatio

            val diff = shoulders - hips
            val absDiff = abs(diff)

            val hombrosDominantes = diff >= DELTA_DOMINANTE
            val caderasDominantes = diff <= -DELTA_DOMINANTE
            val hombrosYCaderasSimilares = absDiff < DELTA_DOMINANTE

            // Relación cintura vs hombros/caderas en la silueta (0–1)
            val baseMin = min(shoulders, hips).coerceAtLeast(1e-3f)
            val baseMax = max(shoulders, hips).coerceAtLeast(1e-3f)

            val waistVsMin = waistW / baseMin
            val waistVsMax = waistW / baseMax

            val cinturaMuyMarcadaVisual = waistVsMin <= WAIST_REL_MARKED
            val cinturaPocoMarcadaVisual = waistVsMax >= WAIST_REL_SOFT

            val cinturaMuyMarcadaCm = cinturaCm <= CINTURA_RELOJ_MAX
            val cinturaMediaCm = cinturaCm in (CINTURA_RELOJ_MAX + 0.01f)..CINTURA_MEDIA_MAX

            val cinturaMuyMarcada = cinturaMuyMarcadaVisual || cinturaMuyMarcadaCm
            val cinturaMedia = !cinturaMuyMarcada && cinturaMediaCm

            Log.d(
                "TipoCuerpo",
                "USANDO SILUETA -> S=${"%.3f".format(shoulders)}, " +
                        "H=${"%.3f".format(hips)}, Wrel=${"%.3f".format(waistW)}, " +
                        "diff=${"%.3f".format(diff)}, " +
                        "waistVsMin=${"%.3f".format(waistVsMin)}, waistVsMax=${"%.3f".format(waistVsMax)}, " +
                        "cinturaCm=${"%.1f".format(cinturaCm)}, ratioPose=${"%.2f".format(ratioPose)}"
            )

            when {
                // ----------------------------------------
                // TRIÁNGULO INVERTIDO
                // ----------------------------------------
                // Hombros claramente mayores que caderas,
                // y la cintura no es extremadamente pequeña.
                hombrosDominantes && !cinturaMuyMarcada -> {
                    "Triángulo invertido"
                }

                // ----------------------------------------
                // RELOJ DE ARENA
                // ----------------------------------------
                // Hombros y caderas parecidos + cintura muy marcada (visual o en cm).
                hombrosYCaderasSimilares && cinturaMuyMarcada -> {
                    "Reloj de arena"
                }

                // ----------------------------------------
                // PERA
                // ----------------------------------------
                // Caderas claramente dominantes. La cintura puede ser media o muy marcada,
                // lo que cambia es el "matiz", pero la familia sigue siendo pera.
                caderasDominantes && (cinturaMedia || cinturaMuyMarcada) -> {
                    "Pera"
                }

                // Caderas dominantes aunque la cintura no ayude tanto -> sigue dominando abajo.
                caderasDominantes -> {
                    "Pera"
                }

                // ----------------------------------------
                // RECTÁNGULO
                // ----------------------------------------
                // Hombros y caderas parecidos y la cintura no se hunde mucho.
                hombrosYCaderasSimilares && !cinturaMuyMarcada && cinturaPocoMarcadaVisual -> {
                    "Rectángulo"
                }

                // Fallback con silueta: si aún así hombros > cadera -> Triángulo invertido
                hombrosDominantes -> {
                    "Triángulo invertido"
                }

                // Fallback final: lo demás lo tomamos como Rectángulo
                else -> {
                    "Rectángulo"
                }
            }
        } else {
            // ======================================================
            // 2) CLASIFICACIÓN SIN SILUETA (SOLO POSE + CINTURA)
            // ======================================================
            val ratio = ratioPose

            Log.d(
                "TipoCuerpo",
                "SIN SILUETA -> ratioPose=${"%.2f".format(ratio)}, cinturaCm=${"%.1f".format(cinturaCm)}"
            )

            when {
                // Triángulo invertido claro solo si hombros realmente dominan
                ratio >= RATIO_INVERTED_MIN -> {
                    "Triángulo invertido"
                }

                // Pera: caderas claramente mayores y cintura no enorme
                ratio <= RATIO_PEAR_MAX && cinturaCm <= CINTURA_MEDIA_MAX -> {
                    "Pera"
                }

                // Reloj de arena: hombros ≈ caderas y cintura muy marcada
                ratio in RATIO_SYMM_MIN..RATIO_SYMM_MAX &&
                        cinturaCm <= CINTURA_RELOJ_MAX -> {
                    "Reloj de arena"
                }

                // Resto: Rectángulo
                else -> {
                    "Rectángulo"
                }
            }
        }
    }
}
