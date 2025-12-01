package com.example.aura.analisis_cuerpo.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.clip

// Gradiente del botón con colores Aura
private val BotonGradient = Brush.horizontalGradient(
    colors = listOf(
        Color(0xFFC75AFB),
        Color(0xFF00C4FF)
    )
)

@Composable
fun CinturaScreen(
    foto: Bitmap,
    valor: String,
    onValorChange: (String) -> Unit,
    onCalcular: () -> Unit,
    onBackClick: () -> Unit
) {
    val isValid = valor.isNotBlank() && valor.toFloatOrNull() != null

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // Barra superior pequeña con botón de regreso
        topBar = {
            Surface(
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(start = 4.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        },
        bottomBar = {
            // Fondo del bottomBar igual que el resto (se adapta a modo claro/oscuro)
            Surface(
                color = MaterialTheme.colorScheme.background
            ) {
                Button(
                    onClick = onCalcular,
                    enabled = isValid,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent
                    ),
                    contentPadding = PaddingValues(),
                    shape = RoundedCornerShape(28.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = if (isValid) BotonGradient
                                else Brush.horizontalGradient(listOf(Color.Gray, Color.Gray)),
                                shape = RoundedCornerShape(28.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "Calcular Tipo de Cuerpo",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        val context = LocalContext.current

        // Cargamos la imagen de referencia desde assets/Medidas/Mcintura.png
        val referenciaBitmap = remember {
            context.assets.open("Medidas/Mcintura.jpeg").use { input ->
                BitmapFactory.decodeStream(input)
            }
        }

        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))

            // Gradiente del título ¡Excelente!
            val tituloGradient = Brush.horizontalGradient(
                colors = listOf(
                    Color(0xFFBF4BFF), // morado
                    Color(0xFF3EC5FF)  // azul
                )
            )

            Text(
                text = buildAnnotatedString {
                    withStyle(
                        style = SpanStyle(
                            brush = tituloGradient,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append("¡Excelente!")
                    }
                },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.Unspecified, // necesario para que se vea el brush
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                "Tu pose es perfecta. Solo falta un dato más.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(24.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .border(
                        width = 2.dp,
                        brush = BotonGradient,              // 🔹 mismo degradado Aura del botón
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(2.dp)                          // separa un poco la imagen del borde
                    .clip(RoundedCornerShape(14.dp))        // para que las esquinas de la foto sigan el borde
            ) {
                Image(
                    bitmap = foto.asImageBitmap(),
                    contentDescription = "Foto capturada",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )
            }

            Spacer(Modifier.height(32.dp))

            OutlinedTextField(
                value = valor,
                onValueChange = onValorChange,
                label = { Text("Medida de cintura (cm)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(16.dp))

            // Imagen de ayuda para la medida de cintura
            Image(
                bitmap = referenciaBitmap.asImageBitmap(),
                contentDescription = "Referencia de medición de cintura",
                modifier = Modifier
                    .fillMaxWidth(),          // mismo ancho que la caja de texto
                contentScale = ContentScale.FillWidth // escala al ancho manteniendo proporción
            )

            Spacer(Modifier.height(8.dp))

            // Leyenda de ayuda
            Text(
                text = "Guíate por la imagen: coloca la cinta métrica alrededor de la parte más estrecha de tu cintura, a la altura del ombligo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}
