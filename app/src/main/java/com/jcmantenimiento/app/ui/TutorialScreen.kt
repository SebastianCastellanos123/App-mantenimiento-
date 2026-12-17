package com.jcmantenimiento.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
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

/**
 * Un tema de la guía: qué es, los pasos en orden y consejos.
 * [clave] sirve para abrir la guía directo en ese tema desde el botón ? de cada pantalla.
 */
private data class Paso(
    val clave: String,
    val icono: ImageVector,
    val color: Color,
    val titulo: String,
    val texto: String,
    val pasos: List<String> = emptyList(),
    val tips: List<String> = emptyList(),
)

private val Verde = Color(0xFF2F7D6D)
private val Morado = Color(0xFF7A4E9C)
private val Cafe = Color(0xFF8A5A2B)
private val AzulClaro = Color(0xFF3D5A98)

private val pasos = listOf(
    Paso("bienvenida", Icons.Filled.WavingHand, Naranja, "Bienvenido a tu app",
        "Aquí haces desde el celular las cotizaciones, los informes de fotos, la bitácora y las cuentas de cobro de los colegios.",
        tips = listOf(
            "Todo queda guardado en internet: si cambias de celular no pierdes nada.",
            "Esta guía tiene un tema por cada parte de la app. Pasa con \"Siguiente\" o toca \"Temas\" arriba para ir directo a uno.",
            "En cada pantalla hay un botón ? arriba a la derecha que te abre la ayuda de esa parte.")),
    Paso("inicio", Icons.Filled.Home, Azul, "El inicio",
        "Es la primera pantalla: arriba están los datos de tu empresa y abajo la lista de colegios.",
        pasos = listOf(
            "Toca el colegio donde vas a trabajar para entrar a sus opciones.",
            "Si el colegio no está, toca \"Agregar colegio\" y escribe el nombre (y el NIT si lo tienes).",
            "Arriba están el botón Resumen, el botón ? de esta guía y el de salir."),
        tips = listOf(
            "Si hay cosas guardadas sin internet, sale un aviso de lo que falta por subir con el botón \"Subir ya\".",
            "El botón de flechas en círculo, junto a \"¿En qué colegio estás?\", vuelve a cargar la lista.")),
    Paso("colegio", Icons.Filled.School, Azul, "Dentro de un colegio",
        "Cada colegio guarda lo suyo por separado. Al entrar ves cinco opciones:",
        pasos = listOf(
            "Cotizaciones: los Excel o PDF con cantidades y precios.",
            "Fotos antes y después: el informe en Word.",
            "Bitácora de hoy: lo que vas haciendo, con hora y lugar.",
            "Cuenta de cobro: el documento equivalente para cobrar.",
            "Gastos (opcional): lo que gastas, para ver cuánto te queda."),
        tips = listOf("El lápiz de arriba sirve para corregir el nombre del colegio o ponerle el NIT. El NIT sale en la cuenta de cobro.")),
    Paso("cotizaciones", Icons.Filled.RequestQuote, Naranja, "Hacer una cotización",
        "La cotización sale con tu mismo formato de siempre: fecha, colegio, tabla de ítems, total y firma.",
        pasos = listOf(
            "Toca \"Nueva cotización\" y ponle nombre al trabajo, por ejemplo \"Ornamentación Ágora\".",
            "Toca \"Agregar ítem\" y escribe la cantidad, la descripción y el precio por unidad.",
            "Si no quieres escribir formal, dilo normal (\"instalé un bombillo en el salón 5\") y toca Convertir.",
            "Abajo salen los trabajos parecidos que ya cotizaste, con su precio: tócalo para usarlo.",
            "Al final toca Excel o PDF: se guarda y te deja mandarla por WhatsApp o correo."),
        tips = listOf(
            "El total se suma solo.",
            "\"Guardar\" la deja guardada sin mandarla.",
            "En la lista, el botón de copiar duplica una cotización para otro colegio (queda con la fecha de hoy).",
            "Los precios que pongas se recuerdan para la próxima vez.")),
    Paso("fotos", Icons.Filled.PhotoCamera, Verde, "Fotos antes y después",
        "Sirven para el informe de evidencia que te piden los colegios.",
        pasos = listOf(
            "Toca \"Nuevo trabajo\" y ponle nombre (por ejemplo \"Baños segundo piso\").",
            "En la pestaña Antes, toma con Cámara o escoge de la Galería las fotos de cómo estaba.",
            "Cuando termines, en la pestaña Después pon las fotos de cómo quedó.",
            "Toca \"Sacar informes en Word\": salen dos documentos, uno de ANTES y otro de DESPUÉS."),
        tips = listOf(
            "Con \"Marcar fecha, hora y colegio\" prendido, cada foto nueva lleva escrito abajo cuándo y dónde se tomó: sirve de prueba.",
            "Si la foto es de la galería, la fecha que se marca es la del día en que se tomó.",
            "Toca una foto para verla grande o quitarla.")),
    Paso("bitacora", Icons.Filled.EditNote, AzulClaro, "La bitácora del día",
        "Es tu diario de trabajo: qué hiciste, a qué hora y dónde estabas.",
        pasos = listOf(
            "Escribe lo que estás haciendo, o toca el micrófono y dilo en voz alta.",
            "Toca enviar: queda con la hora y la ubicación del celular.",
            "Con las flechas de arriba puedes ver los días anteriores.",
            "Para cobrar lo del día, toca \"Pasar a cotización\", escoge las notas y solo le pones los precios."),
        tips = listOf(
            "Para que quede la ubicación, el GPS del celular tiene que estar prendido.",
            "De lunes a sábado a las 5 p. m. te llega un recordatorio para anotar lo del día.")),
    Paso("cuentas", Icons.Filled.ReceiptLong, Cafe, "Cuentas de cobro",
        "Es el documento equivalente con tu formato: número, colegio, la suma en letras y el concepto.",
        pasos = listOf(
            "Toca \"Nueva cuenta de cobro\": el número sale solo, el siguiente del año.",
            "Escribe el valor y el concepto, o toca \"Llenar desde una cotización\" para copiar el total y el nombre del trabajo.",
            "Revisa la fecha (tócala para cambiarla).",
            "Toca Excel o PDF para guardarla y mandarla."),
        tips = listOf(
            "La suma se escribe sola en letras, como \"Cinco millones noventa mil pesos\".",
            "Para sacar una cuenta de cobro se necesita internet, para que el número no se repita.")),
    Paso("gastos", Icons.Filled.Payments, Morado, "Gastos (opcional)",
        "Si quieres saber cuánto te queda de cada trabajo, anota lo que gastas. Si no lo necesitas, no tienes que usarlo.",
        pasos = listOf(
            "En el colegio, toca \"Gastos (opcional)\" y luego \"Anotar gasto\".",
            "Escoge el tipo (materiales, ayudantes, transporte…), escribe en qué y cuánto costó.",
            "Si quieres, escoge de qué trabajo (cotización) es."),
        tips = listOf(
            "Arriba ves cuánto has gastado y, por cada trabajo, cuánto te queda.",
            "En el Resumen salen los gastos y la ganancia (lo cobrado menos lo gastado) solo si anotaste gastos.")),
    Paso("resumen", Icons.Filled.Insights, Azul, "Resumen y Excel del año",
        "En el inicio, el botón Resumen te muestra lo de hoy, ayer, la semana, el mes o el año.",
        pasos = listOf(
            "Escoge el periodo y si quieres todos los colegios o uno solo.",
            "Ves cuánto cotizaste, cuánto cobraste, las notas de la bitácora y las fotos.",
            "\"Compartir resumen\" lo manda por WhatsApp en un mensaje.",
            "Abajo, \"Excel del año para el contador\" saca en un Excel todas las cuentas de cobro, cotizaciones y gastos del año, con totales por colegio y por mes."),
        tips = listOf("El Excel del año sirve para la declaración de renta: mándaselo al contador.")),
    Paso("sin_internet", Icons.Filled.CloudOff, AzulClaro, "Cuando no hay señal",
        "En los colegios a veces no hay internet. Igual puedes seguir trabajando.",
        pasos = listOf(
            "Anota en la bitácora, toma fotos, haz cotizaciones y anota gastos como siempre.",
            "Quedan guardados en el celular con la etiqueta \"Por subir\".",
            "Cuando vuelva la señal se suben solos. También puedes tocar \"Subir ya\" en el inicio."),
        tips = listOf(
            "Lo que necesita internet: las cuentas de cobro, el Resumen, el Excel del año y borrar cosas ya subidas.",
            "No borres la app ni sus datos si hay cosas \"Por subir\": se perderían.")),
    Paso("permisos", Icons.Filled.Security, Verde, "Permisos del celular",
        "La app te pide algunos permisos la primera vez que los necesita. Dale \"Permitir\" para que todo funcione:",
        pasos = listOf(
            "Notificaciones: para el recordatorio de las 5 p. m.",
            "Ubicación: para que la bitácora guarde dónde estabas.",
            "Si el celular pregunta por la cámara o el micrófono (al tomar fotos o dictar), también dale permitir."),
        tips = listOf("Si dijiste que no por error, entra a Ajustes del celular > Aplicaciones > J.C. Mantenimiento > Permisos.")),
    Paso("listo", Icons.Filled.CheckCircle, Naranja, "¡Listo!",
        "Ya sabes usar toda la app. Si se te olvida algo, toca el botón ? en cualquier pantalla.",
        tips = listOf("Un buen día de trabajo: entra al colegio, anota en la bitácora, toma las fotos de antes y después, y al final pasa la bitácora a cotización.")),
)

