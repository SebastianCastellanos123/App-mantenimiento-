package com.jcmantenimiento.app.excel

import com.jcmantenimiento.app.data.CuentaCobro
import com.jcmantenimiento.app.data.Empresa
import java.io.File
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Cuenta de cobro (documento equivalente) con el formato de J.C. Mantenimiento:
 * DOCUMENTO EQUIVALENTE / No. 19-2026, fecha, colegio y NIT, DEBE A:, quien cobra y NIT,
 * LA SUMA DE (en letras y números), POR CONCEPTO DE, firma y régimen.
 */
object XlsxCuentaCobro {
    private const val S_TITULO = 1      // Bodoni MT Black, borde arriba
    private const val S_NUMERO = 2      // Bodoni MT Black negrilla, centrado, borde abajo
    private const val S_FECHA = 3       // Arial Narrow 12
    private const val S_NEGRITA = 4     // Calibri 12 negrilla
    private const val S_NEG_CENTRO = 5  // Calibri 12 negrilla centrado
    private const val S_TEXTO = 6       // Calibri 11
    private const val S_CONCEPTO = 7    // Calibri 11, ajustar texto, arriba
    private const val S_FIRMA = 8       // Calibri 14 negrilla
    private const val S_REGIMEN = 9     // Calibri 10 negrilla

    private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio",
        "agosto", "septiembre", "octubre", "noviembre", "diciembre")
    fun fecha(f: LocalDate) = "${MESES[f.monthValue - 1]} ${f.dayOfMonth} de ${f.year}"

    fun sumaEnLetras(valor: Double): String {
        val v = Math.round(valor)
        val miles = DecimalFormat("#,##0", DecimalFormatSymbols().apply { groupingSeparator = '.' }).format(v)
        return "${NumeroEnLetras.pesos(v)} pesos ($miles) Mcte"
    }

    fun escribir(destino: File, empresa: Empresa, colegio: String, nitColegio: String?, c: CuentaCobro) {
        val f = StringBuilder()
        fun fila(n: Int, celdas: String, alto: Double? = null) {
            val h = alto?.let { " ht=\"$it\" customHeight=\"1\"" } ?: ""
            f.append("<row r=\"$n\"$h>$celdas</row>")
        }
        fila(4, t("C4", "DOCUMENTO EQUIVALENTE", S_TITULO))
        fila(5, t("C5", "No. ${c.numeroTexto}", S_NUMERO))
        fila(8, t("A8", "Bogotá D.C,  ${fecha(c.fecha)}", S_FECHA))
        fila(12, t("C12", "EL $colegio", S_NEGRITA))
        nitColegio?.let { fila(13, t("C13", "NIT. No. $it", S_NEG_CENTRO)) }
        fila(15, t("C15", "DEBE A:", S_NEG_CENTRO))
        fila(17, t("C17", (empresa.representante ?: empresa.nombre).uppercase(), S_NEGRITA))
        empresa.nit?.let { fila(18, t("C18", "NIT. No. $it", S_NEG_CENTRO)) }
        fila(21, t("A21", "LA SUMA DE: ", S_NEGRITA) + t("C21", sumaEnLetras(c.valor), S_TEXTO))
        // El concepto ocupa C23:E27 combinadas, con ajuste de texto.
        val lineas = maxOf(5, c.concepto.length / 60 + 1)
        fila(23, t("A23", "POR CONCEPTO DE:", S_NEGRITA) + t("C23", c.concepto, S_CONCEPTO), alto = if (lineas > 5) 15.0 * (lineas - 4) else null)
        fila(30, t("A30", "Atentamente,", S_TEXTO))
        fila(34, t("B34", empresa.representante.orEmpty(), S_FIRMA))
        fila(35, t("B35", empresa.cargo, S_FIRMA))
        fila(36, t("B36", empresa.nombre, S_FIRMA))
        empresa.regimen?.let { fila(38, t("B38", it, S_REGIMEN)) }

        val hoja = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>
<sheetViews><sheetView workbookViewId="0" showGridLines="0"/></sheetViews>
<sheetFormatPr defaultRowHeight="15.75"/>
<cols><col min="1" max="1" width="6.6" customWidth="1"/><col min="2" max="2" width="13" customWidth="1"/><col min="3" max="3" width="34.3" customWidth="1"/><col min="4" max="4" width="13.1" customWidth="1"/><col min="5" max="5" width="14.7" customWidth="1"/></cols>
<sheetData>$f</sheetData>
<mergeCells count="1"><mergeCell ref="C23:E27"/></mergeCells>
<pageMargins left="0.7" right="0.5" top="1.34" bottom="0.75" header="0.3" footer="0.3"/>
<pageSetup paperSize="9" orientation="portrait" fitToWidth="1" fitToHeight="0"/>
</worksheet>"""

        ZipOutputStream(destino.outputStream()).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", CONTENT_TYPES)
            put("_rels/.rels", RELS)
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="CUENTA" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", WORKBOOK_RELS)
            put("xl/styles.xml", STYLES)
            put("xl/worksheets/sheet1.xml", hoja)
        }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun t(ref: String, v: String, s: Int) =
        "<c r=\"$ref\" s=\"$s\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(v)}</t></is></c>"

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
<Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>"""
    private const val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>"""
    private const val WORKBOOK_RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>"""
    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="8">
<font><sz val="11"/><name val="Calibri"/><family val="2"/></font>
<font><sz val="12"/><name val="Bodoni MT Black"/><family val="1"/></font>
<font><b/><sz val="12"/><name val="Bodoni MT Black"/><family val="1"/></font>
<font><sz val="12"/><name val="Arial Narrow"/><family val="2"/></font>
<font><b/><sz val="12"/><name val="Calibri"/><family val="2"/></font>
<font><sz val="11"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="14"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="10"/><name val="Calibri"/><family val="2"/></font>
</fonts>
<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
<borders count="3">
<border><left/><right/><top/><bottom/><diagonal/></border>
<border><left/><right/><top style="thin"/><bottom/><diagonal/></border>
<border><left/><right/><top/><bottom style="thin"/><diagonal/></border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="10">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
<xf numFmtId="0" fontId="2" fillId="0" borderId="2" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="center"/></xf>
<xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="left"/></xf>
<xf numFmtId="0" fontId="4" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment horizontal="center"/></xf>
<xf numFmtId="0" fontId="5" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="5" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
<xf numFmtId="0" fontId="6" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="7" fillId="0" borderId="0" xfId="0" applyFont="1"/>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""
}
