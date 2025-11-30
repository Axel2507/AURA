package com.example.aura.analisis_cuerpo.logic

import com.example.aura.analisis_cuerpo.logic.BodyShapeFeatures

data class Proporciones(
    val hombros: Float,
    val cintura: Float,
    val cadera: Float,
    val ratioHombroCadera: Float,
    // Nueva: info de silueta (segmentación). Es opcional.
    var silueta: BodyShapeFeatures? = null
)
