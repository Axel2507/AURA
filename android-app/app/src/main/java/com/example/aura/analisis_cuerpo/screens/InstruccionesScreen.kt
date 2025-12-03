package com.example.aura.analisis_cuerpo.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InstruccionesScreen(
    onIniciar: () -> Unit,
    onPermisoOk: () -> Unit,
    onBackClick: () -> Unit,
    colorBotonBack: Color = MaterialTheme.colorScheme.onBackground
) {
    // 1. Permisos
    val cameraPermissionState = rememberPermissionState(Manifest.permission.CAMERA)
    val isPermissionGranted = cameraPermissionState.status.isGranted

    LaunchedEffect(isPermissionGranted) {
        if (isPermissionGranted) onPermisoOk()
    }

    // 2. Estilos IDÉNTICOS a Colorimetría
    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))
    }
    val colorMoradoAura = Color(0xFF8A2BE2)

    // 3. Estructura Scaffold con Fondo Degradado (Clave para la barra "invisible")
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { }, // Sin título para limpieza visual
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = colorBotonBack
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent // Barra transparente
                )
            )
        },
        bottomBar = {
            // Botón flotante estilizado
            Surface(
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.background
            ) {
                // Usamos el mismo estilo de botón degradado
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Button(
                        onClick = {
                            if (isPermissionGranted) onIniciar() else cameraPermissionState.launchPermissionRequest()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                        contentPadding = PaddingValues()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    brush = if (isPermissionGranted) gradientBrush else Brush.horizontalGradient(
                                        listOf(Color.Gray, Color.Gray)
                                    ),
                                    shape = RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "COMENZAR ANÁLISIS",
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        },
        modifier = Modifier.background(gradientBrush) // El degradado va AQUÍ, en el fondo global
    ) { paddingValues ->

        // 4. Contenido Principal (La "Hoja" blanca redondeada)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)) // Redondeo superior
                .background(MaterialTheme.colorScheme.background) // Fondo blanco
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Título con Gradiente (Estilo Colorimetría)
                Text(
                    text = "Análisis Corporal",
                    style = MaterialTheme.typography.displaySmall.copy(
                        brush = gradientBrush,
                        fontWeight = FontWeight.Bold
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Subtítulo
                Text(
                    text = "Descubre tu Tipo de Cuerpo",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorMoradoAura,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "La IA analizará tus proporciones para darte recomendaciones de moda exactas.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // Icono Central (Estilizado en un círculo suave)
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .background(colorMoradoAura.copy(alpha = 0.1f), shape = RoundedCornerShape(100)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccessibilityNew,
                        contentDescription = "Icono Cuerpo",
                        tint = colorMoradoAura,
                        modifier = Modifier.size(60.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                // Título de Sección
                Text(
                    text = "Cómo prepararte",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))

                // --- AQUÍ ESTÁ EL CAMBIO DE ICONOS ---
                // Usamos InstructionItemCard (igual a Colorimetría) en lugar de una lista simple
                InstructionItemCard(
                    icon = Icons.Filled.Accessibility,
                    title = "Párate derecho",
                    description = "Mantén una postura natural y brazos ligeramente separados."
                )
                Spacer(modifier = Modifier.height(12.dp))

                InstructionItemCard(
                    icon = Icons.Filled.Checkroom,
                    title = "Ropa ajustada",
                    description = "Evita ropa holgada para que la IA vea tu silueta real."
                )
                Spacer(modifier = Modifier.height(12.dp))

                InstructionItemCard(
                    icon = Icons.Filled.Wallpaper,
                    title = "Fondo neutro",
                    description = "Usa una pared lisa detrás de ti para evitar errores."
                )
                Spacer(modifier = Modifier.height(12.dp))

                InstructionItemCard(
                    icon = Icons.Filled.Lightbulb,
                    title = "Buena luz",
                    description = "Asegúrate de que no haya sombras fuertes sobre tu cuerpo."
                )

                // Advertencia de Permisos (Estilo Tarjeta)
                if (!isPermissionGranted) {
                    Spacer(modifier = Modifier.height(32.dp))
                    PermissionWarningCardStyled(
                        shouldShowRationale = cameraPermissionState.status.shouldShowRationale,
                        onRequestPermission = { cameraPermissionState.launchPermissionRequest() }
                    )
                }

                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

// --- COMPONENTES AUXILIARES (Copiados y adaptados de Colorimetría) ---

@Composable
fun InstructionItemCard(icon: ImageVector, title: String, description: String) {
    val colorMoradoAura = Color(0xFF8A2BE2)
    // Usamos Card para dar ese estilo de "caja" grisácea/elevada
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            // Color de fondo de la tarjeta (gris suave o según el tema)
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.3f)
        ),
        elevation = CardDefaults.cardElevation(0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // El icono va dentro de una cajita blanca redondeada
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorMoradoAura,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
@Composable
fun PermissionWarningCardStyled(
    shouldShowRationale: Boolean,
    onRequestPermission: () -> Unit
) {
    val context = LocalContext.current // Para abrir la Configuración
    val colorMoradoAura = Color(0xFF8A2BE2)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CameraAlt,
                    contentDescription = null,
                    tint = colorMoradoAura,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Permiso de Cámara",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (shouldShowRationale)
                            "Necesitamos acceso a tu cámara para realizar el análisis."
                        else
                            "Permiso denegado. Habilítalo desde la Configuración de la app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val gradient = Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))

            // --- ¡¡ESTA ES LA LÓGICA CORRECTA!! ---
            if (shouldShowRationale) {
                // Caso 1: El usuario negó, pero AÚN PODEMOS PREGUNTAR.
                // Mostramos "Permitir" y llamamos a launchPermissionRequest.
                GradientButton(
                    text = "Permitir",
                    gradient = gradient,
                    onClick = onRequestPermission // Lanza el diálogo de permisos
                )
            } else {
                // Caso 2: El usuario negó con "No volver a preguntar".
                // NO PODEMOS PREGUNTAR. Debemos enviarlo a Configuración.
                GradientButton(
                    text = "Habilitar Cámara",
                    gradient = gradient,
                    onClick = {
                        // Abre la Configuración de ESTA app
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    }
                )
            }
        }
    }
}
@Composable
private fun GradientButton(
    text: String,
    gradient: Brush,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        contentPadding = PaddingValues()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(gradient, shape = RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}