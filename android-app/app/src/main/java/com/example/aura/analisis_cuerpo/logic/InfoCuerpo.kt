package com.example.aura.analisis_cuerpo.logic

data class InfoTipoCuerpo(
    val titulo: String,
    val descripcion: String,
    val recomendaciones: List<String>,   // prendasClave
    val evitar: List<String> = emptyList(), // NUEVO
    val objetivo: String = ""                // NUEVO
)

/**
 * Fallback local por si Firestore falla o no existe el doc.
 * Si quieres después puedes enriquecerlo con objetivo/evitar,
 * pero gracias a los valores por defecto no es obligatorio.
 */
fun obtenerInfoCuerpo(tipo: String): InfoTipoCuerpo {
    return when (tipo) {
        "Triangulo Invertido" -> InfoTipoCuerpo(
            titulo = "Triángulo Invertido",
            descripcion = "Tus hombros son visiblemente más anchos que tus caderas. Tu silueta tiende a una forma de 'V'.",
            recomendaciones = listOf(
                "Busca agregar volumen en la parte inferior (faldas con vuelo, pantalones cargo).",
                "Usa escotes en V o profundos para estilizar el torso.",
                "Evita hombreras o detalles muy grandes en los hombros."
            )
        )
        "Triangulo" -> InfoTipoCuerpo(
            titulo = "Triángulo (Pera)",
            descripcion = "Tus caderas son más anchas que tus hombros y tu cintura suele estar definida.",
            recomendaciones = listOf(
                "Destaca la parte superior con colores claros, estampados o volantes.",
                "Usa pantalones de corte recto o bootcut en colores oscuros.",
                "Los escotes barco o palabra de honor equilibran tus hombros."
            )
        )
        "Reloj de Arena" -> InfoTipoCuerpo(
            titulo = "Reloj de Arena",
            descripcion = "Tus hombros y cadera son similares en ancho y tu cintura está marcada.",
            recomendaciones = listOf(
                "Elige prendas que marquen la cintura: cinturones, cortes entallados.",
                "Evita ropa demasiado recta que esconda tu forma natural.",
                "Las telas fluidas que siguen la silueta suelen favorecer mucho este tipo de cuerpo."
            )
        )
        "Rectangulo" -> InfoTipoCuerpo(
            titulo = "Rectángulo",
            descripcion = "Tus hombros, cintura y cadera tienen medidas más equilibradas, sin mucho contraste.",
            recomendaciones = listOf(
                "Crea curvas visuales usando cortes en la cintura o cinturones.",
                "Juega con capas, texturas y volúmenes para añadir forma.",
                "Los estampados pueden ayudarte a dirigir la atención a zonas específicas."
            )
        )
        "Ovalo" -> InfoTipoCuerpo(
            titulo = "Óvalo (Manzana)",
            descripcion = "El volumen se concentra más en la zona abdominal y el torso.",
            recomendaciones = listOf(
                "Cortes imperio o rectos que no ajusten en la cintura.",
                "Escotes en V para alargar visualmente el cuello.",
                "Muestra tus piernas y brazos."
            )
        )
        else -> InfoTipoCuerpo(
            titulo = tipo,
            descripcion = "Tu silueta es única y combina características de varios tipos.",
            recomendaciones = listOf(
                "Prueba distintos cortes y quédate con los que te hagan sentir cómoda.",
                "Lo más importante es cómo te sientes frente al espejo."
            )
        )
    }
}
