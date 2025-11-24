package com.example.aura

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Enum para definir el tipo de mensaje
enum class TipoMensaje {
    EXITO, ERROR, INFO
}

// Clase de datos para pasar al Snackbar
data class AuraMensaje(
    val texto: String,
    val tipo: TipoMensaje
)

@Composable
fun AuraSnackbar(
    snackbarData: SnackbarData,
    tipo: TipoMensaje
) {
    // Definimos los colores según el tipo
    val (colorBorde, icono) = when (tipo) {
        TipoMensaje.EXITO -> Pair(Color(0xFF00E676), Icons.Default.CheckCircle) // Verde Neón
        TipoMensaje.ERROR -> Pair(Color(0xFFFF1744), Icons.Default.Error)       // Rojo Neón
        TipoMensaje.INFO -> Pair(Color(0xFF2979FF), Icons.Default.Info)         // Azul Neón
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF1E1E1E), // Fondo oscuro (casi negro)
        contentColor = Color.White,
        border = BorderStroke(1.dp, colorBorde), // Borde de color neón
        shadowElevation = 8.dp,
        modifier = Modifier.padding(16.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorBorde,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = snackbarData.visuals.message,
                fontSize = 14.sp,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}