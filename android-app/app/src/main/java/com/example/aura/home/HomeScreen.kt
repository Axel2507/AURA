package com.example.aura.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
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
import androidx.compose.ui.unit.sp
import com.example.aura.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    windowWidthSizeClass: WindowWidthSizeClass,
    viewModel: HomeViewModel,
    onNavigateToAnalisisColor: () -> Unit,
    onNavigateToResultadoColor: (String) -> Unit,
    onNavigateToCorporal: () -> Unit,
    onNavigateToHistorial: () -> Unit,
    onMenuClick: () -> Unit,
    onNavigateToFavorites: () -> Unit,
) {
    val userData by viewModel.userData.collectAsState()
    val analisisColor by viewModel.analisisColorimetria.collectAsState()
    val analisisCorporal by viewModel.analisisCorporal.collectAsState()
    var selectedItem by remember { mutableIntStateOf(0) }

    // Lista de ítems del menú inferior
    val items = listOf("Inicio", "Favoritos", "Color", "Cuerpo", "Menú")
    val selectedIcons = listOf(Icons.Filled.Home, Icons.Filled.Favorite, Icons.Filled.Palette, Icons.Filled.Person, Icons.Filled.Menu)
    val unselectedIcons = listOf(Icons.Outlined.Home, Icons.Outlined.FavoriteBorder, Icons.Outlined.Palette, Icons.Outlined.Person, Icons.Outlined.Menu)

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            // --- BARRA MEJORADA ---
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface, // O usa Color(0xFF1E1E1E) para modo oscuro forzado
                tonalElevation = 8.dp,
                modifier = Modifier.height(80.dp) // Altura controlada
            ) {
                items.forEachIndexed { index, title ->
                    val isSelected = selectedItem == index
                    NavigationBarItem(
                        selected = isSelected,
                        onClick = {
                            selectedItem = index
                            when (index) {
                                1 -> onNavigateToFavorites()
                                2 -> onNavigateToAnalisisColor()
                                3 -> onNavigateToCorporal()
                                4 -> onMenuClick()
                                // 0 y 1 solo cambian el estado visual por ahora
                            }
                        },
                        // ICONO: Cambia entre relleno (selected) y borde (unselected)
                        icon = {
                            Icon(
                                imageVector = if (isSelected) selectedIcons[index] else unselectedIcons[index],
                                contentDescription = title,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        // ETIQUETA: Solo texto simple
                        label = {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        // --- EL TRUCO ESTÉTICO ---
                        // alwaysShowLabel = false hace que solo se vea el texto del seleccionado.
                        // Esto limpia visualmente la barra y la deja en "una línea".
                        alwaysShowLabel = false,

                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Color.White, // Ícono blanco al seleccionar
                            selectedTextColor = MaterialTheme.colorScheme.primary, // Texto morado
                            indicatorColor = MaterialTheme.colorScheme.primary, // La "pastilla" de fondo morada
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp) // Más aire entre elementos
        ) {

            // --- 1. Header (Diseño más limpio) ---
            item {
                Spacer(modifier = Modifier.height(8.dp))
                BienvenidaHeader(
                    userData = userData,
                    onClick = onMenuClick
                )
            }

            // --- 2. Misión y Visión ---
            item {
                MisionVisionCard()
            }

            // --- 3. Título Sección ---
            item {
                Text(
                    text = "Tus Análisis",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // --- 4. Tarjetas Responsivas ---
            when (windowWidthSizeClass) {
                WindowWidthSizeClass.Compact -> {
                    // MÓVILES: Una debajo de otra
                    item {
                        AnalisisCard(
                            titulo = analisisColor.titulo,
                            subtitulo = analisisColor.subtitulo,
                            fecha = analisisColor.fecha,
                            icono = Icons.Default.Palette,
                            onClick = {
                                if (analisisColor.esPlaceholder) onNavigateToAnalisisColor()
                                else onNavigateToResultadoColor(analisisColor.titulo)
                            }
                        )
                    }
                    item {
                        AnalisisCard(
                            titulo = analisisCorporal.titulo,      // Antes decía: "Análisis Corporal"
                            subtitulo = analisisCorporal.subtitulo, // Antes decía: "Tipo de Cuerpo"
                            fecha = analisisCorporal.fecha,         // Antes decía: "Descubre tu silueta"
                            icono = Icons.Default.Person,
                            onClick = {
                                // Aquí decides: Si quieres ir al resultado o hacer un nuevo análisis.
                                // Por ahora te dejo que vaya a corporal siempre, pero ya mostrará el dato.
                                onNavigateToCorporal()
                            }
                        )
                    }
                }
                else -> {
                    // TABLETS: Grid de 2 columnas
                    item {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 300.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp) // Altura fija necesaria dentro de LazyColumn
                        ) {
                            item {
                                AnalisisCard(
                                    titulo = analisisColor.titulo,
                                    subtitulo = analisisColor.subtitulo,
                                    fecha = analisisColor.fecha,
                                    icono = Icons.Default.Palette,
                                    onClick = {
                                        if (analisisColor.esPlaceholder) onNavigateToAnalisisColor()
                                        else onNavigateToResultadoColor(analisisColor.titulo)
                                    }
                                )
                            }
                            item {

                                    // --- TARJETA CORPORAL CORREGIDA ---
                                    AnalisisCard(
                                        titulo = analisisCorporal.titulo,       // Usamos la variable
                                        subtitulo = analisisCorporal.subtitulo, // Usamos la variable
                                        fecha = analisisCorporal.fecha,         // Usamos la variable
                                        icono = Icons.Default.Person,
                                        onClick = { onNavigateToCorporal() }
                                    )
                            }
                        }
                    }
                }
            }

            // --- 5. Botón Historial ---
            item {
                OutlinedButton(
                    onClick = { onNavigateToHistorial() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
                ) {
                    Text(
                        "Ver historial completo",
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

// --- HEADER REDISEÑADO (Más minimalista) ---
@Composable
fun BienvenidaHeader(
    userData: UserData,
    onClick: () -> Unit
){
    // Eliminamos el Card gris para que se vea integrado al fondo (más moderno)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .clickable { onClick() }, // Click en todo el header
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar con borde degradado (opcional) o simple
        Image(
            painter = painterResource(id = R.drawable.aurac),
            contentDescription = "Perfil",
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant), // Fondo por si la imagen falla
            contentScale = ContentScale.Crop
        )

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Bienvenido,",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = userData.nombre.ifEmpty { "Usuario AURA" }, // Fallback si no hay nombre
                style = MaterialTheme.typography.headlineSmall, // Letra más grande
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Botón de menú más sutil
        IconButton(onClick = onClick) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Menú",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

// ... MisionVisionCard y AnalisisCard se mantienen igual (son bonitos) ...
@Composable
fun MisionVisionCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp), // Bordes más suaves
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Descubre tu Esencia",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Tu estilo personal transformado a través de la tecnología y el arte del color.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalisisCard(
    titulo: String,
    subtitulo: String,
    fecha: String,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val gradient = Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1.0f)) {
                    Text(
                        text = subtitulo.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = 0.7f),
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = titulo,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = fecha,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(Color.White.copy(alpha = 0.2f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}