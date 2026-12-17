package com.jcmantenimiento.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Foto
import com.jcmantenimiento.app.data.TipoFoto

@Composable
fun InformesScreen(
    colegio: Colegio,
    fotos: List<Foto>,
    cargando: Boolean,
    error: String?,
    miniatura: (String) -> ImageBitmap?,
    versionMiniaturas: Int,
    onTrabajo: (String) -> Unit,
    onVolver: () -> Unit,
) {
    var nuevo by remember { mutableStateOf(false) }
    // Un "trabajo" agrupa las fotos de antes y después de una misma obra.
    val trabajos = fotos.groupBy { it.trabajo }.toList().sortedByDescending { (_, l) -> l.maxOf { it.momento } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nuevo = true },
                icon = { Icon(Icons.Filled.AddAPhoto, contentDescription = null) },
                text = { Text("Nuevo trabajo", fontWeight = FontWeight.Bold) },
                containerColor = Naranja, contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Encabezado("Fotos antes y después", nombreCorto(colegio.nombre), onVolver, ayuda = "fotos") }
            if (cargando) item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }
            if (!cargando && trabajos.isEmpty() && error == null) item {
                Text(
                    "Todavía no hay fotos en este colegio.\nToca \"Nuevo trabajo\", ponle nombre (por ejemplo \"Limpieza de cubiertas\") y toma las fotos de antes.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp),
                )
            }
            items(trabajos, key = { it.first }) { (trabajo, lista) ->
                val antes = lista.count { it.tipo == TipoFoto.ANTES }
                val despues = lista.size - antes
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { onTrabajo(trabajo) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(2.dp),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(trabajo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("$antes antes · $despues después", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            lista.takeLast(4).forEach { f ->
                                key(versionMiniaturas) { Miniatura(miniatura(f.ruta), Modifier.size(64.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (nuevo) {
        var nombre by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { nuevo = false },
            title = { Text("Nuevo trabajo") },
            text = {
                OutlinedTextField(
                    value = nombre, onValueChange = { nombre = it },
                    label = { Text("¿Qué trabajo es?") },
                    placeholder = { Text("Ej: Limpieza de cubiertas") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = { if (nombre.isNotBlank()) { nuevo = false; onTrabajo(nombre.trim()) } }) {
                    Text("Seguir", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { nuevo = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
fun Miniatura(img: ImageBitmap?, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(14.dp)).background(Arena), contentAlignment = Alignment.Center) {
        if (img != null) Image(img, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}
