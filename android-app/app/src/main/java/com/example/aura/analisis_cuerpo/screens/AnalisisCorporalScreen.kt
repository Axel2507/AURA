package com.example.aura.analisis_cuerpo.screens

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aura.analisis_cuerpo.AnalisisCorporalViewModel
import com.example.aura.analisis_cuerpo.AnalisisUiState
import com.example.aura.analisis_cuerpo.screens.CamaraScreen3D
import com.example.aura.analisis_cuerpo.screens.CinturaScreen
import com.example.aura.analisis_cuerpo.screens.InstruccionesScreen
import com.example.aura.analisis_cuerpo.screens.ResultadoScreen

@Composable
fun AnalisisCorporalScreen(
    viewModel: AnalisisCorporalViewModel = viewModel(),
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    Crossfade(targetState = uiState, label = "analisis-crossfade") { state ->
        when (state) {
            is AnalisisUiState.Instrucciones -> InstruccionesScreen(
                onBackClick = onBackClick,
                onIniciar = { viewModel.onIniciar() },
                onPermisoOk = { /* opcional */ }
            )

            is AnalisisUiState.Analizando -> CamaraScreen3D(
                onFotoCapturada = { bmp ->
                    viewModel.onFotoCapturada(bmp)
                },
                onMedidasDetectadas = { p ->
                    viewModel.onMedidasDetectadas(p)
                },
                onBackClick = onBackClick
            )

            is AnalisisUiState.Cintura -> {
                // CORRECCIÓN 1: Verificamos si la foto existe antes de mostrar la pantalla
                val fotoCapturada = state.foto
                if (fotoCapturada != null) {
                    var cinturaTexto by rememberSaveable { mutableStateOf("") }

                    CinturaScreen(
                        foto = fotoCapturada, // Ahora pasamos el Bitmap seguro
                        valor = cinturaTexto,
                        onValorChange = { nuevo -> cinturaTexto = nuevo },
                        onCalcular = { viewModel.onCalcular(cinturaTexto) },
                        onBackClick = onBackClick
                    )
                } else {
                    // Si por error no hay foto, mostramos carga o error temporal
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Procesando imagen...")
                    }
                }
            }

            is AnalisisUiState.Loading -> Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Analizando proporciones...", fontSize = 20.sp)
            }

            is AnalisisUiState.Resultado -> ResultadoScreen(
                info = state.info, // CORRECCIÓN 2: Pasamos el objeto 'info' completo
                onReiniciar = { viewModel.onReiniciar() },
                onFinalizar = {viewModel.onGuardar(onSuccess = onBackClick)}
            )

            is AnalisisUiState.Error -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Error: ${state.mensaje}",
                    color = Color.Red,
                    fontSize = 18.sp
                )
            }
        }
    }
}