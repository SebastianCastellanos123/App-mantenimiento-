package com.jcmantenimiento.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.jcmantenimiento.app.data.Colegio

/** Agregar un colegio nuevo o corregir el nombre / NIT de uno existente. */
@Composable
fun DialogoColegio(existente: Colegio?, onGuardar: (nombre: String, nit: String) -> Unit, onCancelar: () -> Unit) {
    var nombre by remember { mutableStateOf(existente?.let { nombreCorto(it.nombre) }.orEmpty()) }
    var nit by remember { mutableStateOf(existente?.nit.orEmpty()) }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(if (existente == null) "Agregar colegio" else "Editar colegio") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre, onValueChange = { nombre = it },
                    label = { Text("Nombre") }, placeholder = { Text("Ej: Villas del Progreso") },
                    supportingText = { Text("Se guarda como COLEGIO ... IED") },
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                )
                OutlinedTextField(
                    value = nit, onValueChange = { t -> nit = t.filter { it.isDigit() || it == '.' || it == '-' } },
                    label = { Text("NIT (opcional)") }, placeholder = { Text("Ej: 900.179.332-4") },
                    supportingText = { Text("Sale en las cuentas de cobro") },
                    singleLine = true, shape = RoundedCornerShape(14.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = { onGuardar(nombre, nit) }) { Text("Guardar", fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Cancelar") } },
    )
}
