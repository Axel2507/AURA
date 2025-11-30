package com.example.aura.analisis_cuerpo.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aura.analisis_cuerpo.logica.InfoTipoCuerpo

@Composable
fun ResultadoScreen(
    info: InfoTipoCuerpo, // Recibimos el objeto completo
    onReiniciar: () -> Unit,
    onFinalizar: () -> Unit
) {
    // Estilos visuales (Degradado Aura)
    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))
    }
    val colorMoradoAura = Color(0xFF8A2BE2)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBrush)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 40.dp) // Espacio arriba
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(Color.White)
                .padding(24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Título
            Text(
                text = "Tu Tipo de Cuerpo es:",
                style = MaterialTheme.typography.titleMedium,
                color = Color.Gray
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Nombre del Cuerpo (Ej: Triángulo Invertido)
            Text(
                text = info.titulo,
                style = MaterialTheme.typography.headlineMedium.copy(
                    brush = gradientBrush,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Icono o Imagen representativa
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(colorMoradoAura.copy(alpha = 0.1f), shape = RoundedCornerShape(50.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Star, // Puedes cambiar esto por una imagen específica si tienes
                    contentDescription = null,
                    tint = colorMoradoAura,
                    modifier = Modifier.size(50.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Tarjeta de Descripción
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = "Descripción",
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(text = info.descripcion, color = Color.DarkGray)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Sección de Recomendaciones
            Text(
                text = "Recomendaciones de Moda",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colorMoradoAura,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Lista dinámica de recomendaciones
            info.recomendaciones.forEach { rec ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF00C4FF), // Azulito cyan
                        modifier = Modifier.size(20.dp).padding(top = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(text = rec, fontSize = 15.sp, color = Color.Black)
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            // Botones de acción
            Button(
                onClick = onFinalizar,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colorMoradoAura)
            ) {
                Text("Guardar y Salir")
            }

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(onClick = onReiniciar) {
                Text("Realizar otro análisis", color = Color.Gray)
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}