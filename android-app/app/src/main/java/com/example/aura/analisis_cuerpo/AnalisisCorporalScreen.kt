package com.example.aura.features.analisiscorporal.ui

import android.graphics.Bitmap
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
import com.example.aura.features.analisiscorporal.domain.model.Proporciones
import com.example.aura.features.analisiscorporal.domain.usecase.CalcularTipoCuerpoUseCase
import com.example.aura.features.analisiscorporal.ui.screens.CamaraScreen3D
import com.example.aura.features.analisiscorporal.ui.screens.CinturaScreen
import com.example.aura.features.analisiscorporal.ui.screens.InstruccionesScreen
import com.example.aura.features.analisiscorporal.ui.screens.ResultadoScreen
import com.example.aura.features.analisiscorporal.ui.state.AnalisisUiState
import kotlin.text.replace
import kotlin.text.toFloatOrNull
import kotlin.text.trim

@Composable
fun AnalisisCorporalScreen() {
    // Navegación por estados YA existentes en tu proyecto
    var uiState by remember { mutableStateOf<AnalisisUiState>(AnalisisUiState.Instrucciones) }

    // Estado fuente-de-verdad en el padre
    var foto by remember { mutableStateOf<Bitmap?>(null) }
    var proporciones by remember { mutableStateOf<Proporciones?>(null) }
    var cinturaValor by rememberSaveable { mutableStateOf("") }

    val calcularTipo = remember { CalcularTipoCuerpoUseCase() }

    Crossfade(targetState = uiState, label = "analisis-crossfade") { state ->
        when (state) {

            is AnalisisUiState.Instrucciones -> InstruccionesScreen(
                onIniciar = {
                    // reset de sesión
                    foto = null
                    proporciones = null
                    cinturaValor = ""
                    uiState = AnalisisUiState.Analizando("Coloca el móvil a ~2 m y adopta la pose guía")
                },
                onPermisoOk = { /* opcional */ }
            )

            is AnalisisUiState.Analizando -> CamaraScreen3D(
                onFotoCapturada = { bmp: Bitmap ->
                    // Guardamos la foto y pasamos a pedir cintura
                    foto = bmp
                    uiState = AnalisisUiState.Cintura(bmp, cinturaValor)
                },
                // ⬅️ PEQUEÑO AJUSTE: conectar el callback para recibir proporciones
                onMedidasDetectadas = { p: Proporciones ->
                    proporciones = p
                }
            )

            is AnalisisUiState.Cintura -> CinturaScreen(
                foto = requireNotNull(foto),
                valor = cinturaValor,
                onValorChange = { nuevo -> cinturaValor = nuevo },
                onCalcular = {
                    val entrada = cinturaValor.trim().replace(',', '.')
                    val cinturaCm = entrada.toFloatOrNull()

                    if (cinturaCm == null || cinturaCm <= 0f) {
                        uiState = AnalisisUiState.Error("Ingresa una medida de cintura válida.")
                        return@CinturaScreen
                    }

                    val p = proporciones
                    if (p == null) {
                        uiState = AnalisisUiState.Error(
                            "Aún no se calcularon las proporciones desde la pose 3D."
                        )
                        return@CinturaScreen
                    }

                    uiState = AnalisisUiState.Loading
                    val tipo = calcularTipo(p, cinturaCm)
                    uiState = AnalisisUiState.Resultado(tipo)
                }
            )

            is AnalisisUiState.Loading -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                Text("Calculando…", fontSize = 20.sp)
            }

            is AnalisisUiState.Resultado -> ResultadoScreen(
                tipo = state.tipo,
                onReiniciar = {
                    foto = null
                    proporciones = null
                    cinturaValor = ""
                    uiState = AnalisisUiState.Instrucciones
                }
            )

            is AnalisisUiState.Error -> Box(
                Modifier.fillMaxSize().padding(16.dp),
                Alignment.Center
            ) {
                Text("Error: ${state.mensaje}", color = Color.Red, fontSize = 18.sp)
            }
        }
    }
}
