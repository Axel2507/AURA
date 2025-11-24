package com.example.aura.recomendaciones

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage // ¡Asegúrate de importar esto!
import androidx.compose.material.icons.filled.Favorite // Corazón lleno
import androidx.compose.material.icons.filled.FavoriteBorder // Corazón contorno
import androidx.compose.material3.IconButton // Botón para el icono
import androidx.compose.ui.platform.LocalContext // Para mostrar mensajes (Toasts)
import android.widget.Toast // Mensaje flotante

@Composable
fun RecomendacionesScreen(
    viewModel: RecomendacionesViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(20.dp))

        // Título
        Text(
            text = "Tu Guía de Estilo",
            style = MaterialTheme.typography.headlineMedium.copy(
                brush = gradientBrush,
                fontWeight = FontWeight.Bold
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Botón Generar
        GradientButton(
            text = "Analizar mi Estilo",
            gradient = gradientBrush,
            onClick = { viewModel.obtenerRecomendaciones() },
            enabled = uiState !is RecomendacionesUiState.Cargando
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Contenido
        Box(modifier = Modifier.fillMaxSize()) {
            when (val estado = uiState) {
                is RecomendacionesUiState.Cargando -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = Color(0xFFC75AFB)
                    )
                }
                is RecomendacionesUiState.Error -> {
                    InfoPlaceholder(Icons.Default.Warning, estado.mensaje)
                }
                is RecomendacionesUiState.Exito -> {
                    // Pasamos las dos listas a la vista de resultados
                    ResultadosView(estado.prendasSueltas, estado.conjuntos)
                }
                is RecomendacionesUiState.Idle -> {
                    InfoPlaceholder(
                        Icons.Default.AutoAwesome,
                        "Descubre qué prendas y colores potencian tu belleza natural."
                    )
                }
            }
        }
    }
}

@Composable
fun ResultadosView(prendas: List<Prenda>, conjuntos: List<Conjunto>) {
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(24.dp),
        contentPadding = PaddingValues(bottom = 40.dp)
    ) {
        // 1. SECCIÓN DE CONJUNTOS (OUTFITS)
        if (conjuntos.isNotEmpty()) {
            item {
                Text(
                    text = "✨ Conjuntos Sugeridos",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            items(conjuntos) { conjunto ->
                ConjuntoCard(conjunto)
            }
        }

        // 2. SECCIÓN DE PRENDAS INDIVIDUALES
        if (prendas.isNotEmpty()) {
            item {
                Text(
                    text = "👗 Prendas Clave",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(prendas) { prenda ->
                PrendaCard(prenda)
            }
        }
    }
}

// --- TARJETA PARA UN CONJUNTO COMPLETO ---
@Composable
fun ConjuntoCard(conjunto: Conjunto) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = conjunto.titulo,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = conjunto.descripcion,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            // Carrusel horizontal de las prendas del conjunto
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(conjunto.prendas) { prenda ->
                    PrendaMiniCard(prenda)
                }
            }
        }
    }
}

// --- TARJETA MINI PARA PRENDAS DENTRO DE UN CONJUNTO ---
@Composable
fun PrendaMiniCard(prenda: Prenda) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(100.dp)
    ) {
        AsyncImage(
            model = prenda.urlImagen,
            contentDescription = prenda.nombre,
            modifier = Modifier
                .size(100.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.LightGray),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = prenda.nombre,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

// --- TARJETA DETALLADA PARA PRENDA INDIVIDUAL ---
@Composable
fun PrendaCard(prenda: Prenda) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Imagen a la izquierda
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

            // Texto a la derecha
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = prenda.nombre,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = prenda.tipo.uppercase(), // Ej: SUPERIOR
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFC75AFB)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = prenda.motivo,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// --- COMPONENTES AUXILIARES ---

@Composable
fun InfoPlaceholder(icon: ImageVector, text: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, modifier = Modifier.size(60.dp), tint = Color.Gray)
        Spacer(modifier = Modifier.height(16.dp))
        Text(text, textAlign = TextAlign.Center, color = Color.Gray)
    }
}

@Composable
fun GradientButton(text: String, gradient: Brush, onClick: () -> Unit, enabled: Boolean) {
    Button(
        onClick = onClick,
        enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent),
        contentPadding = PaddingValues(),
        modifier = Modifier.fillMaxWidth().height(50.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (enabled) gradient else Brush.horizontalGradient(listOf(Color.Gray, Color.Gray))),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}