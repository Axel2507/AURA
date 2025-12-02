

package com.example.aura.analisis_colorimetria

import androidx.compose.ui.graphics.Color
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestore

private val auth: FirebaseAuth = Firebase.auth
private val db: FirebaseFirestore = Firebase.firestore

sealed interface AnalisisColorimetriaUiState {
    object Instrucciones : AnalisisColorimetriaUiState

    data class Analizando(
        val mensajeGuia: String = "Centra tu rostro en el óvalo"
    ) : AnalisisColorimetriaUiState

    // --- MIRA LAS LÍNEAS NUEVAS AL FINAL DE ESTA CLASE ---
    data class Resultado(
        val estacion: String,
        val temperatura: String,
        val contraste: String,
        val colorPiel: Color,
        val colorOjos: Color,
        val colorCabello: Color,
        val estaGuardando: Boolean = false,
        val guardadoExitoso: Boolean = false,
        val errorAlGuardar: String? = null,
        val datosEstacion: EstacionDetallada? = null
    ) : AnalisisColorimetriaUiState

    data class Error(val mensaje: String) : AnalisisColorimetriaUiState

}
