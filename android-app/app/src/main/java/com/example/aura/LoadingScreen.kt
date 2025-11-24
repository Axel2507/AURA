package com.example.aura

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.decode.GifDecoder

@Composable
fun LoadingScreen(mensaje: String = "Cargando...") {
    val isDarkTheme = isSystemInDarkTheme()

    // 🎨 Colores
    val backgroundColor = if (isDarkTheme) Color(0xFF121212) else Color(0xFFFAFAFA)
    val textColor = if (isDarkTheme) Color.White else Color(0xFF1A1A2E)

    // Color del neón (Morado)
    val neonColor = if (isDarkTheme) Color(0xFF8A2BE2) else Color(0xFF6C63FF)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // GIF
            val context = LocalContext.current
            val painter = rememberAsyncImagePainter(
                model = ImageRequest.Builder(context)
                    .data(R.drawable.loading_aura2) // Asegúrate de que este nombre sea correcto
                    .decoderFactory(GifDecoder.Factory())
                    .build()
            )

            Image(
                painter = painter,
                contentDescription = "Logo AURA Animado",
                modifier = Modifier.size(150.dp), // Ajusté un poco el tamaño
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(16.dp))

            // TEXTO CON EFECTO NEÓN (SOMBRA)
            Text(
                text = "AURA",
                style = TextStyle(
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor,
                    letterSpacing = 4.sp,
                    // ✨ AQUÍ ESTÁ EL EFECTO DE SOMBRA/NEÓN
                    shadow = Shadow(
                        color = neonColor,
                        offset = Offset(0f, 0f),
                        blurRadius = 20f // Cuanto más alto, más difuso el brillo
                    )
                )
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Mensaje
            Text(
                text = mensaje,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = textColor.copy(alpha = 0.7f)
            )
        }
    }
}