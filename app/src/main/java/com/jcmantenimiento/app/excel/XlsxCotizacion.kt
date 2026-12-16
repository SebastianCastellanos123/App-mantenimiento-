package com.jcmantenimiento.app.excel

import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.data.Empresa
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.ceil
import kotlin.math.max

/**
 * Escribe la cotización como .xlsx con el mismo formato que usa J.C. Mantenimiento:
 * fecha, "Señores", colegio, texto de presentación, tabla ITEM / CANTIDAD / DESCRIPCION /
 * VR. UNITARIO / VR. TOTAL con fórmulas, total y firma. Sin librerías: un .xlsx es un zip con XML.
 */
object XlsxCotizacion {

    private const val FMT_PESOS = "_-* #,##0_-;\\-* #,##0_-;_-* \"-\"??_-;_-@_-"

    // Índices de estilo (cellXfs en styles.xml).
    private const val S_TEXTO = 1
    private const val S_NEGRITA = 2
    private const val S_ENCABEZADO = 3
    private const val S_CENTRO = 4
    private const val S_DESCRIPCION = 5
    private const val S_PESOS = 6
    private const val S_TOTAL_LABEL = 7
    private const val S_TOTAL = 8

    fun escribir(destino: File, empresa: Empresa, colegio: String, c: Cotizacion) {
        val filas = StringBuilder()
        fun fila(n: Int, alto: Double? = null, celdas: String) {
            val h = alto?.let { " ht=\"$it\" customHeight=\"1\"" } ?: ""
            filas.append("<row r=\"$n\"$h>$celdas</row>")
        }

        fila(4, celdas = texto("A4", "Bogotá D.C, ${fechaLarga(c.fecha)}", S_TEXTO))
        fila(5, celdas = texto("A5", "Señores", S_TEXTO))
        fila(6, celdas = texto("A6", colegio, S_NEGRITA))
        fila(8, celdas = texto("A8", c.introduccion, S_TEXTO))
        fila(10, celdas = texto("A10", "ITEM", S_ENCABEZADO) + texto("B10", "CANTIDAD", S_ENCABEZADO) +
            texto("C10", "DESCRIPCION", S_ENCABEZADO) + texto("D10", "VR. UNITARIO", S_ENCABEZADO) +
            texto("E10", "VR. TOTAL", S_ENCABEZADO))

        val primera = 11
        c.items.forEachIndexed { i, it ->
            val r = primera + i
            fila(r, altoDescripcion(it.descripcion),
                numero("A$r", (i + 1).toDouble(), S_CENTRO) +
                    numero("B$r", it.cantidad, S_CENTRO) +
                    texto("C$r", it.descripcion, S_DESCRIPCION) +
                    numero("D$r", it.valorUnitario, S_PESOS) +
                    formula("E$r", "B$r*D$r", it.total, S_PESOS))
        }
        val ultima = primera + max(c.items.size, 1) - 1
        val rTotal = ultima + 1
        fila(rTotal, celdas = texto("D$rTotal", "TOTAL", S_TOTAL_LABEL) +
            formula("E$rTotal", "SUM(E$primera:E$ultima)", c.total, S_TOTAL))

        val rFirma = rTotal + 5
        fila(rFirma, celdas = texto("B$rFirma", empresa.representante.orEmpty(), S_NEGRITA))
        fila(rFirma + 1, celdas = texto("B${rFirma + 1}", empresa.cargo, S_TEXTO))
        fila(rFirma + 2, celdas = texto("B${rFirma + 2}", empresa.nombre, S_TEXTO))
        empresa.nit?.let { fila(rFirma + 3, celdas = texto("B${rFirma + 3}", "NIT $it", S_TEXTO)) }

        val hoja = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>
<sheetViews><sheetView workbookViewId="0" showGridLines="0"/></sheetViews>
<sheetFormatPr defaultRowHeight="15.75"/>
<cols><col min="1" max="1" width="6.6" customWidth="1"/><col min="2" max="2" width="10.5" customWidth="1"/><col min="3" max="3" width="40" customWidth="1"/><col min="4" max="4" width="14" customWidth="1"/><col min="5" max="5" width="15.5" customWidth="1"/></cols>
<sheetData>$filas</sheetData>
<pageMargins left="0.7" right="0.5" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>
<pageSetup paperSize="9" orientation="portrait" fitToWidth="1" fitToHeight="0"/>
</worksheet>"""

        ZipOutputStream(destino.outputStream()).use { z ->
            fun put(nombre: String, contenido: String) {
                z.putNextEntry(ZipEntry(nombre)); z.write(contenido.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            put("[Content_Types].xml", CONTENT_TYPES)
            put("_rels/.rels", RELS)
            put("xl/workbook.xml", workbook(nombreHoja(colegio)))
            put("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
            put("xl/styles.xml", STYLES)
            put("xl/worksheets/sheet1.xml", hoja)
        }
    }

    private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
        "agosto", "septiembre", "octubre", "noviembre", "diciembre")

    /** "abril 14 del 2026", como las escribe él. */
    fun fechaLarga(f: LocalDate) = "${MESES[f.monthValue - 1]} ${f.dayOfMonth} del ${f.year}"

    /** Columna C (~40 de ancho) cabe ~45 caracteres por línea en Calibri 11. */
    private fun altoDescripcion(t: String): Double {
        val lineas = t.split('\n').sumOf { max(1, ceil(it.length / 45.0).toInt()) }
        return max(15.75, lineas * 15.0 + 4)
    }

    private fun nombreHoja(colegio: String) =
        colegio.removePrefix("COLEGIO ").removeSuffix(" IED").replace(Regex("[\\[\\]:*?/\\\\]"), "").take(31)

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun texto(ref: String, v: String, s: Int) =
        "<c r=\"$ref\" s=\"$s\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(v)}</t></is></c>"
    private fun num(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    private fun numero(ref: String, v: Double, s: Int) = "<c r=\"$ref\" s=\"$s\"><v>${num(v)}</v></c>"
    private fun formula(ref: String, f: String, v: Double, s: Int) = "<c r=\"$ref\" s=\"$s\"><f>$f</f><v>${num(v)}</v></c>"

    private fun workbook(hoja: String) = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheets><sheet name="${esc(hoja.ifBlank { "Cotizacion" })}" sheetId="1" r:id="rId1"/></sheets>
<calcPr calcId="191029" fullCalcOnLoad="1"/>
</workbook>"""

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""

    private const val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>"""

    private const val WORKBOOK_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
<Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>"""

    private val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="1"><numFmt numFmtId="164" formatCode="${esc(FMT_PESOS)}"/></numFmts>
<fonts count="4">
<font><sz val="11"/><name val="Calibri"/><family val="2"/></font>
<font><sz val="12"/><name val="Arial Narrow"/><family val="2"/></font>
<font><b/><sz val="12"/><name val="Arial Narrow"/><family val="2"/></font>
<font><b/><sz val="11"/><name val="Calibri"/><family val="2"/></font>
</fonts>
<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
<borders count="2">
<border><left/><right/><top/><bottom/><diagonal/></border>
<border><left style="thin"/><right style="thin"/><top style="thin"/><bottom style="thin"/><diagonal/></border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="9">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="3" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment horizontal="center" vertical="center"/></xf>
<xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
<xf numFmtId="164" fontId="0" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
<xf numFmtId="0" fontId="3" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right"/></xf>
<xf numFmtId="164" fontId="3" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1"/>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""
}
