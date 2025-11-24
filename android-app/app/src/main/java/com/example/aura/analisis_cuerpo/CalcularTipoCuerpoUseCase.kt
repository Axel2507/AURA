package com.example.aura.features.analisiscorporal.domain.usecase

import com.example.aura.features.analisiscorporal.domain.model.Proporciones

class CalcularTipoCuerpoUseCase {
    operator fun invoke(proporciones: Proporciones, cinturaCm: Float): String {
        return when {
            proporciones.ratioHombroCadera > 1.05f -> "Triángulo Invertido"
            proporciones.ratioHombroCadera < 0.95f && cinturaCm < 80f -> "Pera"
            cinturaCm < 75f -> "Reloj de Arena"
            else -> "Rectángulo"
        }
    }
}
