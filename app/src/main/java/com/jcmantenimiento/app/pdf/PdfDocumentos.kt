package com.jcmantenimiento.app.pdf

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.data.CuentaCobro
import com.jcmantenimiento.app.data.Empresa
import com.jcmantenimiento.app.excel.XlsxCotizacion
import com.jcmantenimiento.app.excel.XlsxCuentaCobro
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols

/**
 * Cotización y cuenta de cobro en PDF, con el mismo acomodo que los Excel de J.C. Mantenimiento
 * (mismas filas, columnas y textos). Se dibujan con el PdfDocument de Android, sin librerías.
 * Medidas en puntos: hoja A4 = 595 × 842.
 */
object PdfDocumentos {
    private const val ANCHO = 595
    private const val ALTO = 842
    private const val IZQ = 50f          // 0.7 pulgadas, como el Excel
    private const val DER = 36f          // 0.5 pulgadas
    private const val ABAJO = 54f
    private const val UTIL = ANCHO - IZQ - DER

    private val SANS = Typeface.SANS_SERIF
    private val SANS_B = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    private val ANGOSTA = Typeface.create("sans-serif-condensed", Typeface.NORMAL)
    private val ANGOSTA_B = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val SERIF_B = Typeface.create(Typeface.SERIF, Typeface.BOLD)

    private val MILES = DecimalFormat("#,##0", DecimalFormatSymbols().apply { groupingSeparator = '.'; decimalSeparator = ',' })
    private fun pesos(v: Double) = MILES.format(Math.round(v))
    private fun cantidad(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString().replace('.', ',')

    private fun letra(tf: Typeface, tam: Float) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = tf; textSize = tam; color = Color.BLACK }
    private val linea = Paint().apply { color = Color.BLACK; strokeWidth = 0.6f; style = Paint.Style.STROKE }

    /** Texto con ajuste de línea dentro de [ancho]; devuelve el alto que ocupó. */
    private fun bloque(c: Canvas?, t: String, x: Float, y: Float, ancho: Float, p: TextPaint,
                       al: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): Float {
        val l = StaticLayout.Builder.obtain(t, 0, t.length, p, ancho.toInt().coerceAtLeast(10)).setAlignment(al).build()
        if (c != null) { c.save(); c.translate(x, y); l.draw(c); c.restore() }
        return l.height.toFloat()
    }

    /** Una línea de texto con la base en [y]. */
    private fun texto(c: Canvas, t: String, x: Float, y: Float, p: Paint) = c.drawText(t, x, y, p)

    // ---------------- Cotización ----------------

    // Columnas A..E con las mismas proporciones que el Excel (6.6 / 10.5 / 40 / 14 / 15.5).
    private val COLS = listOf(6.6f, 10.5f, 40f, 14f, 15.5f).let { w -> val t = w.sum(); w.map { it / t * UTIL } }
    private val X = COLS.runningFold(IZQ) { a, w -> a + w }

