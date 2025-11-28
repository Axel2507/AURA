package com.example.aura.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aura.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDrawerContent(
    // ¡CAMBIO! Aceptamos el nombre del usuario
    nombreUsuario: String,

    // ¡CAMBIO! Aceptamos TODAS las navegaciones
    onNavigateToHome: () -> Unit,
    onNavigateToProfile: () -> Unit, // Sigue siendo "Mi Perfil" en el header
    onNavigateToFavorites: () -> Unit,
    onNavigateToColorimetria: () -> Unit,
    onNavigateToCorporal: () -> Unit, // ¡NUEVO!
    onNavigateToRecomendaciones: () -> Unit, // ¡NUEVO!
    onNavigateToMisDatos: () -> Unit, // ¡NUEVO!
    onLogout: () -> Unit
) {
    var selectedItem by remember { mutableStateOf(0) } // 0 = Inicio

    ModalDrawerSheet(
        modifier = Modifier.width(300.dp),
        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxHeight()) {

            ProfileHeader(
                // ¡CAMBIO! Usamos el nombre del ViewModel
                nombre = nombreUsuario,
                onClick = onNavigateToProfile // Sigue yendo a Mi Perfil
            )

            Spacer(modifier = Modifier.height(16.dp))

            NavigationDrawerItem(
                label = { Text("Inicio") },
                icon = { Icon(Icons.Outlined.Home, contentDescription = "Inicio") },
                selected = selectedItem == 0,
                onClick = {
                    selectedItem = 0
                    onNavigateToHome()
                },
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )

            // ¡NUEVO! Botón "Mis Datos"
            NavigationDrawerItem(
                label = { Text("Mis Datos") },
                icon = { Icon(Icons.Outlined.AccountCircle, contentDescription = "Mis Datos") },
                selected = selectedItem == 1,
                onClick = {
                    selectedItem = 1
                    onNavigateToMisDatos()
                },
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )

            NavigationDrawerItem(
                label = { Text("Favoritos") },
                icon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = "Favoritos") },
                selected = selectedItem == 2,
                onClick = {
                    selectedItem = 2
                    onNavigateToFavorites()
                },
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )

            NavigationDrawerItem(
                label = { Text("Análisis Colorimétrico") },
                icon = { Icon(Icons.Outlined.Palette, contentDescription = "Análisis Colorimétrico") },
                selected = selectedItem == 3,
                onClick = {
                    selectedItem = 3
                    onNavigateToColorimetria()
                },
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )

            // ¡NUEVO! Botón "Análisis Corporal"
            NavigationDrawerItem(
                label = { Text("Análisis Corporal") },
                icon = { Icon(Icons.Outlined.Person, contentDescription = "Análisis Corporal") },
                selected = selectedItem == 4,
                onClick = {
                    selectedItem = 4
                    onNavigateToCorporal()
                },
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )

            // ¡NUEVO! Botón "Recomendaciones"
            NavigationDrawerItem(
                label = { Text("Recomendaciones") },
                icon = { Icon(Icons.Outlined.CheckCircle, contentDescription = "Recomendaciones") },
                selected = selectedItem == 5,
                onClick = {
                    selectedItem = 5
                    onNavigateToRecomendaciones()
                },
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
                )
            )

            Spacer(modifier = Modifier.weight(1f))

            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            NavigationDrawerItem(
                label = { Text("Cerrar Sesión") },
                icon = { Icon(Icons.Default.Logout, contentDescription = "Cerrar Sesión") },
                selected = false,
                onClick = onLogout, // ¡Este ya estaba bien!
                colors = NavigationDrawerItemDefaults.colors(
                    unselectedContainerColor = Color.Transparent,
                    unselectedTextColor = MaterialTheme.colorScheme.error,
                    unselectedIconColor = MaterialTheme.colorScheme.error
                )
            )
        }
    }
}

// --- El ProfileHeader no cambia, excepto que ahora `onClick` va a "Mis Datos" ---
// (Y usamos el `nombreUsuario` que nos pasan)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProfileHeader(nombre: String, onClick: () -> Unit) {
    val gradient = Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(gradient)
                .padding(24.dp),
            contentAlignment = Alignment.BottomStart
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.aurac),
                    contentDescription = "Foto de perfil",
                    modifier = Modifier
                        .size(70.dp)
                        .clip(CircleShape),
                    contentScale = ContentScale.Crop
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = nombre, // ¡CAMBIO!
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Mi perfil >",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}