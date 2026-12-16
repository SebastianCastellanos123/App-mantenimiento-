package com.jcmantenimiento.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Share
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
import com.jcmantenimiento.app.data.CuentaCobro
import com.jcmantenimiento.app.excel.XlsxCuentaCobro
import java.time.Instant
import java.time.ZoneOffset

@Composable
fun CuentasScreen(
    colegio: Colegio,
    cuentas: List<CuentaCobro>,
    cargando: Boolean,
    error: String?,
    onNueva: () -> Unit,
    onAbrir: (CuentaCobro) -> Unit,
    onBorrar: (CuentaCobro) -> Unit,
    onVolver: () -> Unit,
) {
    var porBorrar by remember { mutableStateOf<CuentaCobro?>(null) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNueva,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Nueva cuenta de cobro", fontWeight = FontWeight.Bold) },
                containerColor = Naranja, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Encabezado("Cuentas de cobro", nombreCorto(colegio.nombre), onVolver) }
            if (cargando) item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }
            if (!cargando && cuentas.isEmpty() && error == null) item {
                Text("Todavía no hay cuentas de cobro para este colegio.", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp))
            }
            items(cuentas, key = { it.id!! }) { c ->
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { onAbrir(c) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(2.dp),
                ) {
                    Row(Modifier.padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("No. ${c.numeroTexto}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(c.concepto, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(XlsxCuentaCobro.fecha(c.fecha), color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium)
                            Text(pesos(c.valor), color = Naranja, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { porBorrar = c }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Borrar cuenta de cobro",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
    porBorrar?.let { c ->
        AlertDialog(
            onDismissRequest = { porBorrar = null },
            title = { Text("¿Borrar la cuenta No. ${c.numeroTexto}?") },
            text = { Text("${pesos(c.valor)} · ${c.concepto}\nNo se puede deshacer.") },
            confirmButton = { TextButton(onClick = { onBorrar(c); porBorrar = null }) { Text("Borrar", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { porBorrar = null }) { Text("Cancelar") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorCuentaScreen(
    colegio: Colegio,
    inicial: CuentaCobro,
    cotizaciones: List<Cotizacion>,
    ocupado: Boolean,
    onGuardar: (CuentaCobro, conExcel: Boolean) -> Unit,
    onVolver: () -> Unit,
) {
    var numero by remember(inicial) { mutableStateOf(inicial.numero.toString()) }
    var fecha by remember(inicial) { mutableStateOf(inicial.fecha) }
    var valor by remember(inicial) { mutableStateOf(if (inicial.valor > 0) inicial.valor.toLong().toString() else "") }
    var concepto by remember(inicial) { mutableStateOf(inicial.concepto) }
    var cotizacionId by remember(inicial) { mutableStateOf(inicial.cotizacionId) }
    var elegirFecha by remember { mutableStateOf(false) }
    var elegirCotizacion by remember { mutableStateOf(false) }

    val actual = inicial.copy(
        numero = numero.toIntOrNull() ?: 0, fecha = fecha, anio = fecha.year,
        valor = leerPesos(valor) ?: 0.0, concepto = concepto.trim(), cotizacionId = cotizacionId,
    )
    BackHandler(onBack = onVolver)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Surface(shadowElevation = 12.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Row(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { onGuardar(actual, false) }, enabled = !ocupado,
                        modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp)) {
                        Text("Guardar", fontWeight = FontWeight.Bold)
                    }
                    Button(onClick = { onGuardar(actual, true) }, enabled = !ocupado,
                        modifier = Modifier.weight(1.4f).height(52.dp), shape = RoundedCornerShape(18.dp)) {
                        if (ocupado) CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                        else {
                            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp)); Text("Sacar Excel", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState())) {
            Encabezado(if (inicial.id == null) "Nueva cuenta de cobro" else "Cuenta No. ${inicial.numeroTexto}",
                nombreCorto(colegio.nombre), onVolver)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (cotizaciones.isNotEmpty()) {
                    OutlinedButton(onClick = { elegirCotizacion = true }, modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(18.dp)) {
                        Icon(Icons.Filled.RequestQuote, contentDescription = null); Spacer(Modifier.width(8.dp))
                        Text("Llenar desde una cotización")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = numero, onValueChange = { t -> numero = t.filter(Char::isDigit).take(5) },
                        label = { Text("Número") }, singleLine = true, suffix = { Text("-${fecha.year}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp),
                    )
                    Surface(onClick = { elegirFecha = true }, shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface, modifier = Modifier.weight(1.3f)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = Naranja)
                            Spacer(Modifier.width(8.dp)); Text(XlsxCuentaCobro.fecha(fecha))
                        }
                    }
                }
                OutlinedTextField(
                    value = valor, onValueChange = { t -> valor = t.filter(Char::isDigit).take(13) },
                    label = { Text("La suma de") }, singleLine = true, prefix = { Text("$ ") },
                    visualTransformation = MilesTransformation,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                )
                leerPesos(valor)?.takeIf { it > 0 }?.let {
                    Text(XlsxCuentaCobro.sumaEnLetras(it), color = Azul, fontWeight = FontWeight.SemiBold)
                }
                OutlinedTextField(
                    value = concepto, onValueChange = { concepto = it },
                    label = { Text("Por concepto de") },
                    placeholder = { Text("Ej: Mantenimiento preventivo y correctivo al sistema hidrosanitario de la institución.") },
                    minLines = 4,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                )
                Text(
                    "Se cobra a: EL ${colegio.nombre}" + (colegio.nit?.let { "\nNIT. No. $it" } ?: "\n(sin NIT registrado)"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }

    if (elegirCotizacion) {
        AlertDialog(
            onDismissRequest = { elegirCotizacion = false },
            title = { Text("¿De cuál cotización?") },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(cotizaciones, key = { it.id!! }) { c ->
                        Column(Modifier.fillMaxWidth().clickable {
                            valor = c.total.toLong().toString()
                            concepto = c.titulo
                            cotizacionId = c.id
                            elegirCotizacion = false
                        }.padding(vertical = 10.dp)) {
                            Text(c.titulo, fontWeight = FontWeight.Bold)
                            Text("${pesos(c.total)} · ${XlsxCuentaCobro.fecha(c.fecha)}", style = MaterialTheme.typography.bodySmall)
                        }
                        HorizontalDivider()
                    }
                }
            },
            confirmButton = { TextButton(onClick = { elegirCotizacion = false }) { Text("Cerrar") } },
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
