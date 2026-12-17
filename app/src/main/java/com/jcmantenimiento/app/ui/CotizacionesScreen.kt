package com.jcmantenimiento.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.excel.XlsxCotizacion

@Composable
fun CotizacionesScreen(
    colegio: Colegio,
    cotizaciones: List<Cotizacion>,
    cargando: Boolean,
    error: String?,
    onNueva: () -> Unit,
    onAbrir: (Cotizacion) -> Unit,
    onBorrar: (Cotizacion) -> Unit,
    colegios: List<Colegio>,
    onDuplicar: (Cotizacion, Colegio) -> Unit,
    onVolver: () -> Unit,
) {
    var porBorrar by remember { mutableStateOf<Cotizacion?>(null) }
    var porDuplicar by remember { mutableStateOf<Cotizacion?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNueva,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Nueva cotización", fontWeight = FontWeight.Bold) },
                containerColor = Naranja,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Encabezado("Cotizaciones", nombreCorto(colegio.nombre), onVolver, ayuda = "cotizaciones") }
            if (cargando) item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }
            if (!cargando && cotizaciones.isEmpty() && error == null) item {
                Text(
                    "Todavía no hay cotizaciones para este colegio.\nToca \"Nueva cotización\" para hacer la primera.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(24.dp),
                )
            }
            items(cotizaciones, key = { it.id!! }) { c ->
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { onAbrir(c) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(2.dp),
                ) {
                    Row(Modifier.padding(start = 18.dp, top = 14.dp, bottom = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${XlsxCotizacion.fechaLarga(c.fecha)} · ${c.items.size} ${if (c.items.size == 1) "ítem" else "ítems"}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(pesos(c.total), color = Naranja, fontWeight = FontWeight.Bold)
                            if (com.jcmantenimiento.app.data.Local.esLocal(c.id)) Text("Guardada en el celular · por subir",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { porDuplicar = c }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicar cotización",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { porBorrar = c }) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Borrar cotización",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    porDuplicar?.let { c ->
        AlertDialog(
            onDismissRequest = { porDuplicar = null },
            title = { Text("Duplicar \"${c.titulo}\"") },
            text = {
                Column {
                    Text("Sale una cotización nueva con los mismos ítems y la fecha de hoy. ¿Para qué colegio?",
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(colegios, key = { it.id }) { destino ->
                            Text(
                                nombreCorto(destino.nombre) + if (destino.id == colegio.id) " (este colegio)" else "",
                                fontWeight = if (destino.id == colegio.id) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.fillMaxWidth().clickable { porDuplicar = null; onDuplicar(c, destino) }
                                    .padding(vertical = 12.dp),
                            )
                            HorizontalDivider()
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { porDuplicar = null }) { Text("Cancelar") } },
        )
    }

    porBorrar?.let { c ->
        AlertDialog(
            onDismissRequest = { porBorrar = null },
            title = { Text("¿Borrar esta cotización?") },
            text = { Text("\"${c.titulo}\" por ${pesos(c.total)}. No se puede deshacer.") },
            confirmButton = {
                TextButton(onClick = { onBorrar(c); porBorrar = null }) {
                    Text("Borrar", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { porBorrar = null }) { Text("Cancelar") } },
        )
    }
}
