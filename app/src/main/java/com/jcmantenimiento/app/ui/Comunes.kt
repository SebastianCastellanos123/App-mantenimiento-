package com.jcmantenimiento.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Abre la guía en un tema (lo pone la actividad); null = sin botón de ayuda. */
val LocalAyuda = androidx.compose.runtime.staticCompositionLocalOf<((String) -> Unit)?> { null }

/** Botón ? que abre la guía en el tema [tema]. */
@Composable
fun BotonAyuda(tema: String, tinte: Color = Color.White) {
    val ayuda = LocalAyuda.current ?: return
    IconButton(onClick = { ayuda(tema) }) {
        Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = "Ayuda", tint = tinte)
    }
}

/** Encabezado azul redondeado que usan las pantallas internas. Con [ayuda], muestra el botón ? de ese tema. */
@Composable
fun Encabezado(titulo: String, subtitulo: String?, onVolver: () -> Unit, ayuda: String? = null, acciones: @Composable RowScope.() -> Unit = {}) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(Azul)
            .statusBarsPadding()
            .padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 22.dp)
    ) {
        Row {
            IconButton(onClick = onVolver) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            acciones()
            ayuda?.let { BotonAyuda(it) }
        }
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(titulo, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            subtitulo?.let { Text(it, color = Naranja, fontWeight = FontWeight.SemiBold) }
        }
    }
}

/**
 * Barra de abajo de los editores: Guardar, o guardar y sacar el documento en Excel o en PDF
 * para mandarlo por WhatsApp o correo.
 */
@Composable
fun BotonesGuardar(ocupado: Boolean, onGuardar: (com.jcmantenimiento.app.Formato?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onGuardar(null) }, enabled = !ocupado,
            modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 8.dp),
        ) { Text("Guardar", fontWeight = FontWeight.Bold) }
        if (ocupado) Box(Modifier.weight(2f).height(52.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator(Modifier.size(26.dp), strokeWidth = 3.dp)
        } else {
            Button(
                onClick = { onGuardar(com.jcmantenimiento.app.Formato.EXCEL) },
                modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D6F42)),
            ) {
                Icon(androidx.compose.material.icons.Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp)); Text("Excel", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onGuardar(com.jcmantenimiento.app.Formato.PDF) },
                modifier = Modifier.weight(1f).height(52.dp), shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB3261E)),
            ) {
                Icon(androidx.compose.material.icons.Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp)); Text("PDF", fontWeight = FontWeight.Bold)
            }
        }
    }
}
