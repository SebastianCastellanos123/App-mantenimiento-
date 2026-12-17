package com.jcmantenimiento.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.data.Gasto
import com.jcmantenimiento.app.excel.XlsxCuentaCobro
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

private val Cafe = Color(0xFF7A4E9C)

/**
 * Gastos del colegio (opcional): materiales, ayudantes, transporte...
 * Si se ligan a una cotización, se ve cuánto queda de ese trabajo.
 */
@Composable
fun GastosScreen(
    colegio: Colegio,
    gastos: List<Gasto>,
    cotizaciones: List<Cotizacion>,
    cargando: Boolean,
    error: String?,
    sinSubir: (String?) -> Boolean,
    onGuardar: (Gasto, listo: () -> Unit) -> Unit,
    onBorrar: (Gasto) -> Unit,
    onVolver: () -> Unit,
) {
    var editando by remember { mutableStateOf<Gasto?>(null) }
    var porBorrar by remember { mutableStateOf<Gasto?>(null) }
    val tituloDe = { id: String? -> cotizaciones.firstOrNull { it.id == id }?.titulo }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editando = Gasto(null, colegio.id, null, LocalDate.now(ZoneId.of("America/Bogota")), Gasto.TIPOS[0], "", 0.0) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Anotar gasto", fontWeight = FontWeight.Bold) },
                containerColor = Naranja, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Encabezado("Gastos", nombreCorto(colegio.nombre), onVolver, ayuda = "gastos") }
            item {
                Text("Esto es opcional: anota lo que gastas (materiales, ayudantes, transporte) solo si quieres saber cuánto te queda de cada trabajo.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp))
            }
            if (cargando) item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }

            if (!cargando && gastos.isNotEmpty()) {
                // Cuánto queda de cada trabajo que tiene gastos.
                val porTrabajo = gastos.filter { tituloDe(it.cotizacionId) != null }.groupBy { it.cotizacionId }
                item {
                    Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Azul)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row {
                                Text("Total gastado aquí", color = Color.White.copy(alpha = 0.8f), modifier = Modifier.weight(1f))
                                Text(pesos(gastos.sumOf { it.valor }), color = Color.White, fontWeight = FontWeight.Black)
                            }
                            porTrabajo.forEach { (id, l) ->
                                val cot = cotizaciones.first { it.id == id }
                                val gastado = l.sumOf { it.valor }
                                HorizontalDivider(color = Color.White.copy(alpha = 0.2f))
                                Text(cot.titulo, color = Naranja, fontWeight = FontWeight.Bold)
                                Text("Cotizado ${pesos(cot.total)} − gastado ${pesos(gastado)}", color = Color.White.copy(alpha = 0.8f),
                                    style = MaterialTheme.typography.bodySmall)
                                Text("Te queda ${pesos(cot.total - gastado)}", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
            if (!cargando && gastos.isEmpty() && error == null) item {
                Text("Todavía no hay gastos anotados en este colegio.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp))
            }
            items(gastos, key = { it.id ?: it.hashCode().toString() }) { g ->
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { editando = g },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(2.dp),
                ) {
                    Row(Modifier.padding(start = 18.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(g.descripcion, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("${g.tipo} · ${XlsxCuentaCobro.fecha(g.fecha)}", color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium)
                            tituloDe(g.cotizacionId)?.let { Text("Trabajo: $it", color = Cafe, style = MaterialTheme.typography.bodySmall) }
                            if (sinSubir(g.id)) Text("Por subir", color = Naranja, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(pesos(g.valor), color = Naranja, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { porBorrar = g }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Borrar gasto", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    editando?.let { g ->
        DialogoGasto(g, cotizaciones, onGuardar = { nuevo -> onGuardar(nuevo) { editando = null } }, onCancelar = { editando = null })
    }
    porBorrar?.let { g ->
        AlertDialog(
            onDismissRequest = { porBorrar = null },
            title = { Text("¿Borrar este gasto?") },
            text = { Text("${g.descripcion} · ${pesos(g.valor)}") },
            confirmButton = { TextButton(onClick = { onBorrar(g); porBorrar = null }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { porBorrar = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoGasto(inicial: Gasto, cotizaciones: List<Cotizacion>, onGuardar: (Gasto) -> Unit, onCancelar: () -> Unit) {
    var tipo by remember { mutableStateOf(inicial.tipo) }
    var descripcion by remember { mutableStateOf(inicial.descripcion) }
    var valor by remember { mutableStateOf(if (inicial.valor > 0) inicial.valor.toLong().toString() else "") }
    var fecha by remember { mutableStateOf(inicial.fecha) }
    var cotizacionId by remember { mutableStateOf(inicial.cotizacionId) }
    var elegirFecha by remember { mutableStateOf(false) }
    var elegirTrabajo by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (inicial.id == null) "Anotar gasto" else "Editar gasto") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Gasto.TIPOS.forEach { t ->
                        FilterChip(selected = tipo == t, onClick = { tipo = t }, label = { Text(t) }, shape = RoundedCornerShape(14.dp))
                    }
                }
                OutlinedTextField(
                    value = descripcion, onValueChange = { descripcion = it },
                    label = { Text("¿En qué?") }, placeholder = { Text("Ej: 2 galones de pintura") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                )
                OutlinedTextField(
                    value = valor, onValueChange = { t -> valor = t.filter(Char::isDigit).take(12) },
                    label = { Text("¿Cuánto costó?") }, singleLine = true, prefix = { Text("$ ") },
                    visualTransformation = MilesTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                )
                Surface(onClick = { elegirFecha = true }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Naranja)
                        Spacer(Modifier.width(8.dp)); Text(XlsxCuentaCobro.fecha(fecha))
                    }
                }
                if (cotizaciones.isNotEmpty()) {
                    Surface(onClick = { elegirTrabajo = true }, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("¿De qué trabajo? (opcional)", style = MaterialTheme.typography.bodySmall)
                            Text(cotizaciones.firstOrNull { it.id == cotizacionId }?.titulo ?: "Ninguno en especial", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onGuardar(inicial.copy(tipo = tipo, descripcion = descripcion.trim(), valor = leerPesos(valor) ?: 0.0,
                    fecha = fecha, cotizacionId = cotizacionId))
            }) { Text("Guardar", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )

    if (elegirTrabajo) {
        AlertDialog(
            onDismissRequest = { elegirTrabajo = false },
            title = { Text("¿De qué trabajo?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    item {
                        Text("Ninguno en especial", fontWeight = FontWeight.Bold,
                            modifier = Modifier.fillMaxWidth().clickable { cotizacionId = null; elegirTrabajo = false }.padding(vertical = 12.dp))
                        HorizontalDivider()
                    }
                    items(cotizaciones, key = { it.id ?: it.titulo }) { c ->
                        Column(Modifier.fillMaxWidth().clickable { cotizacionId = c.id; elegirTrabajo = false }.padding(vertical = 10.dp)) {
                            Text(c.titulo, fontWeight = FontWeight.Bold)
                            Text("${pesos(c.total)} · ${XlsxCuentaCobro.fecha(c.fecha)}", style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { elegirTrabajo = false }) { Text("Cerrar") } },
        )
    }

    if (elegirFecha) {
        val estado = rememberDatePickerState(initialSelectedDateMillis = fecha.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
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
}