/** Posición del tema [clave] en la guía (0 si no existe). */
fun temaTutorial(clave: String?): Int = pasos.indexOfFirst { it.clave == clave }.coerceAtLeast(0)

/** Guía completa. Sale la primera vez y se abre con el botón ? del inicio o de cada pantalla. */
@Composable
fun TutorialScreen(inicio: Int = 0, onTerminar: () -> Unit) {
    val estado = rememberPagerState(initialPage = inicio) { pasos.size }
    val scope = rememberCoroutineScope()
    val ultimo = estado.currentPage == pasos.lastIndex
    var verTemas by remember { mutableStateOf(false) }
    BackHandler { if (estado.currentPage > 0) scope.launch { estado.animateScrollToPage(estado.currentPage - 1) } else onTerminar() }

    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Azul, Color(0xFF2E3B5E))))
            .systemBarsPadding().padding(20.dp)
    ) {
        Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { verTemas = true }) {
                Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, tint = Color.White)
                Spacer(Modifier.width(6.dp))
                Text("Temas · ${estado.currentPage + 1} de ${pasos.size}", color = Color.White)
            }
            Spacer(Modifier.weight(1f))
            if (!ultimo) TextButton(onClick = onTerminar) { Text("Cerrar", color = Color.White) }
        }
        HorizontalPager(state = estado, modifier = Modifier.weight(1f)) { i ->
            val p = pasos[i]
            Card(
                Modifier.fillMaxSize().padding(vertical = 12.dp, horizontal = 4.dp),
                shape = RoundedCornerShape(32.dp),
            ) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(88.dp).clip(CircleShape).background(p.color.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                        Icon(p.icono, contentDescription = null, tint = p.color, modifier = Modifier.size(46.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(p.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(10.dp))
                    Text(p.texto, fontSize = 17.sp, lineHeight = 24.sp, textAlign = TextAlign.Center)
                    if (p.pasos.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        p.pasos.forEachIndexed { n, t ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.Top) {
                                Box(Modifier.size(26.dp).clip(CircleShape).background(p.color), contentAlignment = Alignment.Center) {
                                    Text("${n + 1}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                }
                                Spacer(Modifier.width(10.dp))
                                Text(t, fontSize = 16.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 2.dp))
                            }
                        }
                    }
                    if (p.tips.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Surface(color = p.color.copy(alpha = 0.08f), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(14.dp)) {
                                Text("Consejos", fontWeight = FontWeight.Bold, color = p.color)
                                p.tips.forEach { t ->
                                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                                        Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = p.color, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(t, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, lineHeight = 21.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Puntos de avance.
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center) {
            repeat(pasos.size) { i ->
                val activo = i == estado.currentPage
                val ancho by animateDpAsState(if (activo) 20.dp else 7.dp, label = "punto")
                val color by animateColorAsState(if (activo) Naranja else Color.White.copy(alpha = 0.4f), label = "color")
                Box(Modifier.padding(horizontal = 3.dp).height(7.dp).width(ancho).clip(CircleShape).background(color))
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

    if (verTemas) {
        AlertDialog(
            onDismissRequest = { verTemas = false },
            title = { Text("Temas de la guía") },
            text = {
                LazyColumn(Modifier.heightIn(max = 460.dp)) {
                    itemsIndexed(pasos) { i, p ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .clickable { verTemas = false; scope.launch { estado.scrollToPage(i) } }
                            .padding(vertical = 10.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(p.icono, contentDescription = null, tint = p.color)
                            Spacer(Modifier.width(12.dp))
                            Text(p.titulo, fontWeight = if (i == estado.currentPage) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { verTemas = false }) { Text("Cerrar") } },
        )
    }
}
