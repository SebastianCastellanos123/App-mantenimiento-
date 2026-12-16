package com.jcmantenimiento.app.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

private val simbolos = DecimalFormatSymbols(Locale.forLanguageTag("es-CO")).apply {
    groupingSeparator = '.'; decimalSeparator = ','
}
private val fmtPesos = DecimalFormat("#,##0", simbolos)
private val fmtCantidad = DecimalFormat("#,##0.##", simbolos)

fun pesos(v: Double) = "$ " + fmtPesos.format(v)
fun cantidad(v: Double): String = fmtCantidad.format(v)

/** Acepta "2", "2,5" o "2.5". */
fun leerCantidad(t: String): Double? = t.trim().replace(',', '.').toDoubleOrNull()

/** Solo dígitos: "2800000". */
fun leerPesos(t: String): Double? = t.filter(Char::isDigit).toDoubleOrNull()

/** Muestra "2800000" como "2.800.000" mientras se escribe. */
object MilesTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digitos = text.text
        if (digitos.isEmpty()) return TransformedText(text, OffsetMapping.Identity)
        val sb = StringBuilder()
        val mapa = IntArray(digitos.length + 1)
        digitos.forEachIndexed { i, ch ->
            val restantes = digitos.length - i
            if (i > 0 && restantes % 3 == 0) sb.append('.')
            mapa[i] = sb.length
            sb.append(ch)
        }
        mapa[digitos.length] = sb.length
        val salida = sb.toString()
        return TransformedText(AnnotatedString(salida), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = mapa[offset.coerceIn(0, digitos.length)]
            override fun transformedToOriginal(offset: Int): Int {
                val o = offset.coerceIn(0, salida.length)
                return (0..digitos.length).lastOrNull { mapa[it] <= o } ?: 0
            }
        })
    }
}
