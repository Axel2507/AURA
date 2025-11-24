package com.example.aura.analisis_colorimetria

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
// ¡Importamos TODOS los sub-componentes de tu PantallaResultado.kt!
import com.example.aura.analisis_colorimetria.*


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultadoColorScreen(
    onBackClick: () -> Unit
) {
    // Creamos el ViewModel con el Factory
    val viewModel: ResultadoColorViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsState()

    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))
    }
    val colorMoradoAura = Color(0xFF8A2BE2)

    Scaffold(
        topBar = {
            // --- ¡Barra superior con botón de regreso! ---
            CenterAlignedTopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent
                )
            )
        },
        modifier = Modifier.background(gradientBrush)
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.background)
        ) {

            // Reaccionamos al estado del ViewModel
            when (val state = uiState) {
                is ResultadoColorUiState.Loading -> { // Estado de Carga
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                is ResultadoColorUiState.Error -> {
                    Text(
                        text = "Error: ${state.message}",
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(24.dp),
                        textAlign = TextAlign.Center
                    )
                }
                is ResultadoColorUiState.Success -> {
                    // --- ¡ÉXITO! ---
                    // Re-implementamos el LazyColumn de 'PantallaResultado'
                    // PERO quitamos los botones.
                    val datosFirebase = state.datosEstacion
                    val estacionFormateada = state.estacion.replace("-", " ")

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Column(
                                modifier = Modifier
                                    .widthIn(max = 600.dp) // Responsivo
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                Spacer(modifier = Modifier.height(40.dp))

                                Text(
                                    text = "Tu Resultado",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        brush = gradientBrush,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    textAlign = TextAlign.Center
                                )

                                // --- Reutilizamos tus Composables ---
                                EstacionDisplay(
                                    estacion = estacionFormateada,
                                    color = colorMoradoAura
                                )

                                // ¡Mostramos los tonos detectados que guardamos!
                                TusTonosCard(
                                    colorPiel = state.colorPiel,
                                    colorOjos = state.colorOjos,
                                    colorCabello = state.colorCabello
                                )

                                // ¡El nombre de esta función debe coincidir con el de PantallaResultado.kt!
                                // Asegúrate de que no sea 'private'
                                PaletaDigitalCard(
                                    neutros = datosFirebase.neutros,
                                    estrellas = datosFirebase.estrellas,
                                    comoUsarla = datosFirebase.comoUsarla
                                )

                                ColoresAEvitarCard(colores = datosFirebase.evitar)

                                GuiaDeAplicacionCard(
                                    maquillaje = datosFirebase.Maquillaje["labial"] ?: "Sin datos",
                                    cabello = datosFirebase.cabello,
                                    accesorios = datosFirebase.accesorios,
                                    ropa = datosFirebase.ropa
                                )

                                // --- ¡BOTONES ELIMINADOS! ---
                                // (Ya no llamamos a BotonesDeAccion)

                                Spacer(modifier = Modifier.height(20.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}