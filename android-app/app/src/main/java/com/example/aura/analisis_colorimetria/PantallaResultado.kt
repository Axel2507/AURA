// En: PantallaResultado.kt
package com.example.aura.analisis_colorimetria

// --- Imports de Iconos (Corregidos) ---
import android.util.Log
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Palette
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aura.ui.theme.AURATheme
import com.google.accompanist.flowlayout.FlowRow
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.getValue

/**
 * Helper para convertir un String Hex (ej. "#FFFFFF") en un objeto Color de Compose.
 */
// En: PantallaResultado.kt

fun Color.Companion.fromHex(hex: String): Color {
    try {
        // Asegurarse de que el hex empiece con #
        val colorString = if (hex.startsWith("#")) hex else "#$hex"
        return Color(android.graphics.Color.parseColor(colorString))
    } catch (e: Exception) {
        // --- ¡DEBUG LOG! ---
        // Esto nos dirá qué texto está fallando
        Log.e("Color.fromHex", "Error al parsear el color. Hex recibido: '$hex'")
        // Devuelve un color de error si el hex es inválido
        return Color.Magenta
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PantallaResultado(
    resultado: AnalisisColorimetriaUiState.Resultado,
    onGuardarClick: () -> Unit,
    onReintentarClick: () -> Unit,
    onBackClick: () -> Unit
) {

    val gradientBrush = remember {
        Brush.horizontalGradient(listOf(Color(0xFFC75AFB), Color(0xFF00C4FF)))
    }
    val colorMoradoAura = Color(0xFF8A2BE2)

    // ¡YA NO HAY LÓGICA HÍBRIDA!
    // Todos los datos vienen 100% de Firebase.
    val datosFirebase = resultado.datosEstacion

    // --- CAMBIO 2: ENVUELTO EN SCAFFOLD ---
    Scaffold(
        topBar = {
            // --- CAMBIO 3: BARRA TRANSPARENTE SOLO CON BOTÓN DE REGRESO ---
            CenterAlignedTopAppBar(
                title = { }, // Título vacío
                navigationIcon = { // <-- 1. Añadir el bloque lambda
                    IconButton(
                        onClick = onBackClick
                    ) { // <-- 3. Bloque de contenido del botón
                        Icon( // <-- El Icon AHORA SÍ ESTÁ DENTRO
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent // Fondo transparente
                )
            )
        },
        // El fondo del Scaffold sigue siendo el del tema
        modifier = Modifier.background(gradientBrush)
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues) // <-- Padding del Scaffold
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(MaterialTheme.colorScheme.background)
                .padding(vertical = 16.dp), // Padding original
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text(
                        text = "¡Análisis Completo!",
                        style = MaterialTheme.typography.displaySmall.copy(
                            brush = gradientBrush,
                            fontWeight = FontWeight.Bold
                        ),
                        textAlign = TextAlign.Center
                    )
                    EstacionDisplay(
                        estacion = resultado.estacion,
                        color = colorMoradoAura
                    )

                    TusTonosCard(
                        colorPiel = resultado.colorPiel,
                        colorOjos = resultado.colorOjos,
                        colorCabello = resultado.colorCabello
                    )

                    // Mostramos los datos solo si Firebase ya los cargó
                    if (datosFirebase != null) {
                        PaletaDigitalCard(
                            neutros = datosFirebase.neutros, // <-- 100% de Firebase
                            estrellas = datosFirebase.estrellas, // <-- 100% de Firebase
                            comoUsarla = datosFirebase.comoUsarla // <-- 100% de Firebase
                        )

                        ColoresAEvitarCard(colores = datosFirebase.evitar) // <-- 100% de Firebase

                        GuiaDeAplicacionCard(
                            maquillaje = datosFirebase.Maquillaje["labial"] ?: "Sin datos",
                            cabello = datosFirebase.cabello,
                            accesorios = datosFirebase.accesorios,
                            ropa = datosFirebase.ropa
                        )
                    }

                BotonesDeAccion(
                    gradient = gradientBrush,
                    onGuardarClick = onGuardarClick,
                    onReintentarClick = onReintentarClick,
                    estaGuardando = resultado.estaGuardando,
                    guardadoExitoso = resultado.guardadoExitoso
                )

                if (resultado.errorAlGuardar != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Error: ${resultado.errorAlGuardar}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
    }
}

// --- COMPOSABLES DE SECCIÓN ---
// (Todos estos están ahora 100% limpios y sin ambigüedad)

@Composable
fun EstacionDisplay(estacion: String, color: Color) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(200.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = color,
                style = Stroke(width = 8.dp.toPx())
            )
        }
        Text(
            text = estacion.uppercase(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
fun TusTonosCard(colorPiel: Color, colorOjos: Color, colorCabello: Color) {
    SectionCard(titulo = "Tus Tonos Detectados") {
        Row(
            horizontalArrangement = Arrangement.SpaceAround,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
        ) {
            ColorChip(color = colorPiel, nombre = "Piel", modifier = Modifier.weight(1f))
            ColorChip(color = colorOjos, nombre = "Ojos", modifier = Modifier.weight(1f))
            ColorChip(color = colorCabello, nombre = "Cabello", modifier = Modifier.weight(1f))
        }
    }
}

@Composable
fun PaletaDigitalCard(neutros: List<ColorData>, estrellas: List<ColorData>, comoUsarla: String) {
    SectionCard(titulo = "Tu Paleta Digital") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Colores Neutros",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            ColorPaletteRow(colors = neutros)

            Text(
                "Colores Estrella (Acentos)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            ColorPaletteRow(colors = estrellas)

            Text(
                "Cómo Usarla",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                comoUsarla,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ColoresAEvitarCard(colores: List<ColorData>) {
    SectionCard(titulo = "Colores a Evitar") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                "Estos colores pueden no armonizar con tus tonos. ¡Pero la moda no tiene reglas, úsalos si te hacen feliz!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            ColorPaletteRow(colors = colores)
        }
    }
}

@Composable
fun GuiaDeAplicacionCard(
    maquillaje: String,
    cabello: String,
    accesorios: String,
    ropa: String
) {
    SectionCard(titulo = "Guía de Aplicación") {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            InfoSection(
                icon = Icons.Default.Face,
                title = "Maquillaje",
                text = maquillaje
            )
            InfoSection(
                icon = Icons.Default.Palette,
                title = "Tintes de Cabello",
                text = cabello
            )
            InfoSection(
                icon = Icons.Default.Diamond,
                title = "Accesorios",
                text = accesorios
            )
            InfoSection(
                icon = Icons.Default.Checkroom,
                title = "Combinación de Ropa",
                text = ropa
            )
        }
    }
}

@Composable
fun BotonesDeAccion(
    gradient: Brush,
    onGuardarClick: () -> Unit,
    onReintentarClick: () -> Unit,
    estaGuardando: Boolean,
    guardadoExitoso: Boolean
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Button(
            onClick = onGuardarClick,
            enabled = !estaGuardando && !guardadoExitoso,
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
                val textoBoton = when {
                    estaGuardando -> "GUARDANDO..."
                    guardadoExitoso -> "¡GUARDADO!"
                    else -> "GUARDAR RESULTADO"
                }
                Text(
                    text = textoBoton,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        OutlinedButton(
            onClick = onReintentarClick,
            enabled = !estaGuardando,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Text(
                "REINTENTAR ANÁLISIS",
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 16.sp
            )
        }
    }
}


// --- COMPOSABLES DE UTILIDAD ---

@Composable
fun SectionCard(
    titulo: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = titulo,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            content()
        }
    }
}

@Composable
fun ColorChip(
    color: Color,
    nombre: String,
    modifier: Modifier = Modifier,
    size: Dp = 70.dp
) {
    val hexCode = remember(color) {
        String.format("#%06X", (0xFFFFFF and color.toArgb()))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .background(color, shape = RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = nombre,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            text = hexCode,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun ColorPaletteRow(colors: List<ColorData>) { // <-- ¡Corregido!
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        mainAxisSpacing = 8.dp,
        crossAxisSpacing = 12.dp
    ) {
        colors.forEach { colorData ->
            ColorChip(
                color = Color.fromHex(colorData.hex), // <-- ¡Corregido!
                nombre = colorData.name,
                size = 50.dp,
                modifier = Modifier.width(80.dp)
            )
        }
    }
}

@Composable
fun InfoSection(icon: ImageVector, title: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color(0xFF8A2BE2),
            modifier = Modifier
                .padding(top = 4.dp)
                .size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}


// --- REPOSITORIO DE DATOS DE EJEMPLO (HARDCODEADO) ---
// ¡¡¡ELIMINADO!!!
// Ya no necesitamos 'ColorInfo', 'EstacionData', 'obtenerDatosEstacion', ni 'DatosInviernoFrio'.
// Todo se lee desde Firebase.


// --- PREVIEW ---
@Preview(showBackground = true, widthDp = 380)
@Composable
fun PantallaResultadoPreview() {
    AURATheme(darkTheme = true) {
        PantallaResultado(
            resultado = AnalisisColorimetriaUiState.Resultado(
                estacion = "Invierno Frío",
                temperatura = "Fría",
                contraste = "Alto",
                colorPiel = Color(0xFFE5B4A0),
                colorOjos = Color(0xFF634533),
                colorCabello = Color(0xFF301E13),
                // Simula datos de Firebase
                datosEstacion = EstacionDetallada(
                    comoUsarla = "Este es un texto de prueba de Firebase.",
                    Maquillaje = mapOf("labial" to "Este es un texto de prueba."),
                    cabello = "Este es un texto de prueba.",
                    accesorios = "Este es un texto de prueba.",
                    ropa = "Este es un texto de prueba.",
                    // Simula los colores
                    neutros = listOf(ColorData("Negro", "#000000")),
                    estrellas = listOf(ColorData("Fucsia", "#E0115F")),
                    evitar = listOf(ColorData("Beige", "#D2B48C"))
                )
            ),
            onGuardarClick = {},
            onReintentarClick = {},
            onBackClick = {}
        )
    }
}