package com.example.aura.analisis_colorimetria

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aura.analisis_colorimetria.AnalisisColorimetriaUiState.*

@Composable
fun AnalisisColorimetriaScreen(
    viewModel: AnalisisColorimetriaViewModel = viewModel(),
    onBackClick: () -> Unit
) {
    // Observa el estado del ViewModel. Cada vez que el estado cambia,
    // esta pantalla se "recompone" automáticamente.
    val uiState by viewModel.uiState.collectAsState()

    // Un 'when' decide qué pantalla mostrar
    when (val state = uiState) {
        is Instrucciones -> {
            PantallaInstrucciones(
                onComenzarClick = { viewModel.iniciarAnalisis() },
                onBackClick = onBackClick
            )
        }
        is Analizando -> {
            PantallaAnalisisVivo(
                mensajeGuia = state.mensajeGuia,
                onImagenCapturada = { face, bitmap ->
                    // Esta es la parte de "captura automática"
                    viewModel.procesarResultado(face, bitmap)
                },
                onMensajeGuiaActualizado = { mensaje ->
                    viewModel.actualizarMensajeGuia(mensaje)
                },
                onBackClick = onBackClick
            )
        }
        is Resultado -> {
            PantallaResultado(
                resultado = state,
                onGuardarClick = { viewModel.guardarResultado() },
                onReintentarClick = { viewModel.reintentar() },
                onBackClick = onBackClick
            )
        }
        is Error -> {
            // Puedes crear una pantalla de error simple
            Text("Error: ${state.mensaje}")
        }
    }
}


