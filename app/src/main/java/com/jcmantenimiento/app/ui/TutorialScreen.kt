package com.jcmantenimiento.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private data class Paso(val icono: ImageVector, val color: Color, val titulo: String, val texto: String, val tips: List<String>)

private val pasos = listOf(
    Paso(Icons.Filled.WavingHand, Naranja, "Bienvenido a tu app",
        "Aquí haces las cotizaciones, los informes de fotos, la bitácora y las cuentas de cobro de los colegios, desde el celular.",
        listOf("Todo queda guardado en internet: si cambias de celular no pierdes nada.",
            "Si en el colegio no hay señal, igual puedes anotar, tomar fotos y cotizar: se sube solo cuando vuelva el internet.", "Puedes volver a ver esta guía con el botón ? del inicio.")),
    Paso(Icons.Filled.School, Azul, "Primero, el colegio",
        "En el inicio toca el colegio donde estás. Ahí salen cuatro opciones: Cotizaciones, Fotos, Bitácora y Cuenta de cobro.",
        listOf("Cada colegio guarda lo suyo por separado.")),
    Paso(Icons.Filled.RequestQuote, Naranja, "Cotizaciones en Excel",
        "Toca \"Nueva cotización\", ponle nombre al trabajo y agrega los ítems con cantidad y precio.",
        listOf("Puedes escribir la descripción tú mismo, o decirla normal (\"instalé un bombillo en el salón 5\") y tocar Convertir.",
            "Abajo salen los trabajos parecidos que ya has cotizado, con su precio. Tócalo para usarlo.",
            "\"Sacar Excel\" la guarda y te deja mandarla por WhatsApp o correo.")),
    Paso(Icons.Filled.PhotoCamera, Color(0xFF2F7D6D), "Fotos antes y después",
        "Toca \"Nuevo trabajo\" y ponle nombre. En la pestaña Antes toma o escoge las fotos de cómo estaba; al terminar, en Después, las de cómo quedó.",
        listOf("Botón Cámara para tomarla en el momento, Galería para las que ya tienes.",
            "\"Sacar informes en Word\" arma los dos documentos, ANTES y DESPUÉS.")),
    Paso(Icons.Filled.EditNote, Color(0xFF3D5A98), "Bitácora del día",
        "Cuenta lo que vas haciendo: escríbelo o toca el micrófono y dilo. Queda la hora y dónde estabas.",
        listOf("Con \"Pasar a cotización\" conviertes las notas del día en una cotización: solo le pones los precios.")),
    Paso(Icons.Filled.ReceiptLong, Color(0xFF8A5A2B), "Cuentas de cobro",
        "El número sale solo, en orden. Escribe el valor y el concepto, o toca \"Llenar desde una cotización\".",
        listOf("La suma se escribe sola en letras.", "\"Sacar Excel\" para mandarla.")),
    Paso(Icons.Filled.Insights, Azul, "Resumen",
        "En el inicio, el botón Resumen te muestra lo de hoy, ayer, la semana, el mes o el año: cuánto cotizaste, cuánto cobraste y qué hiciste.",
        listOf("\"Compartir resumen\" lo manda por WhatsApp en un mensaje.")),
)

/** Guía de bienvenida. Sale la primera vez y se repite desde el botón ? del inicio. */
@Composable
fun TutorialScreen(onTerminar: () -> Unit) {
    val estado = rememberPagerState { pasos.size }
    val scope = rememberCoroutineScope()
    val ultimo = estado.currentPage == pasos.lastIndex
    BackHandler { if (estado.currentPage > 0) scope.launch { estado.animateScrollToPage(estado.currentPage - 1) } else onTerminar() }

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Azul, Color(0xFF2E3B5E))))
            .systemBarsPadding().padding(20.dp)
    ) {
        Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${estado.currentPage + 1} de ${pasos.size}", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
            if (!ultimo) TextButton(onClick = onTerminar) { Text("Saltar", color = Color.White) }
        }
        HorizontalPager(state = estado, modifier = Modifier.weight(1f)) { i ->
            val p = pasos[i]
            Card(
                Modifier.fillMaxSize().padding(vertical = 12.dp, horizontal = 4.dp),
                shape = RoundedCornerShape(32.dp),
            ) {
                Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center) {
                    Box(Modifier.size(110.dp).clip(CircleShape).background(p.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(p.icono, contentDescription = null, tint = p.color, modifier = Modifier.size(56.dp))
                    }
                    Spacer(Modifier.height(24.dp))
                    Text(p.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(12.dp))
                    Text(p.texto, fontSize = 18.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    p.tips.forEach { t ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = p.color, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
        }
        // Puntos de avance.
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pasos.size) { i ->
                val activo = i == estado.currentPage
                val ancho by animateDpAsState(if (activo) 24.dp else 8.dp, label = "punto")
                val color by animateColorAsState(if (activo) Naranja else Color.White.copy(alpha = 0.4f), label = "color")
                Box(Modifier.padding(horizontal = 4.dp).height(8.dp).width(ancho).clip(CircleShape).background(color))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (estado.currentPage > 0) OutlinedButton(
                onClick = { scope.launch { estado.animateScrollToPage(estado.currentPage - 1) } },
                modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            ) { Text("Atrás", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { if (ultimo) onTerminar() else scope.launch { estado.animateScrollToPage(estado.currentPage + 1) } },
                modifier = Modifier.weight(1.4f).height(54.dp), shape = RoundedCornerShape(18.dp),
            ) { Text(if (ultimo) "¡Empezar!" else "Siguiente", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
        }
    }
}
