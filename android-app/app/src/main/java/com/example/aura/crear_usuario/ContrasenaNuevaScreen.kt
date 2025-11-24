package com.example.aura.crear_usuario

import androidx.compose.foundation.Image // ¡NUEVO!
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale // ¡NUEVO!
import androidx.compose.ui.res.painterResource // ¡NUEVO!
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aura.R // ¡NUEVO!

@Composable
fun ForgotPasswordScreen(
    viewModel: LoginViewModel,
    onBackToLogin: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    val estado by viewModel.estadoLogin.collectAsState()

    // Gradiente para el botón (funciona en ambos modos)
    val gradient = Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))

    // --- ¡NUEVO! Colores consistentes para el TextField ---
    val colorMoradoFijo = Color(0xFF8A2BE2)
    val textFieldColors = OutlinedTextFieldDefaults.colors(
        // Color enfocado (siempre morado)
        focusedBorderColor = colorMoradoFijo,
        focusedLeadingIconColor = colorMoradoFijo,
        focusedLabelColor = colorMoradoFijo,
        // Colores no enfocados (respetan el modo oscuro/claro)
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // ¡CAMBIO! Fondo del tema
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            // --- ¡CAMBIO! Logo de AURA ---
            Image(
                painter = painterResource(id = R.drawable.aurac),
                contentDescription = "Logo de AURA",
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.height(32.dp))

            // --- Título ---
            Text(
                "Restablecer Contraseña",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                // ¡CAMBIO! Color de texto del tema
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // --- Texto de ayuda ---
            Text(
                "Ingresa tu email y te enviaremos un enlace para restablecer tu contraseña.",
                fontSize = 16.sp,
                // ¡CAMBIO! Color de texto del tema
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 32.dp)
            )

            // --- Email (Estilo actualizado) ---
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                // ¡CAMBIO! Tint eliminado para que lo controle 'textFieldColors'
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                // ¡CAMBIO! Colores consistentes
                colors = textFieldColors,
                enabled = estado !is EstadoLogin.EmailResetEnviado
            )

            Spacer(modifier = Modifier.height(24.dp))

            // --- Mensaje de Error ---
            if (estado is EstadoLogin.Error) {
                Text(
                    text = (estado as EstadoLogin.Error).mensaje,
                    // Este ya estaba bien
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // --- Mensaje de Éxito ---
            if (estado is EstadoLogin.EmailResetEnviado) {
                Text(
                    text = "¡Enlace enviado! Revisa tu bandeja de entrada (y spam).",
                    // ¡CAMBIO! Color de tema (usualmente verde o azul)
                    color = MaterialTheme.colorScheme.tertiary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // --- Botón Enviar Enlace (Sin cambios estéticos, ya estaba bien) ---
            Button(
                onClick = {
                    viewModel.resetPassword(email)
                },
                enabled = estado != EstadoLogin.Cargando && estado !is EstadoLogin.EmailResetEnviado,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
                contentPadding = PaddingValues()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(gradient, shape = RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (estado == EstadoLogin.Cargando) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    } else {
                        Text("Enviar Enlace", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // --- Link a Volver al Login ---
            val annotatedText = buildAnnotatedString {
                withStyle(style = SpanStyle(
                    // ¡CAMBIO! Color de acento del tema
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp)
                ) {
                    append("Volver a Iniciar Sesión")
                }
            }
            ClickableText(
                text = annotatedText,
                onClick = {
                    viewModel.resetearEstado()
                    onBackToLogin()
                },
                style = TextStyle(textAlign = TextAlign.Center)
            )
        }
    }
}