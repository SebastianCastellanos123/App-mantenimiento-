package com.jcmantenimiento.app.ui

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.bitacora.Ubicacion
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.NotaBitacora
import com.jcmantenimiento.app.excel.XlsxCotizacion
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val zona = ZoneId.of("America/Bogota")
private val fmtHora = DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es-CO"))

@Composable
fun BitacoraScreen(
    colegio: Colegio,
    dia: LocalDate,
    notas: List<NotaBitacora>,
    cargando: Boolean,
    anotando: Boolean,
    error: String?,
    onDia: (LocalDate) -> Unit,
    onAnotar: (String, onListo: () -> Unit) -> Unit,
    onBorrar: (NotaBitacora) -> Unit,
    onPasarACotizacion: (List<NotaBitacora>) -> Unit,
    onAviso: (String) -> Unit,
    onVolver: () -> Unit,
) {
    val context = LocalContext.current
    val esHoy = dia == LocalDate.now(zona)
    var texto by rememberSaveable { mutableStateOf("") }
    var porBorrar by remember { mutableStateOf<NotaBitacora?>(null) }
    var elegir by remember { mutableStateOf(false) }
    val lista = rememberLazyListState()
    LaunchedEffect(notas.size) { if (notas.isNotEmpty()) lista.animateScrollToItem(notas.size) }

    // Dictado: el reconocimiento de voz de Android escribe lo que se dice.
    val voz = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let {
                texto = if (texto.isBlank()) it.replaceFirstChar(Char::uppercase) else "$texto $it"
            }
        }
    }
    // El permiso de ubicación se pide la primera vez que se anota; si lo niega, igual se guarda.
    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        onAnotar(texto) { texto = "" }
    }
    fun enviar() {
        if (texto.isBlank()) return
        if (Ubicacion.hayPermiso(context)) onAnotar(texto) { texto = "" }
        else permiso.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Surface(shadowElevation = 12.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Column(Modifier.navigationBarsPadding().imePadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    if (esHoy) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            OutlinedTextField(
                                value = texto, onValueChange = { texto = it },
                                placeholder = { Text("¿Qué estás haciendo?") },
                                maxLines = 5,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(22.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledTonalIconButton(
                                onClick = {
                                    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
                                        .putExtra(RecognizerIntent.EXTRA_PROMPT, "Cuenta qué estás haciendo")
                                    try { voz.launch(i) } catch (e: Exception) { onAviso("Este celular no tiene dictado por voz.") }
                                },
                                modifier = Modifier.size(54.dp),
                            ) { Icon(Icons.Filled.Mic, contentDescription = "Dictar por voz") }
                            Spacer(Modifier.width(6.dp))
                            FilledIconButton(
                                onClick = ::enviar,
                                enabled = texto.isNotBlank() && !anotando,
                                modifier = Modifier.size(54.dp),
                            ) {
                                if (anotando) CircularProgressIndicator(Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                                else Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Guardar nota")
                            }
                        }
                    } else {
                        Button(onClick = { onDia(LocalDate.now(zona)) }, modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(18.dp)) { Text("Volver a hoy", fontWeight = FontWeight.Bold) }
                    }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            state = lista,
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item {
                Encabezado("Bitácora", nombreCorto(colegio.nombre), onVolver, ayuda = "bitacora") {
                    if (notas.isNotEmpty()) TextButton(onClick = { elegir = true }) {
                        Icon(Icons.Filled.RequestQuote, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(6.dp)); Text("Pasar a cotización", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
                Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onDia(dia.minusDays(1)) }) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Día anterior") }
                    Text(
                        if (esHoy) "Hoy, ${XlsxCotizacion.fechaLarga(dia)}" else XlsxCotizacion.fechaLarga(dia).replaceFirstChar(Char::uppercase),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                    IconButton(onClick = { onDia(dia.plusDays(1)) }, enabled = !esHoy) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = "Día siguiente")
                    }
                }
            }
            if (cargando) item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }
            if (!cargando && notas.isEmpty() && error == null) item {
                Text(
                    if (esHoy) "Cuenta lo que vas haciendo: escríbelo o toca el micrófono y dilo. Queda la hora y dónde estabas."
                    else "Ese día no hay notas en este colegio.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp),
                )
            }
            items(notas, key = { it.id }) { n -> FilaNota(n, onMapa = { lat, lng ->
                val geo = Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(nombreCorto(colegio.nombre))})")
                try { context.startActivity(Intent(Intent.ACTION_VIEW, geo)) } catch (e: Exception) { onAviso("No hay app de mapas.") }
            }, onBorrar = { porBorrar = n }) }
        }
    }

    if (elegir) {
        val marcadas = remember { mutableStateListOf<String>().apply { addAll(notas.map { it.id }) } }
        AlertDialog(
            onDismissRequest = { elegir = false },
            title = { Text("¿Qué notas pasan a la cotización?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(notas, key = { it.id }) { n ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                            Checkbox(checked = n.id in marcadas, onCheckedChange = { if (it) marcadas.add(n.id) else marcadas.remove(n.id) })
                            Column(Modifier.padding(top = 12.dp)) {
                                Text(n.momento.atZoneSameInstant(zona).format(fmtHora), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                Text(n.texto)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { elegir = false; onPasarACotizacion(notas.filter { it.id in marcadas }) }, enabled = marcadas.isNotEmpty()) {
                    Text("Armar cotización", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { elegir = false }) { Text("Cancelar") } },
        )
    }

    porBorrar?.let { n ->
        AlertDialog(
            onDismissRequest = { porBorrar = null },
            title = { Text("¿Borrar esta nota?") },
            text = { Text(n.texto) },
            confirmButton = { TextButton(onClick = { onBorrar(n); porBorrar = null }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { porBorrar = null }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun FilaNota(n: NotaBitacora, onMapa: (Double, Double) -> Unit, onBorrar: () -> Unit) {
    Row(Modifier.padding(start = 20.dp, end = 12.dp)) {
        // Línea de tiempo: punto y raya.
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(18.dp)) {
            Spacer(Modifier.height(20.dp))
            Box(Modifier.size(12.dp).clip(CircleShape).background(Naranja))
            Box(Modifier.width(2.dp).height(90.dp).background(Naranja.copy(alpha = 0.25f)))
        }
        Spacer(Modifier.width(10.dp))
        Card(
            Modifier.padding(vertical = 6.dp).fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(1.dp),
        ) {
            Column(Modifier.padding(start = 14.dp, top = 10.dp, bottom = 6.dp, end = 4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(n.momento.atZoneSameInstant(zona).format(fmtHora), fontWeight = FontWeight.Bold, color = Azul,
                        modifier = Modifier.weight(1f))
                    if (com.jcmantenimiento.app.data.Local.esLocal(n.id)) Text("Por subir", color = Naranja,
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onBorrar, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Borrar nota", modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Text(n.texto, modifier = Modifier.padding(end = 10.dp))
                if (n.lat != null && n.lng != null) {
                    TextButton(onClick = { onMapa(n.lat, n.lng) }, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Icon(Icons.Filled.Place, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp)); Text("Ver dónde en el mapa")
                    }
                } else {
                    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOff, contentDescription = null, modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(4.dp))
                        Text("Sin ubicación", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