    fun cotizacion(destino: File, empresa: Empresa, colegio: String, c: Cotizacion) {
        val doc = PdfDocument()
        var n = 1
        var pag = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, n).create())
        var cv = pag.canvas
        val normal = letra(ANGOSTA, 12f)
        val negrita = letra(ANGOSTA_B, 12f)
        val tabla = letra(SANS, 10f)
        val tablaB = letra(SANS_B, 10f)
        val pad = 4f

        // y = borde de arriba de lo que se va a escribir (filas 4, 5, 6, 8 y la tabla en la 10, como el Excel).
        var y = 58f + 3 * 16f
        y += bloque(cv, "Bogotá D.C, ${XlsxCotizacion.fechaLarga(c.fecha)}", IZQ, y, UTIL, normal)
        y += bloque(cv, "Señores", IZQ, y, UTIL, normal)
        y += bloque(cv, colegio, IZQ, y, UTIL, negrita) + 16f
        y += bloque(cv, c.introduccion, IZQ, y, UTIL, normal) + 16f

        fun encabezadoTabla() {
            val alto = 20f
            listOf("ITEM", "CANTIDAD", "DESCRIPCION", "VR. UNITARIO", "VR. TOTAL").forEachIndexed { i, t ->
                cv.drawRect(X[i], y, X[i + 1], y + alto, linea)
                bloque(cv, t, X[i], y + 4f, COLS[i], tablaB, Layout.Alignment.ALIGN_CENTER)
            }
            y += alto
        }
        encabezadoTabla()

        c.items.forEachIndexed { i, it ->
            val alto = maxOf(18f, bloque(null, it.descripcion, 0f, 0f, COLS[2] - pad * 2, tabla) + pad * 2)
            if (y + alto > ALTO - ABAJO) {
                doc.finishPage(pag); n++
                pag = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, n).create()); cv = pag.canvas
                y = 54f; encabezadoTabla()
            }
            for (k in 0..4) cv.drawRect(X[k], y, X[k + 1], y + alto, linea)
            val medio = y + alto / 2 - 6f
            bloque(cv, "${i + 1}", X[0], medio, COLS[0], tabla, Layout.Alignment.ALIGN_CENTER)
            bloque(cv, cantidad(it.cantidad), X[1], medio, COLS[1], tabla, Layout.Alignment.ALIGN_CENTER)
            bloque(cv, it.descripcion, X[2] + pad, y + pad, COLS[2] - pad * 2, tabla)
            bloque(cv, pesos(it.valorUnitario), X[3], medio, COLS[3] - pad, tabla, Layout.Alignment.ALIGN_OPPOSITE)
            bloque(cv, pesos(it.total), X[4], medio, COLS[4] - pad, tabla, Layout.Alignment.ALIGN_OPPOSITE)
            y += alto
        }
        // Total
        val altoTotal = 20f
        if (y + altoTotal + 110f > ALTO - ABAJO) {
            doc.finishPage(pag); n++
            pag = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, n).create()); cv = pag.canvas; y = 54f
        }
        cv.drawRect(X[3], y, X[4], y + altoTotal, linea); cv.drawRect(X[4], y, X[5], y + altoTotal, linea)
        bloque(cv, "TOTAL", X[3], y + 4f, COLS[3] - pad, tablaB, Layout.Alignment.ALIGN_OPPOSITE)
        bloque(cv, pesos(c.total), X[4], y + 4f, COLS[4] - pad, tablaB, Layout.Alignment.ALIGN_OPPOSITE)
        y += altoTotal

        // Firma, cinco filas más abajo, en la columna B como el Excel.
        y += 5 * 16f
        texto(cv, empresa.representante.orEmpty(), X[1], y, negrita); y += 16f
        texto(cv, empresa.cargo, X[1], y, normal); y += 16f
        texto(cv, empresa.nombre, X[1], y, normal); y += 16f
        empresa.nit?.let { texto(cv, "NIT $it", X[1], y, normal) }

        doc.finishPage(pag)
        destino.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    // ---------------- Cuenta de cobro ----------------

    // Columnas A..E del Excel de la cuenta (6.6 / 13 / 34.3 / 13.1 / 14.7).
    private val CC = listOf(6.6f, 13f, 34.3f, 13.1f, 14.7f).let { w -> val t = w.sum(); w.map { it / t * UTIL } }
    private val XC = CC.runningFold(IZQ) { a, w -> a + w }

    fun cuentaCobro(destino: File, empresa: Empresa, colegio: String, nitColegio: String?, c: CuentaCobro) {
        val doc = PdfDocument()
        val pag = doc.startPage(PdfDocument.PageInfo.Builder(ANCHO, ALTO, 1).create())
        val cv = pag.canvas
        // Como en el Excel: margen de arriba de 1.34 pulgadas y filas de 15.75 puntos.
        val fila = 15.75f
        fun base(n: Int) = 96f + n * fila - 4f            // base del texto de la fila n
        fun arriba(n: Int) = 96f + (n - 1) * fila         // borde de arriba de la fila n

        val bodoni = letra(SERIF_B, 13f)
        val bodoniB = letra(SERIF_B, 14f)
        val fecha = letra(ANGOSTA, 12f)
        val negrita = letra(SANS_B, 12f)
        val normal = letra(SANS, 11f)
        val firma = letra(SANS_B, 14f)
        val regimen = letra(SANS_B, 10f)
        val anchoC = CC[2]

        // DOCUMENTO EQUIVALENTE con raya arriba y No. con raya abajo, centrados en la columna C.
        cv.drawLine(XC[2], arriba(4), XC[3], arriba(4), linea)
        bloque(cv, "DOCUMENTO EQUIVALENTE", XC[2], arriba(4) + 1f, anchoC, bodoni, Layout.Alignment.ALIGN_CENTER)
        bloque(cv, "No. ${c.numeroTexto}", XC[2], arriba(5) + 3f, anchoC, bodoniB, Layout.Alignment.ALIGN_CENTER)
        cv.drawLine(XC[2], arriba(6) + 4f, XC[3], arriba(6) + 4f, linea)

        texto(cv, "Bogotá D.C,  ${XlsxCuentaCobro.fecha(c.fecha)}", XC[0], base(8), fecha)
        bloque(cv, "EL $colegio", XC[2], arriba(12), XC[5] - XC[2], negrita)
        nitColegio?.let { bloque(cv, "NIT. No. $it", XC[2], arriba(13) + 4f, anchoC, negrita, Layout.Alignment.ALIGN_CENTER) }
        bloque(cv, "DEBE A:", XC[2], arriba(15), anchoC, negrita, Layout.Alignment.ALIGN_CENTER)
        bloque(cv, (empresa.representante ?: empresa.nombre).uppercase(), XC[2], arriba(17), XC[5] - XC[2], negrita)
        empresa.nit?.let { bloque(cv, "NIT. No. $it", XC[2], arriba(18), anchoC, negrita, Layout.Alignment.ALIGN_CENTER) }

        texto(cv, "LA SUMA DE: ", XC[0], base(21), negrita)
        val altoSuma = bloque(cv, XlsxCuentaCobro.sumaEnLetras(c.valor), XC[2], arriba(21), XC[5] - XC[2], normal)

        val yConcepto = maxOf(arriba(23), arriba(21) + altoSuma + 10f)
        texto(cv, "POR CONCEPTO DE:", XC[0], yConcepto + fila - 4f, negrita)
        val altoConcepto = maxOf(5 * fila, bloque(cv, c.concepto, XC[2], yConcepto, XC[5] - XC[2], normal))

        // El resto baja si el concepto es largo.
        val corrimiento = maxOf(0f, yConcepto + altoConcepto - arriba(28))
        texto(cv, "Atentamente,", XC[0], base(30) + corrimiento, normal)
        texto(cv, empresa.representante.orEmpty(), XC[1], base(34) + corrimiento, firma)
        texto(cv, empresa.cargo, XC[1], base(35) + corrimiento + 2f, firma)
        texto(cv, empresa.nombre, XC[1], base(36) + corrimiento + 4f, firma)
        empresa.regimen?.let { texto(cv, it, XC[1], base(38) + corrimiento, regimen) }

        doc.finishPage(pag)
        destino.outputStream().use { doc.writeTo(it) }
        doc.close()
    }
}
