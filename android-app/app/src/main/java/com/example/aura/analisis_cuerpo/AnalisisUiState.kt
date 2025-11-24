package com.example.aura.features.analisiscorporal.ui.state

import android.graphics.Bitmap

sealed interface AnalisisUiState {
    data object Instrucciones : AnalisisUiState
    data class Analizando(val mensaje: String) : AnalisisUiState
    data class Cintura(val foto: Bitmap, val valor: String) : AnalisisUiState
    data object Loading : AnalisisUiState
    data class Resultado(val tipo: String) : AnalisisUiState
    data class Error(val mensaje: String) : AnalisisUiState
}
