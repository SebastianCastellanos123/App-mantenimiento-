package com.jcmantenimiento.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Sesion

private data class Accion(val titulo: String, val detalle: String, val icono: ImageVector, val color: Color, val destino: String? = null)

private val acciones = listOf(
    Accion("Cotizaciones", "Excel o PDF con tu formato, cantidades y precios", Icons.Filled.RequestQuote, Naranja, destino = "cotizaciones"),
    Accion("Fotos antes y después", "Toma las fotos y sale el informe en Word", Icons.Filled.PhotoCamera, Color(0xFF2F7D6D), destino = "fotos"),
    Accion("Bitácora de hoy", "Cuenta qué estás haciendo y dónde", Icons.Filled.EditNote, Color(0xFF3D5A98), destino = "bitacora"),
    Accion("Cuenta de cobro", "Documento equivalente listo para firmar", Icons.Filled.ReceiptLong, Color(0xFF8A5A2B), destino = "cuentas"),
    Accion("Gastos (opcional)", "Materiales, ayudantes… para ver cuánto te queda", Icons.Filled.Payments, Color(0xFF7A4E9C), destino = "gastos"),
)

@Composable
fun ColegioScreen(sesion: Sesion, colegio: Colegio, onCotizaciones: () -> Unit, onFotos: () -> Unit, onBitacora: () -> Unit, onCuentas: () -> Unit, onGastos: () -> Unit, onEditar: (nombre: String, nit: String, listo: () -> Unit) -> Unit, onVolver: () -> Unit) {
    var editar by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(Azul)
                .statusBarsPadding()
                .padding(start = 8.dp, end = 24.dp, top = 8.dp, bottom = 28.dp)
        ) {
            Row {
                IconButton(onClick = onVolver) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver", tint = Color.White)
                }
                Spacer(Modifier.weight(1f))
                BotonAyuda("colegio")
                IconButton(onClick = { editar = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Editar colegio", tint = Color.White)
                }
            }
            Column(Modifier.padding(start = 16.dp)) {
                Text(nombreCorto(colegio.nombre), color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(sesion.empresa.nombre, color = Naranja, fontWeight = FontWeight.SemiBold)
                Text(colegio.nit?.let { "NIT $it" } ?: "Sin NIT: tócalo en el lápiz para agregarlo",
                    color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(16.dp))
        acciones.forEach { a ->
            Card(
                onClick = { when (a.destino) { "cotizaciones" -> onCotizaciones(); "fotos" -> onFotos(); "bitacora" -> onBitacora(); "cuentas" -> onCuentas(); "gastos" -> onGastos() } },
                enabled = a.destino != null,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContentColor = MaterialTheme.colorScheme.onSurface,
                ),
                elevation = CardDefaults.cardElevation(2.dp),
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(52.dp).clip(CircleShape).background(a.color.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(a.icono, contentDescription = null, tint = a.color) }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(a.detalle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (a.destino != null) Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    else AssistChip(onClick = {}, label = { Text("Pronto") }, enabled = false)
                }
            }
        }
    }
    if (editar) DialogoColegio(colegio, onGuardar = { n, nit -> onEditar(n, nit) { editar = false } }, onCancelar = { editar = false })
}
