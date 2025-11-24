package com.example.aura.features.analisiscorporal.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.text.isNotBlank
import kotlin.text.toFloatOrNull

private val BotonGradient = Brush.horizontalGradient(
    colors = listOf(Color(0xFFFF4081), Color(0xFF9C27B0), Color(0xFF00BCD4))
)

@Composable
fun CinturaScreen(
    foto: Bitmap,
    valor: String,
    onValorChange: (String) -> Unit,
    onCalcular: () -> Unit
) {
    val isValid = valor.isNotBlank() && valor.toFloatOrNull() != null

    Scaffold(
        bottomBar = {
            Button(
                onClick = onCalcular,
                enabled = isValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                shape = RoundedCornerShape(28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (isValid) BotonGradient
                            else Brush.horizontalGradient(listOf(Color.Gray, Color.Gray)),
                            RoundedCornerShape(28.dp)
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
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(32.dp))
            Text("Excelente!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Tu pose es perfecta. Solo falta un dato más.")
            Spacer(Modifier.height(24.dp))

            Image(
                bitmap = foto.asImageBitmap(),
                contentDescription = "Foto capturada",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
                    .border(2.dp, Color(0xFFE0E0E0), RoundedCornerShape(16.dp)),
                contentScale = ContentScale.Fit
            )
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
        }
    }
}
