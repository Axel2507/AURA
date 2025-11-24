package com.example.aura.analisis_colorimetria

data class EstacionDetallada(
    val nombre: String = "",
    val accesorios: String = "",
    val wowColors: List<String> = emptyList(),
    // Usamos un Mapa para el maquillaje, tal como está en Firebase
    val Maquillaje: Map<String, String> = emptyMap(),
    val comoUsarla: String = "",
    val cabello: String = "",
    val ropa: String = "",
    val neutros: List<ColorData> = emptyList(),
    val estrellas: List<ColorData> = emptyList(),
    val evitar: List<ColorData> = emptyList()
    // NOTA: Si añadiste más campos (como "cabello", "ropa"),
    // ¡añádelos aquí también!
)
data class ColorData(
    val name: String = "",
    val hex: String = ""
)