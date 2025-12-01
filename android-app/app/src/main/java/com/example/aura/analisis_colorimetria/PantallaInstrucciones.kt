package com.example.aura.analisis_colorimetria
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aura.R
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.ui.draw.clip

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PantallaInstrucciones(
    onComenzarClick: () -> Unit,
    onBackClick: () -> Unit
) {

    val cameraPermissionState = rememberPermissionState(
        permission = Manifest.permission.CAMERA
    )

    LaunchedEffect(Unit) {
        if (cameraPermissionState.status != PermissionStatus.Granted) {
            cameraPermissionState.launchPermissionRequest()
        }
    }

    val isPermissionGranted = cameraPermissionState.status.isGranted

    // Definimos los degradados y colores
    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))
    }
    val colorMoradoAura = Color(0xFF8A2BE2)

    // --- CAMBIO 2: ENVUELTO EN SCAFFOLD ---
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { }, // Sin título
                navigationIcon = { // <-- 1. Añadir el bloque lambda
                    IconButton(
                        onClick = onBackClick
                    ) { // <-- 3. Bloque de contenido del botón
                        Icon( // <-- El Icon AHORA SÍ ESTÁ DENTRO
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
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
        bottomBar = {
            // --- CAMBIO 3: MOVIMOS EL BOTÓN AL BOTTOMBAR ---
            Surface(
                modifier = Modifier, // Ya no necesita alignment
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.background
            ) {
                val buttonGradient = Brush.horizontalGradient(
                    colors = listOf(Color(0xFFC75AFB), Color(0xFF00C4FF))
                )
                Button(
                    onClick = onComenzarClick,
                    enabled = isPermissionGranted,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 24.dp)
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent
                    ),
                    contentPadding = PaddingValues()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = if (isPermissionGranted) buttonGradient else Brush.horizontalGradient(
                                    colors = listOf(Color.Gray, Color.Gray)
                                ),
                                shape = RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "COMENZAR ANÁLISIS",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        },
        modifier = Modifier.background(gradientBrush)
    ) { paddingValues ->
        // --- CAMBIO 4: EL CONTENIDO USA LOS PADDING DEL SCAFFOLD ---
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp) // <-- Esto da la responsividad en Tablets
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Título con Gradiente
                Text(
                    text = "Análisis de Colorimetría",
                    // Aplicamos el estilo y el brush directamente al TextStyle
                    style = MaterialTheme.typography.displaySmall.copy(
                        brush = gradientBrush,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(32.dp))
                // 2. Subtítulos
                Text(
                    text = "Descubre tu Paleta",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = colorMoradoAura, // Color Morado
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Sigue estas instrucciones para obtener los resultados más precisos.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 8.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))

                // 3. Imagen
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.caraanalisiscolorimetrico),
                        contentDescription = "Ilustración de rostro para análisis",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                // 4. "Cómo prepararte"
                Text(
                    text = "Cómo prepararte",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))

                // 5. Tarjetas de Instrucciones
                InstructionItemCard(
                    icon = Icons.Default.Lightbulb,
                    title = "Buena iluminación",
                    description = "Busca una luz natural y evita sombras en tu rostro."
                )
                Spacer(modifier = Modifier.height(12.dp)) // Espacio entre las tarjetas

                InstructionItemCard(
                    icon = Icons.Default.Face,
                    title = "Rostro despejado",
                    description = "Sin maquillaje, con expresión neutra y el cabello recogido."
                )
                Spacer(modifier = Modifier.height(12.dp))

                InstructionItemCard(
                    icon = Icons.Default.CameraAlt,
                    title = "Centra tu rostro",
                    description = "Retira los lentes y coloca tu cara dentro del marco."
                )
                Spacer(modifier = Modifier.height(12.dp))

                InstructionItemCard(
                    icon = Icons.Default.Stars,
                    title = "Fondo neutro",
                    description = "Ubícate frente a un fondo blanco o gris."
                )

                // 6. Bloque de Permiso (si es necesario)
                if (!isPermissionGranted) {
                    Spacer(modifier = Modifier.height(32.dp))
                    PermissionWarningCardStyled(
                        shouldShowRationale = cameraPermissionState.status.shouldShowRationale,
                        onRequestPermission = {
                            cameraPermissionState.launchPermissionRequest()
                        }
                    )
                }
                Spacer(modifier = Modifier.height(16.dp)) // Espacio final
            }
        }
    }
}


/**
 * Composable para cada item de instrucción
 */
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

/**
 * Tarjeta de advertencia de permisos estilizada
 * (Versión que siempre intenta pedir el permiso)
 */
/**
 * Tarjeta de advertencia de permisos estilizada
 * (Versión con la lógica de botones correcta)
 */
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

// He creado este Composable para no repetir el código del botón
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
