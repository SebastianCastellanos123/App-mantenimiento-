package com.jcmantenimiento.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Foto
import com.jcmantenimiento.app.data.TipoFoto

@Composable
fun FotosTrabajoScreen(
    colegio: Colegio,
    trabajo: String,
    fotos: List<Foto>,
    progreso: String?,
    ocupado: Boolean,
    miniatura: (String) -> ImageBitmap?,
    versionMiniaturas: Int,
    nuevaUriCamara: () -> Uri,
    onAgregar: (TipoFoto, List<Uri>) -> Unit,
    onBorrar: (Foto) -> Unit,
    onSacarWord: () -> Unit,
    marcar: Boolean,
    onMarcar: (Boolean) -> Unit,
    onVolver: () -> Unit,
) {
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val tipo = TipoFoto.entries[pestana]
    val delTrabajo = fotos.filter { it.trabajo == trabajo }
    val visibles = delTrabajo.filter { it.tipo == tipo }
    var viendo by remember { mutableStateOf<Foto?>(null) }

    // Cámara: la foto se guarda en un archivo temporal y luego se sube.
    var uriCamara by remember { mutableStateOf<Uri?>(null) }
    val camara = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = uriCamara
        if (ok && u != null) onAgregar(tipo, listOf(u))
    }
    // Galería: el selector de fotos de Android, no pide permisos.
    val galeria = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) onAgregar(tipo, uris)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            Surface(shadowElevation = 12.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp)) {
                    progreso?.let {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp)); Text(it)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    // Marca de evidencia: fecha, hora, colegio y trabajo escritos sobre la foto.
                    Row(Modifier.fillMaxWidth().clickable { onMarcar(!marcar) }.padding(bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Marcar fecha, hora y colegio", fontWeight = FontWeight.SemiBold)
                            Text(if (marcar) "Se escriben en las fotos nuevas, abajo a la izquierda" else "Las fotos nuevas quedan sin marca",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = marcar, onCheckedChange = onMarcar)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { nuevaUriCamara().also { uriCamara = it; camara.launch(it) } },
                            enabled = progreso == null,
                            modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp),
                        ) {
                            Icon(Icons.Filled.PhotoCamera, contentDescription = null); Spacer(Modifier.width(8.dp))
                            Text("Cámara", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { galeria.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = progreso == null,
                            colors = ButtonDefaults.buttonColors(containerColor = Azul),
                            modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(18.dp),
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null); Spacer(Modifier.width(8.dp))
                            Text("Galería", fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onSacarWord,
                        enabled = !ocupado && progreso == null && delTrabajo.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(18.dp),
                    ) {
                        if (ocupado) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else {
                            Icon(Icons.Filled.Description, contentDescription = null); Spacer(Modifier.width(8.dp))
                            Text("Sacar informes en Word", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad)) {
            Encabezado(trabajo, nombreCorto(colegio.nombre), onVolver, ayuda = "fotos")
            TabRow(
                selectedTabIndex = pestana,
                containerColor = Color.Transparent,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                TipoFoto.entries.forEachIndexed { i, t ->
                    val n = delTrabajo.count { it.tipo == t }
                    Tab(selected = pestana == i, onClick = { pestana = i },
                        text = { Text("${if (t == TipoFoto.ANTES) "Antes" else "Después"} ($n)", fontWeight = FontWeight.Bold) })
                }
            }
            if (visibles.isEmpty()) {
                Text(
                    if (tipo == TipoFoto.ANTES) "Toma o escoge las fotos de cómo estaba antes del trabajo."
                    else "Cuando termines, toma o escoge las fotos de cómo quedó.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visibles, key = { it.id }) { f ->
                    key(versionMiniaturas) {
                        Miniatura(miniatura(f.ruta), Modifier.aspectRatio(1f).clickable { viendo = f })
                    }
                }
            }
        }
    }

    viendo?.let { f ->
        var confirmar by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { viendo = null },
            text = {
                Column {
                    val img = remember(f.ruta, versionMiniaturas) { miniatura(f.ruta) }
                    if (img != null) Image(img, contentDescription = null, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp).clip(RoundedCornerShape(16.dp)))
                    if (confirmar) Text("¿Quitar esta foto del informe? No se puede deshacer.",
                        modifier = Modifier.padding(top = 12.dp))
                }
            },
            confirmButton = {
                if (confirmar) TextButton(onClick = { onBorrar(f); viendo = null }) {
                    Text("Sí, quitarla", color = MaterialTheme.colorScheme.error)
                } else TextButton(onClick = { confirmar = true }) { Text("Quitar foto", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { viendo = null }) { Text("Cerrar") } },
        )
    }
}
