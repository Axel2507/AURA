package com.example.aura.analisis_cuerpo

import android.graphics.Bitmap
import com.example.aura.analisis_cuerpo.logica.InfoTipoCuerpo

sealed interface AnalisisUiState {
    // Pantalla de instrucciones inicial
    data object Instrucciones : AnalisisUiState

    // Pantalla de cámara detectando puntos
    // Lo cambiamos a 'object' porque el mensaje suele ser fijo en la UI
    data object Analizando : AnalisisUiState

    // Pantalla para pedir la medida de la cintura
    // Ojo: 'Bitmap?' con interrogación por si la foto falla, evitar crasheos
    data class Cintura(val foto: Bitmap?) : AnalisisUiState

    // Pantalla de carga (circulito girando)
    data object Loading : AnalisisUiState

    // Pantalla final
    // AQUÍ EL CAMBIO CLAVE: Recibe 'InfoTipoCuerpo' en vez de String
    data class Resultado(val info: InfoTipoCuerpo) : AnalisisUiState

    // Pantalla de error
    data class Error(val mensaje: String) : AnalisisUiState
}