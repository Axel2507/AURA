package com.example.aura.features.analisiscorporal.ui.screens

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.PermissionStatus
import com.google.accompanist.permissions.rememberPermissionState

// 🎨 Colores AURA exactos
private val Rosa = Color(0xFFFF5FB2)
private val Morado = Color(0xFFB37BFF)
private val Cian = Color(0xFF6FE7F7)
private val Fondo = Color.White

// 🌈 Degradado del botón inferior
private val GradienteBoton = Brush.horizontalGradient(
    listOf(Color(0xFFFF80AB), Color(0xFFB388FF), Color(0xFF80DEEA))
)

@OptIn(ExperimentalPermissionsApi::class)
@Composable
fun InstruccionesScreen(
    onIniciar: () -> Unit,
    onPermisoOk: () -> Unit
) {
    val permiso = rememberPermissionState(permission = Manifest.permission.CAMERA)
    val concedido = permiso.status == PermissionStatus.Granted

    LaunchedEffect(concedido) {
        if (concedido) onPermisoOk()
    }

    Scaffold(
        containerColor = Fondo,
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!concedido) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFDFDFE)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .border(1.dp, Color(0xFFEAEAEA), RoundedCornerShape(24.dp)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CameraAlt,
                                contentDescription = null,
                                tint = Rosa,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Permiso de Cámara",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black,
                                    fontSize = 15.sp
                                )
                                Text(
                                    "Necesitamos acceso a tu cámara para realizar el análisis. Tus fotos son privadas y seguras.",
                                    color = Color.Gray,
                                    fontSize = 13.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { permiso.launchPermissionRequest() },
                                shape = RoundedCornerShape(50),
                                border = ButtonDefaults.outlinedButtonBorder.copy(width = 1.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Rosa
                                ),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Text("Permitir", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            }
                        }
                    }
                }

                Button(
                    onClick = onIniciar,
                    enabled = concedido,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    shape = RoundedCornerShape(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                    contentPadding = PaddingValues()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = if (concedido) GradienteBoton else Brush.horizontalGradient(
                                    listOf(Color.LightGray, Color.Gray)
                                ),
                                shape = RoundedCornerShape(50.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Iniciar Análisis",
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Fondo)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp)
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Text(
                "Análisis de Tipo de Cuerpo",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Sigue estas instrucciones para obtener los resultados más precisos.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = Color.Gray,
                lineHeight = 18.sp
            )

            Spacer(Modifier.height(36.dp))

            // Muñeco principal centrado
            Box(
                modifier = Modifier
                    .size(85.dp)
                    .background(Rosa.copy(alpha = 0.15f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Man,
                    contentDescription = null,
                    tint = Rosa,
                    modifier = Modifier.size(55.dp)
                )
            }

            Spacer(Modifier.height(40.dp))
            Text(
                "Cómo prepararte",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black,
                modifier = Modifier.align(Alignment.Start)
            )
            Spacer(Modifier.height(18.dp))

            InstructionItem(Icons.Filled.Man, "Párate derecho", "Mantén una postura natural y relajada.", Rosa)
            InstructionItem(Icons.Filled.Checkroom, "Usa ropa ajustada", "Evita la ropa holgada para un análisis preciso.", Morado)
            InstructionItem(Icons.Filled.Image, "Elige un fondo neutro", "Un fondo de color sólido y sin desorden funciona mejor.", Cian)
            InstructionItem(Icons.Filled.Lightbulb, "Buena iluminación", "Asegúrate de que tu cuerpo esté bien iluminado de frente.", Rosa)

            Spacer(Modifier.height(70.dp))
        }
    }
}

@Composable
fun InstructionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconColor: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(iconColor.copy(alpha = 0.12f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.Black)
            Text(subtitle, fontSize = 13.sp, color = Color.Gray)
        }
    }
}
