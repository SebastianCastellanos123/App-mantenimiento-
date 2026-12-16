package com.jcmantenimiento.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Sesion

@Composable
fun InicioScreen(
    sesion: Sesion,
    colegios: List<Colegio>,
    error: String?,
    onColegio: (Colegio) -> Unit,
    onRecargar: () -> Unit,
    onSalir: () -> Unit,
    onResumen: () -> Unit,
    onTutorial: () -> Unit,
    onAgregarColegio: (nombre: String, nit: String, listo: () -> Unit) -> Unit,
    pendientes: Int = 0,
    sincronizando: Boolean = false,
    onSincronizar: () -> Unit = {},
) {
  var agregar by remember { mutableStateOf(false) }
  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets(0),
    floatingActionButton = {
        ExtendedFloatingActionButton(
            onClick = onResumen,
            icon = { Icon(Icons.Filled.Insights, contentDescription = null) },
            text = { Text("Resumen", fontWeight = FontWeight.Bold) },
            containerColor = Naranja, contentColor = Color.White,
            modifier = Modifier.navigationBarsPadding(),
        )
    },
  ) { pad ->
    LazyColumn(
        Modifier.fillMaxSize().padding(pad).background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 110.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                    .background(Azul)
                    .statusBarsPadding()
                    .padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 28.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Hola,", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.weight(1f))
                    IconButton(onClick = onTutorial) {
                        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Ver la guía otra vez", tint = Color.White)
                    }
                    IconButton(onClick = onSalir) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión", tint = Color.White)
                    }
                }
                Text(
                    sesion.empresa.nombre,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                sesion.empresa.representante?.let {
                    Text(it, color = Naranja, fontWeight = FontWeight.SemiBold)
                }
                sesion.empresa.nit?.let {
                    Text("NIT $it", color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item {
            Row(
                Modifier.padding(start = 24.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("¿En qué colegio estás?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onRecargar) { Icon(Icons.Filled.Refresh, contentDescription = "Recargar") }
            }
        }
        if (pendientes > 0) item {
            Card(
                Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Arena),
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = Naranja)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (pendientes == 1) "1 cosa por subir" else "$pendientes cosas por subir", fontWeight = FontWeight.Bold)
                        Text("Lo guardaste sin internet. Se sube solo cuando vuelva la señal.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (sincronizando) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                    else TextButton(onClick = onSincronizar) { Text("Subir ya") }
                }
            }
        }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }
        items(colegios, key = { it.id }) { c -> TarjetaColegio(c) { onColegio(c) } }
        item {
            TextButton(onClick = { agregar = true }, modifier = Modifier.padding(horizontal = 16.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(6.dp))
                Text("Agregar colegio", fontWeight = FontWeight.Bold)
            }
        }
    }
    if (agregar) DialogoColegio(null, onGuardar = { n, nit -> onAgregarColegio(n, nit) { agregar = false } }, onCancelar = { agregar = false })
  }
}

@Composable
private fun TarjetaColegio(c: Colegio, onClick: () -> Unit) {
    Card(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clip(CircleShape).background(Naranja.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(iniciales(c), color = Naranja, fontWeight = FontWeight.Black)
            }
            Spacer(Modifier.width(14.dp))
            Text(nombreCorto(c.nombre), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "COLEGIO ALFONSO LOPEZ MICHELSEN IED" -> "Alfonso Lopez Michelsen" */
fun nombreCorto(nombre: String): String =
    nombre.removePrefix("COLEGIO ").removeSuffix(" IED").lowercase()
        .split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }

private fun iniciales(c: Colegio): String =
    c.sigla ?: nombreCorto(c.nombre).split(' ').take(2).joinToString("") { it.take(1) }
