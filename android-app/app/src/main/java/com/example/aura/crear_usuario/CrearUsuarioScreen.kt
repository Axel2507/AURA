package com.example.aura.crear_usuario

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material3.DatePicker
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aura.R // ¡NUEVO! Importa tu R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// --- Clase DateVisualTransformation (Sin cambios) ---
private class DateVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val formatted = buildString {
            digits.forEachIndexed { index, c ->
                append(c)
                if (index == 1 && digits.length > 2) append('/')
                if (index == 3 && digits.length > 4) append('/')
            }
        }
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return when {
                    offset <= 2 -> offset
                    offset <= 4 -> offset + 1
                    else -> offset + 2
                }
            }
            override fun transformedToOriginal(offset: Int): Int {
                return when {
                    offset <= 2 -> offset
                    offset <= 5 -> offset - 1
                    else -> offset - 2
                }
            }
        }
        return TransformedText(AnnotatedString(formatted), offsetMapping)
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CrearUsuarioScreen(
    onNavigateToLogin: () -> Unit,
    onRegistroExitoso: () -> Unit,
    viewModel: CrearUsuarioViewModel = viewModel()
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var nombre by remember { mutableStateOf("") }
    var apellidos by remember { mutableStateOf("") }
    var fechaNac by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    val estado = viewModel.estadoRegistro.collectAsState().value

    // --- Lógica del Date Picker (Sin cambios) ---
    val context = LocalContext.current
    var showDatePicker by remember { mutableStateOf(false) }
    val datePickerState = rememberDatePickerState()
    val stateDateFormatter = remember { DateTimeFormatter.ofPattern("ddMMYYYY") }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val localDate = Instant.ofEpochMilli(millis)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                            fechaNac = localDate.format(stateDateFormatter)
                        }
                        showDatePicker = false
                    }
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    LaunchedEffect(estado) {
        if (estado is EstadoRegistro.Exitoso) {
            onRegistroExitoso()
        }
    }

    // --- Colores (Sin cambios) ---
    val gradient = Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))

    // --- ¡CAMBIO! Color morado fijo para los campos ---

    // 1. Definimos tu color morado
    val colorMoradoFijo = Color(0xFF8A2BE2)

    // 2. Aplicamos ese color a todo lo que esté "enfocado"
    val textFieldColors = OutlinedTextFieldDefaults.colors(

        // --- Color enfocado (siempre morado) ---
        focusedBorderColor = colorMoradoFijo,
        focusedLeadingIconColor = colorMoradoFijo,
        focusedLabelColor = colorMoradoFijo,
        focusedTrailingIconColor = colorMoradoFijo,

        // --- Colores no enfocados (siguen respetando el modo oscuro) ---
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
        unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unfocusedTrailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // ¡CAMBIO PARA MODO OSCURO!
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

            // --- ¡NUEVO! Logo AURAC (Restaurado) ---
            Image(
                painter = painterResource(id = R.drawable.aurac),
                contentDescription = "Logo de AURA",
                modifier = Modifier
                    .size(120.dp)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.height(32.dp))

            // --- ¡NUEVO! Título (Restaurado) ---
            Text(
                "Crea tu cuenta",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                // ¡CAMBIO PARA MODO OSCURO!
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 32.dp)
            )

            // --- ¡NUEVO! Campo Nombre (Restaurado) ---
            OutlinedTextField(
                value = nombre,
                onValueChange = { nombre = it },
                label = { Text("Nombre") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors // Colores de tema
            )

            Spacer(modifier = Modifier.height(16.dp))

            // --- ¡NUEVO! Campo Apellidos (Restaurado) ---
            OutlinedTextField(
                value = apellidos,
                onValueChange = { apellidos = it },
                label = { Text("Apellidos") },
                leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors // Colores de tema
            )

            Spacer(modifier = Modifier.height(16.dp))

            // --- ¡NUEVO! Campo Email (Restaurado) ---
            OutlinedTextField(
                value = email,
                onValueChange = { email = it },
                label = { Text("Email") },
                leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors // Colores de tema
            )

            Spacer(modifier = Modifier.height(16.dp))

            // --- ¡NUEVO! Campo Contraseña (Restaurado) ---
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text("Contraseña") },
                leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors, // Colores de tema
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                    val description = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña"
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = image,
                            description
                        )
                    }
                }
            )

            // --- ¡NUEVO! Indicador de Contraseña (Restaurado) ---
            Spacer(modifier = Modifier.height(8.dp))
            PasswordStrengthIndicator(password = password)
            Spacer(modifier = Modifier.height(16.dp)) // Este spacer ya lo tenías

            // --- Campo Fecha de Nacimiento (Actualizado) ---
            OutlinedTextField(
                value = fechaNac,
                onValueChange = {
                    val digitsOnly = it.filter { char -> char.isDigit() }
                    if (digitsOnly.length <= 8) {
                        fechaNac = digitsOnly
                    }
                },
                label = { Text("Nacimiento") },
                placeholder = { Text("DD/MM/AAAA") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = textFieldColors, // ¡CAMBIO PARA MODO OSCURO!
                visualTransformation = DateVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Default.CalendarToday,
                            contentDescription = "Seleccionar fecha"
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(32.dp))

            // --- Botón de Registro (Sin cambios, el gradiente funciona en ambos modos) ---
            Button(
                onClick = {
                    val fechaFormateada = DateVisualTransformation().filter(AnnotatedString(fechaNac)).text.text
                    viewModel.registrarUsuario(
                        email,
                        password,
                        nombre,
                        apellidos,
                        fechaFormateada
                    )
                },
                enabled = estado !is EstadoRegistro.Cargando,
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
                    if (estado is EstadoRegistro.Cargando) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp))
                    } else {
                        Text("Registrarse", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // --- Mensaje de Error (Sin cambios, ya usa el color del tema) ---
            if (estado is EstadoRegistro.Error) {
                Text(
                    text = estado.mensaje,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )
            } else {
                Spacer(modifier = Modifier.height(24.dp))
            }

            // --- Link a Iniciar Sesión (Actualizado) ---
            val annotatedText = buildAnnotatedString {
                withStyle(style = SpanStyle(
                    // ¡CAMBIO PARA MODO OSCURO!
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 16.sp)
                ) {
                    append("¿Ya tienes una cuenta? ")
                }
                withStyle(style = SpanStyle(
                    // ¡CAMBIO PARA MODO OSCURO!
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp)
                ) {
                    append("Inicia sesión")
                }
            }
            ClickableText(
                text = annotatedText,
                onClick = { onNavigateToLogin() },
                style = TextStyle(textAlign = TextAlign.Center)
            )

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}


// --- Indicador de Contraseña (Actualizado) ---
@Composable
private fun PasswordStrengthIndicator(password: String) {
    val hasMinLength = password.length >= 8
    val hasNumber = password.any { it.isDigit() }
    val hasUppercase = password.any { it.isUpperCase() }
    val hasSpecialChar = password.all { it.isLetterOrDigit() }.not()

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start
    ) {
        CriteriaRow(text = "Mínimo 8 caracteres", isMet = hasMinLength)
        CriteriaRow(text = "Al menos un número", isMet = hasNumber)
        CriteriaRow(text = "Al menos una mayúscula", isMet = hasUppercase)
        CriteriaRow(text = "Al menos un carácter especial", isMet = hasSpecialChar)
    }
}

// --- Fila de Criterio (Actualizado) ---
@Composable
private fun CriteriaRow(text: String, isMet: Boolean) {
    // ¡CAMBIO PARA MODO OSCURO!
    // El verde (éxito) funciona en ambos modos, pero el "no cumplido" usa el color del tema.
    val color = if (isMet) Color(0xFF008000) else MaterialTheme.colorScheme.onSurfaceVariant
    val icon = if (isMet) Icons.Default.CheckCircle else Icons.Default.CheckCircleOutline

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}