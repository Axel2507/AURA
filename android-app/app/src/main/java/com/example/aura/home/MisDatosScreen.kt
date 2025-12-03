package com.example.aura.home

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisDatosScreen(
    onBackClick: () -> Unit,
    viewModel: MisDatosViewModel = viewModel(),
    colorBotonBack: Color = MaterialTheme.colorScheme.onBackground
) {
    val context = LocalContext.current

    // Observamos los estados de los campos
    val email by viewModel.email.collectAsState()
    val nombre by viewModel.nombre.collectAsState()
    val apellidos by viewModel.apellidos.collectAsState()
    val fechaNac by viewModel.fechaNac.collectAsState()
    val uiState by viewModel.uiState.collectAsState()

    // Escuchamos los "Toasts" del ViewModel
    LaunchedEffect(Unit) {
        viewModel.toastEvent.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    }

    // --- Colores consistentes para los TextField ---
    val colorMoradoFijo = Color(0xFF8A2BE2)
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colorMoradoFijo,
        focusedLeadingIconColor = colorMoradoFijo,
        focusedLabelColor = colorMoradoFijo,
        focusedTrailingIconColor = colorMoradoFijo,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    // --- Gradiente de AURA ---
    val gradientBrush = Brush.horizontalGradient(
        colors = listOf(Color(0xFFC75AFB), Color(0xFF00C4FF))
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        "Mis Datos",
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = colorBotonBack
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent // El fondo lo da el Box
                )
            )
        },
        // Hacemos que el fondo de la pantalla sea el gradiente
        modifier = Modifier.background(gradientBrush)
    ) { paddingValues ->

        // --- Contenido de la Pantalla ---
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (uiState == MisDatosUiState.Loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                // Contenido deslizable y centrado (para tablets)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp) // Responsivo para tablets
                            .padding(horizontal = 24.dp)
                    ) {
                        Spacer(modifier = Modifier.height(32.dp))

                        // --- Campo Email (No editable) ---
                        OutlinedTextField(
                            value = email,
                            onValueChange = {}, // No se puede cambiar
                            label = { Text("Email") },
                            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = false, // ¡Importante!
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // --- Campo Nombre ---
                        OutlinedTextField(
                            value = nombre,
                            onValueChange = { viewModel.onNombreChange(it) },
                            label = { Text("Nombre") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // --- Campo Apellidos ---
                        OutlinedTextField(
                            value = apellidos,
                            onValueChange = { viewModel.onApellidosChange(it) },
                            label = { Text("Apellidos") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        // --- Campo Fecha de Nacimiento ---
                        OutlinedTextField(
                            value = fechaNac,
                            onValueChange = { viewModel.onFechaNacChange(it) },
                            label = { Text("Fecha de nacimiento") },
                            placeholder = { Text("DD/MM/AAAA") },
                            leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = textFieldColors
                        )

                        Spacer(modifier = Modifier.height(32.dp))

                        // --- Botón Guardar Cambios ---
                        Button(
                            onClick = {
                                viewModel.onSaveDatosPersonales(nombre, apellidos, fechaNac)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .background(gradientBrush, RoundedCornerShape(12.dp)),
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent)
                        ) {
                            Text(
                                "Guardar Cambios",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // --- Botón Cambiar Contraseña ---
                        OutlinedButton(
                            onClick = { viewModel.onSendPasswordReset() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Text(
                                "Cambiar Contraseña",
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}