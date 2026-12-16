package com.jcmantenimiento.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.data.ItemCotizacion
import com.jcmantenimiento.app.data.ItemPrecio
import com.jcmantenimiento.app.data.Redactor
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Mic
import com.jcmantenimiento.app.excel.XlsxCotizacion
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorCotizacionScreen(
    colegio: Colegio,
    inicial: Cotizacion,
    precios: List<ItemPrecio>,
    ocupado: Boolean,
    onGuardar: (Cotizacion, conExcel: Boolean) -> Unit,
    onVolver: () -> Unit,
) {
    // Se reinicia cuando llega la versión guardada (cambia el id).
    var titulo by remember(inicial) { mutableStateOf(inicial.titulo) }
    var fecha by remember(inicial) { mutableStateOf(inicial.fecha) }
    var intro by remember(inicial) { mutableStateOf(inicial.introduccion) }
    val items = remember(inicial) { inicial.items.toMutableStateList() }

    val actual = inicial.copy(titulo = titulo.trim(), fecha = fecha, introduccion = intro.trim(), items = items.toList())
    val cambios = actual != inicial

    var editando by remember { mutableStateOf<Int?>(null) }        // -1 = ítem nuevo
    var elegirFecha by remember { mutableStateOf(false) }
    var confirmarSalida by remember { mutableStateOf(false) }

    val salir = { if (cambios) confirmarSalida = true else onVolver() }
    BackHandler(onBack = salir)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Surface(shadowElevation = 12.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Total", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text(pesos(actual.total), style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black, color = Azul)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onGuardar(actual, false) },
                            enabled = !ocupado,
                            modifier = Modifier.weight(1f).height(52.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) { Text("Guardar", fontWeight = FontWeight.Bold) }
                        Button(
                            onClick = { onGuardar(actual, true) },
                            enabled = !ocupado,
                            modifier = Modifier.weight(1.4f).height(52.dp),
                            shape = RoundedCornerShape(18.dp),
                        ) {
                            if (ocupado) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                            else {
                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Sacar Excel", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Encabezado(
                    if (inicial.id == null) "Nueva cotización" else "Editar cotización",
                    nombreCorto(colegio.nombre),
                    salir,
                )
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = titulo, onValueChange = { titulo = it },
                        label = { Text("Trabajo") },
                        placeholder = { Text("Ej: Ornamentación Ágora") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    )
                    Surface(
                        onClick = { elegirFecha = true },
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Naranja)
                            Spacer(Modifier.width(12.dp))
                            Text("Bogotá D.C, ${XlsxCotizacion.fechaLarga(fecha)}", modifier = Modifier.weight(1f))
                            Text("Cambiar", color = Naranja, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    OutlinedTextField(
                        value = intro, onValueChange = { intro = it },
                        label = { Text("Texto antes de la tabla") },
                        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                        minLines = 2,
                    )
                    Text("Ítems", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }
            itemsIndexed(items) { i, it ->
                TarjetaItem(i + 1, it, onClick = { editando = i }, onBorrar = { items.removeAt(i) })
            }
            item {
                OutlinedButton(
                    onClick = { editando = -1 },
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().height(56.dp),
                    shape = RoundedCornerShape(20.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Agregar ítem", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    editando?.let { idx ->
        DialogoItem(
            inicial = items.getOrNull(idx),
            precios = precios,
            onListo = { nuevo -> if (idx == -1) items.add(nuevo) else items[idx] = nuevo; editando = null },
            onCancelar = { editando = null },
        )
    }

    if (elegirFecha) {
        val estado = rememberDatePickerState(
            initialSelectedDateMillis = fecha.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { elegirFecha = false },
            confirmButton = {
                TextButton(onClick = {
                    estado.selectedDateMillis?.let { fecha = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }
                    elegirFecha = false
                }) { Text("Listo") }
            },
            dismissButton = { TextButton(onClick = { elegirFecha = false }) { Text("Cancelar") } },
        ) { DatePicker(estado) }
    }

    if (confirmarSalida) {
        AlertDialog(
            onDismissRequest = { confirmarSalida = false },
            title = { Text("¿Salir sin guardar?") },
            text = { Text("Los cambios de esta cotización se pierden.") },
            confirmButton = { TextButton(onClick = { confirmarSalida = false; onVolver() }) { Text("Salir sin guardar") } },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text("Seguir editando") } },
        )
    }
}

@Composable
private fun TarjetaItem(n: Int, it: ItemCotizacion, onClick: () -> Unit, onBorrar: () -> Unit) {
    Card(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(1.dp),
    ) {
        Row(Modifier.padding(start = 14.dp, top = 14.dp, bottom = 14.dp, end = 4.dp)) {
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(Naranja.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) { Text("$n", color = Naranja, fontWeight = FontWeight.Black) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(it.descripcion, maxLines = 4, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Text(
                    "${cantidad(it.cantidad)} × ${pesos(it.valorUnitario)}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (it.valorUnitario <= 0) Text("Falta el precio: tócalo para ponerlo", fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error)
                else Text(pesos(it.total), fontWeight = FontWeight.Bold, color = Azul)
            }
            IconButton(onClick = onBorrar) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Quitar ítem", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun DialogoItem(
    inicial: ItemCotizacion?,
    precios: List<ItemPrecio>,
    onListo: (ItemCotizacion) -> Unit,
    onCancelar: () -> Unit,
) {
    var descripcion by remember { mutableStateOf(inicial?.descripcion.orEmpty()) }
    var cant by remember { mutableStateOf(inicial?.cantidad?.let(::cantidad) ?: "1") }
    var valor by remember { mutableStateOf(inicial?.valorUnitario?.takeIf { it > 0 }?.toLong()?.toString().orEmpty()) }
    var falta by remember { mutableStateOf<String?>(null) }
    // Opción 2: decirlo normal ("instalé un bombillo en el salón 5") y convertirlo a como él escribe.
    var normal by remember { mutableStateOf("") }
    val context = androidx.compose.ui.platform.LocalContext.current
    fun convertir(t: String) {
        val p = Redactor.formal(t)
        descripcion = p.descripcion
        cant = cantidad(p.cantidad)
    }
    val voz = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == android.app.Activity.RESULT_OK) {
            r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { normal = it; convertir(it) }
        }
    }

    val sugerencias = remember(descripcion, precios) { Redactor.parecidos(descripcion, precios) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (inicial == null) "Agregar ítem" else "Editar ítem") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(16.dp), color = Arena) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Dilo normal y la app lo escribe como en tus cotizaciones",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = normal, onValueChange = { normal = it },
                                placeholder = { Text("Ej: instalé un bombillo en el salón 5") },
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp), maxLines = 3,
                            )
                            IconButton(onClick = {
                                val i = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
                                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "¿Qué hiciste?")
                                try { voz.launch(i) } catch (e: Exception) {
                                    android.widget.Toast.makeText(context, "Este celular no tiene dictado por voz.", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }) { Icon(Icons.Filled.Mic, contentDescription = "Decirlo por voz", tint = Naranja) }
                        }
                        TextButton(onClick = { convertir(normal) }, enabled = normal.isNotBlank()) {
                            Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("Convertir", fontWeight = FontWeight.Bold)
                        }
                    }
                }
                OutlinedTextField(
                    value = descripcion, onValueChange = { descripcion = it },
                    label = { Text("Descripción del trabajo") },
                    supportingText = { Text("Puedes escribirla directo o corregir la convertida") },
                    minLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
                )
                if (sugerencias.isNotEmpty()) {
                    Text("Parecido a lo que ya has cotizado (toca para usarlo):", style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    sugerencias.forEach { p ->
                        Surface(
                            onClick = { descripcion = p.descripcion; valor = p.valorUnitario.toLong().toString() },
                            shape = RoundedCornerShape(14.dp),
                            color = Arena,
                        ) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp), tint = Naranja)
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(p.descripcion, maxLines = 3, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                    Text(pesos(p.valorUnitario), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = cant, onValueChange = { t -> cant = t.filter { it.isDigit() || it == ',' || it == '.' } },
                        label = { Text("Cantidad") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(0.8f), shape = RoundedCornerShape(14.dp),
                    )
                    OutlinedTextField(
                        value = valor, onValueChange = { t -> valor = t.filter(Char::isDigit).take(13) },
                        label = { Text("Valor unitario") }, singleLine = true, prefix = { Text("$ ") },
                        visualTransformation = MilesTransformation,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.2f), shape = RoundedCornerShape(14.dp),
                    )
                }
                val c = leerCantidad(cant); val v = leerPesos(valor)
                if (c != null && v != null) Text("Total: ${pesos(c * v)}", fontWeight = FontWeight.Bold, color = Azul)
                falta?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val c = leerCantidad(cant); val v = leerPesos(valor)
                falta = when {
                    descripcion.isBlank() -> "Escribe la descripción."
                    c == null || c <= 0 -> "Revisa la cantidad."
                    v == null -> "Escribe el valor unitario."
                    else -> null
                }
                if (falta == null) onListo(ItemCotizacion(c!!, descripcion.trim(), v!!))
            }) { Text("Listo", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
