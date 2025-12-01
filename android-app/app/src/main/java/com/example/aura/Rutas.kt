package com.example.aura

// Archivo: Rutas.kt
sealed class Rutas(val ruta: String) {
    object Login : Rutas("login_screen")
    object Registro : Rutas("registro_screen")
    object AnalisisC : Rutas("analisis_c_screen")

    object Contran : Rutas("contra_n_screen")

    object Home : Rutas("home")
    object Profile : Rutas("profile")

    object Favorites : Rutas("favorites")
    object AnalisisB : Rutas("analisis_corporal")
    object Recomendaciones : Rutas("recomendaciones")
    object MisDatos : Rutas("mis_datos")
    object Historial : Rutas("historial")
    object ResultadoColor : Rutas("resultado_color/{analisisId}") {
        fun createRoute(analisisId: String) = "resultado_color/$analisisId"
    }
    object Loading : Rutas("loading_screen")
    object Splash : Rutas("splash_screen")
    object Favoritos : Rutas("favoritos")
}
