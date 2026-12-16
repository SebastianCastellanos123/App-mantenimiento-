package com.jcmantenimiento.app.ui

import android.content.Intent
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.AppViewModel.Periodo
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Resumen
import com.jcmantenimiento.app.data.TipoFoto
import com.jcmantenimiento.app.excel.XlsxCotizacion
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val zonaR = ZoneId.of("America/Bogota")
private val fmtHoraR = DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es-CO"))

/** Resumen sin IA: la app suma y lista lo del periodo con los datos guardados. */
@Composable
fun ResumenScreen(
    periodo: Periodo,
    rango: Pair<LocalDate, LocalDate>,
    colegios: List<Colegio>,
    colegio: Colegio?,
    resumen: Resumen?,
    cargando: Boolean,
    error: String?,
    onPeriodo: (Periodo) -> Unit,
    onColegio: (Colegio?) -> Unit,
    onVolver: () -> Unit,
) {
    val context = LocalContext.current
    val nombre = { id: String? -> colegios.firstOrNull { it.id == id }?.let { nombreCorto(it.nombre) } ?: "" }
    val textoRango = if (rango.first == rango.second) XlsxCotizacion.fechaLarga(rango.first)
        else "${XlsxCotizacion.fechaLarga(rango.first)} a ${XlsxCotizacion.fechaLarga(rango.second)}"

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (resumen != null) Surface(shadowElevation = 12.dp, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
                Button(
                    onClick = {
                        val t = textoResumen(periodo, textoRango, colegio, resumen, nombre)
                        context.startActivity(Intent.createChooser(
                            Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Compartir resumen"))
                    },
                    modifier = Modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 14.dp).fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(18.dp),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null); Spacer(Modifier.width(8.dp))
                    Text("Compartir resumen", fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Encabezado("Resumen", textoRango, onVolver)
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Periodo.entries.forEach { p ->
                        FilterChip(selected = p == periodo, onClick = { onPeriodo(p) }, label = { Text(p.titulo) },
                            shape = RoundedCornerShape(14.dp))
                    }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = colegio == null, onClick = { onColegio(null) }, label = { Text("Todos los colegios") },
                        shape = RoundedCornerShape(14.dp))
                    colegios.forEach { c ->
                        FilterChip(selected = colegio?.id == c.id, onClick = { onColegio(c) }, label = { Text(nombreCorto(c.nombre)) },
                            shape = RoundedCornerShape(14.dp))
                    }
                }
            }
            if (cargando) item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            }
            error?.let { item { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp)) } }
            if (resumen != null && !cargando) {
                item {
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Cifra("Cotizado", pesos(resumen.cotizaciones.sumOf { it.total }), "${resumen.cotizaciones.size} cotizaciones", Naranja, Modifier.weight(1f))
                        Cifra("Cobrado", pesos(resumen.cuentas.sumOf { it.valor }), "${resumen.cuentas.size} cuentas", Azul, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Cifra("Bitácora", "${resumen.notas.size}", "notas", Color(0xFF3D5A98), Modifier.weight(1f))
                        Cifra("Fotos", "${resumen.fotos.size}", "${resumen.fotos.map { it.trabajo }.distinct().size} trabajos", Color(0xFF2F7D6D), Modifier.weight(1f))
                    }
                }
                seccion("Lo que se hizo (bitácora)", resumen.notas.isEmpty()) {
                    resumen.notas.groupBy { it.momento.atZoneSameInstant(zonaR).toLocalDate() }.forEach { (dia, lista) ->
                        if (rango.first != rango.second) Text(XlsxCotizacion.fechaLarga(dia).replaceFirstChar(Char::uppercase),
                            fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                        lista.forEach { n ->
                            Text("• ${n.momento.atZoneSameInstant(zonaR).format(fmtHoraR)} · ${nombre(n.colegioId)}: ${n.texto}")
                        }
                    }
                }
                seccion("Cotizaciones", resumen.cotizaciones.isEmpty()) {
                    resumen.cotizaciones.forEach { c -> Text("• ${c.titulo} (${nombre(c.colegioId)}) · ${pesos(c.total)}") }
                }
                seccion("Cuentas de cobro", resumen.cuentas.isEmpty()) {
                    resumen.cuentas.forEach { c -> Text("• No. ${c.numeroTexto} (${nombre(c.colegioId)}) · ${pesos(c.valor)}") }
                }
                seccion("Fotos", resumen.fotos.isEmpty()) {
                    resumen.fotos.groupBy { it.colegioId to it.trabajo }.forEach { (k, l) ->
                        Text("• ${k.second} (${nombre(k.first)}): ${l.count { it.tipo == TipoFoto.ANTES }} antes, ${l.count { it.tipo == TipoFoto.DESPUES }} después")
                    }
                }
            }
        }
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.seccion(titulo: String, vacio: Boolean, contenido: @Composable ColumnScope.() -> Unit) {
    item {
        Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(titulo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (vacio) Text("Nada en este periodo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                else contenido()
            }
        }
    }
}

@Composable
private fun Cifra(titulo: String, valor: String, detalle: String, color: Color, modifier: Modifier) {
    Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = color)) {
        Column(Modifier.padding(14.dp)) {
            Text(titulo, color = Color.White.copy(alpha = 0.8f))
            Text(valor, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, maxLines = 1)
            Text(detalle, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** Texto plano para mandar por WhatsApp. */
private fun textoResumen(p: Periodo, rango: String, colegio: Colegio?, r: Resumen, nombre: (String?) -> String): String = buildString {
    appendLine("*Resumen J.C. Mantenimiento*")
    appendLine("${p.titulo}: $rango" + (colegio?.let { " · ${nombreCorto(it.nombre)}" } ?: ""))
    appendLine()
    appendLine("Cotizado: ${pesos(r.cotizaciones.sumOf { it.total })} (${r.cotizaciones.size})")
    appendLine("Cobrado: ${pesos(r.cuentas.sumOf { it.valor })} (${r.cuentas.size})")
    if (r.notas.isNotEmpty()) {
        appendLine(); appendLine("*Bitácora*")
        r.notas.forEach { appendLine("- ${it.momento.atZoneSameInstant(zonaR).format(fmtHoraR)} ${nombre(it.colegioId)}: ${it.texto}") }
    }
    if (r.cotizaciones.isNotEmpty()) {
        appendLine(); appendLine("*Cotizaciones*")
        r.cotizaciones.forEach { appendLine("- ${it.titulo} (${nombre(it.colegioId)}): ${pesos(it.total)}") }
    }
    if (r.cuentas.isNotEmpty()) {
        appendLine(); appendLine("*Cuentas de cobro*")
        r.cuentas.forEach { appendLine("- No. ${it.numeroTexto} (${nombre(it.colegioId)}): ${pesos(it.valor)}") }
    }
}.trim()
