package com.example.aura.favoritos

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.SentimentDissatisfied
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.aura.favoritos.FavoritesUiState
import com.example.aura.favoritos.FavoritesViewModel
import com.example.aura.recomendaciones.Conjunto
import com.example.aura.recomendaciones.Prenda

// Usamos el mismo color morado
val AuraPurple = Color(0xFFC75AFB)

@Composable
fun FavoritosScreen(
    viewModel: FavoritesViewModel = viewModel(),
    onBackClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    // Gradiente para el título
    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(AuraPurple, Color(0xFF00C4FF)))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        // --- CABECERA (Flecha y Título) ---
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.align(Alignment.CenterStart)
            ) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Regresar",
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }

            Text(
                text = "Mis Favoritos",
                style = MaterialTheme.typography.headlineMedium.copy(
                    brush = gradientBrush,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // --- CONTENIDO ---
        Box(modifier = Modifier.fillMaxSize()) {
            when (val estado = uiState) {
                is FavoritesUiState.Cargando -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = AuraPurple
                    )
                }
                is FavoritesUiState.Error -> {
                    Text(
                        text = "Error: ${estado.mensaje}",
                        color = Color.Red,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                is FavoritesUiState.Vacio -> {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Default.SentimentDissatisfied,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(60.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Aún no tienes favoritos guardados.",
                            color = Color.Gray
                        )
                    }
                }
                is FavoritesUiState.Exito -> {
                    FavoritesList(
                        prendas = estado.prendas,
                        conjuntos = estado.conjuntos,
                        onDelete = { docId ->
                            viewModel.eliminarFavorito(docId)
                            Toast.makeText(context, "Eliminado de favoritos", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun FavoritesList(
    prendas: List<Prenda>,
    conjuntos: List<Conjunto>,
    onDelete: (String) -> Unit
) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        // 1. CONJUNTOS
        if (conjuntos.isNotEmpty()) {
            item {
                Text(
                    text = "Tus Outfits",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(conjuntos) { conjunto ->
                FavConjuntoCard(conjunto = conjunto, onDelete = onDelete)
            }
        }

        // 2. PRENDAS
        if (prendas.isNotEmpty()) {
            item {
                Text(
                    text = "Prendas Guardadas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(prendas) { prenda ->
                FavPrendaCard(prenda = prenda, onDelete = onDelete)
            }
        }
    }
}

// --- TARJETAS ADAPTADAS PARA FAVORITOS ---

@Composable
fun FavConjuntoCard(conjunto: Conjunto, onDelete: (String) -> Unit) {
    // NOTA: En el ViewModel guardamos el ID del documento en 'conjunto.descripcion'
    val docId = conjunto.descripcion

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = conjunto.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Outfit Guardado",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // Botón SIEMPRE ACTIVO (Eliminar)
                IconButton(onClick = { onDelete(docId) }) {
                    Icon(
                        imageVector = Icons.Default.Favorite, // Corazón lleno
                        contentDescription = "Eliminar",
                        tint = AuraPurple // Siempre Morado
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(conjunto.prendas) { prenda ->
                    FavPrendaMiniCard(prenda)
                }
            }
        }
    }
}

@Composable
fun FavPrendaCard(prenda: Prenda, onDelete: (String) -> Unit) {
    // NOTA: En el ViewModel guardamos el ID del documento en 'prenda.motivo'
    val docId = prenda.motivo

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = prenda.urlImagen,
                contentDescription = prenda.nombre,
                modifier = Modifier
                    .size(80.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.LightGray),
                contentScale = ContentScale.Crop
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prenda.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = prenda.tipo.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = AuraPurple
                )
            }

            IconButton(onClick = { onDelete(docId) }) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "Eliminar",
                    tint = AuraPurple
                )
            }
        }
    }
}

@Composable
fun FavPrendaMiniCard(prenda: Prenda) {
    AsyncImage(
        model = prenda.urlImagen,
        contentDescription = null,
        modifier = Modifier
            .size(80.dp) // Un poco más pequeñas en favoritos
            .clip(RoundedCornerShape(12.dp))
            .background(Color.LightGray),
        contentScale = ContentScale.Crop
    )
}