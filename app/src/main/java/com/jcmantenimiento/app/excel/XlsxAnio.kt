package com.jcmantenimiento.app.excel

import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Empresa
import com.jcmantenimiento.app.data.Resumen
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * El año completo en un Excel para el contador y la declaración de renta:
 * hojas Resumen (por colegio), Por mes, Cuentas de cobro, Cotizaciones y, si se usan, Gastos.
 * Las sumas van con fórmulas para que el contador pueda revisarlas.
 */
object XlsxAnio {
    // Estilos (cellXfs)
    private const val S_TITULO = 1
    private const val S_ENC = 2
    private const val S_TEXTO = 3
    private const val S_PESOS = 4
    private const val S_FECHA = 5
    private const val S_TOTAL_L = 6
    private const val S_TOTAL = 7
    private const val S_NOTA = 8

    private sealed interface Celda
    private data class T(val v: String, val s: Int = S_TEXTO) : Celda
    private data class N(val v: Double, val s: Int = S_PESOS) : Celda
    private data class F(val f: String, val v: Double, val s: Int = S_TOTAL) : Celda
    private data class D(val v: LocalDate) : Celda
    private data object Vacia : Celda

    private class Hoja(val nombre: String, val anchos: List<Double>, val filas: List<List<Celda>>)

    private val MESES = listOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio", "Julio",
        "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre")

    fun escribir(destino: File, empresa: Empresa, anio: Int, colegios: List<Colegio>, r: Resumen) {
        val nombre = { id: String? -> colegios.firstOrNull { it.id == id }?.nombre?.removePrefix("COLEGIO ")?.removeSuffix(" IED") ?: "" }
        val titulo = { t: String -> listOf<Celda>(T("${empresa.nombre} · NIT ${empresa.nit.orEmpty()} · $t $anio", S_TITULO)) }
        val conGastos = r.gastos.isNotEmpty()

        // Cuentas de cobro: lo que se cobró (ingresos).
        val cuentas = r.cuentas.sortedWith(compareBy({ it.numero }))
        val hCuentas = buildList {
            add(titulo("Cuentas de cobro")); add(emptyList())
            add(listOf(T("No.", S_ENC), T("Fecha", S_ENC), T("Colegio", S_ENC), T("Concepto", S_ENC), T("Valor", S_ENC)))
            cuentas.forEach { add(listOf(T(it.numeroTexto), D(it.fecha), T(nombre(it.colegioId)), T(it.concepto), N(it.valor))) }
            val fin = 3 + cuentas.size
            add(listOf(Vacia, Vacia, Vacia, T("TOTAL COBRADO", S_TOTAL_L), F(if (cuentas.isEmpty()) "0" else "SUM(E4:E$fin)", cuentas.sumOf { it.valor })))
        }

        val cots = r.cotizaciones.sortedBy { it.fecha }
        val hCots = buildList {
            add(titulo("Cotizaciones")); add(emptyList())
            add(listOf(T("Fecha", S_ENC), T("Colegio", S_ENC), T("Trabajo", S_ENC), T("Valor", S_ENC)))
            cots.forEach { add(listOf(D(it.fecha), T(nombre(it.colegioId)), T(it.titulo), N(it.total))) }
            val fin = 3 + cots.size
            add(listOf(Vacia, Vacia, T("TOTAL COTIZADO", S_TOTAL_L), F(if (cots.isEmpty()) "0" else "SUM(D4:D$fin)", cots.sumOf { it.total })))
            add(emptyList())
            add(listOf(T("Las cotizaciones no son ingresos: lo cobrado está en la hoja Cuentas de cobro.", S_NOTA)))
        }

        val gastos = r.gastos.sortedBy { it.fecha }
        val tituloCot = { id: String? -> r.cotizaciones.firstOrNull { it.id == id }?.titulo.orEmpty() }
        val hGastos = buildList {
            add(titulo("Gastos")); add(emptyList())
            add(listOf(T("Fecha", S_ENC), T("Colegio", S_ENC), T("Tipo", S_ENC), T("Descripción", S_ENC), T("Trabajo", S_ENC), T("Valor", S_ENC)))
            gastos.forEach { add(listOf(D(it.fecha), T(nombre(it.colegioId)), T(it.tipo), T(it.descripcion), T(tituloCot(it.cotizacionId)), N(it.valor))) }
            val fin = 3 + gastos.size
            add(listOf(Vacia, Vacia, Vacia, Vacia, T("TOTAL GASTOS", S_TOTAL_L), F(if (gastos.isEmpty()) "0" else "SUM(F4:F$fin)", gastos.sumOf { it.valor })))
        }

        // Por mes: cobrado (y gastos y ganancia si se usan), con SUMIFS sobre las otras hojas.
        val finC = 3 + cuentas.size; val finG = 3 + gastos.size
        val hMes = buildList {
            add(titulo("Por mes")); add(emptyList())
            add(if (conGastos) listOf(T("Mes", S_ENC), T("Cobrado", S_ENC), T("Gastos", S_ENC), T("Ganancia", S_ENC))
                else listOf(T("Mes", S_ENC), T("Cobrado", S_ENC)))
            MESES.forEachIndexed { i, m ->
                val f = 4 + i
                val ini = "DATE($anio,${i + 1},1)"; val sig = if (i == 11) "DATE(${anio + 1},1,1)" else "DATE($anio,${i + 2},1)"
                val cob = cuentas.filter { it.fecha.monthValue == i + 1 }.sumOf { it.valor }
                val gas = gastos.filter { it.fecha.monthValue == i + 1 }.sumOf { it.valor }
                val fCob = "SUMIFS('Cuentas de cobro'!E4:E${maxOf(finC, 4)},'Cuentas de cobro'!B4:B${maxOf(finC, 4)},\">=\"&$ini,'Cuentas de cobro'!B4:B${maxOf(finC, 4)},\"<\"&$sig)"
                val fGas = "SUMIFS(Gastos!F4:F${maxOf(finG, 4)},Gastos!A4:A${maxOf(finG, 4)},\">=\"&$ini,Gastos!A4:A${maxOf(finG, 4)},\"<\"&$sig)"
                add(if (conGastos) listOf(T(m), F(fCob, cob, S_PESOS), F(fGas, gas, S_PESOS), F("B$f-C$f", cob - gas, S_PESOS))
                    else listOf(T(m), F(fCob, cob, S_PESOS)))
            }
            val cob = cuentas.sumOf { it.valor }; val gas = gastos.sumOf { it.valor }
            add(if (conGastos) listOf(T("TOTAL", S_TOTAL_L), F("SUM(B4:B15)", cob), F("SUM(C4:C15)", gas), F("SUM(D4:D15)", cob - gas))
                else listOf(T("TOTAL", S_TOTAL_L), F("SUM(B4:B15)", cob)))
        }

        // Resumen por colegio.
        val ids = (cuentas.map { it.colegioId } + cots.map { it.colegioId } + gastos.map { it.colegioId }).distinct()
            .sortedBy { nombre(it) }
        val hResumen = buildList {
            add(titulo("Resumen del año")); add(emptyList())
            add(buildList {
                add(T("Colegio", S_ENC)); add(T("Cotizado", S_ENC)); add(T("Cobrado", S_ENC))
                if (conGastos) { add(T("Gastos", S_ENC)); add(T("Ganancia", S_ENC)) }
            })
            ids.forEachIndexed { i, id ->
                val f = 4 + i
                val cob = cuentas.filter { it.colegioId == id }.sumOf { it.valor }
                val gas = gastos.filter { it.colegioId == id }.sumOf { it.valor }
                add(buildList {
                    add(T(nombre(id)))
                    add(N(cots.filter { it.colegioId == id }.sumOf { it.total }))
                    add(N(cob))
                    if (conGastos) { add(N(gas)); add(F("C$f-D$f", cob - gas, S_PESOS)) }
                })
            }
            val fin = 3 + ids.size
            fun suma(col: String, v: Double) = F(if (ids.isEmpty()) "0" else "SUM(${col}4:$col$fin)", v)
            add(buildList {
                add(T("TOTAL", S_TOTAL_L)); add(suma("B", cots.sumOf { it.total })); add(suma("C", cuentas.sumOf { it.valor }))
                if (conGastos) { add(suma("D", gastos.sumOf { it.valor })); add(suma("E", cuentas.sumOf { it.valor } - gastos.sumOf { it.valor })) }
            })
            add(emptyList())
            add(listOf(T("Sacado de la app J.C. Mantenimiento: ${XlsxCuentaCobro.fecha(LocalDate.now())}.", S_NOTA)))
        }

        val hojas = buildList {
            add(Hoja("Resumen", if (conGastos) listOf(34.0, 16.0, 16.0, 16.0, 16.0) else listOf(34.0, 16.0, 16.0), hResumen))
            add(Hoja("Por mes", listOf(16.0, 16.0, 16.0, 16.0), hMes))
            add(Hoja("Cuentas de cobro", listOf(11.0, 12.0, 28.0, 50.0, 16.0), hCuentas))
            add(Hoja("Cotizaciones", listOf(12.0, 28.0, 50.0, 16.0), hCots))
            // La hoja Gastos siempre va si hay fórmulas que la usan (Por mes con gastos).
            if (conGastos) add(Hoja("Gastos", listOf(12.0, 28.0, 14.0, 40.0, 30.0, 16.0), hGastos))
        }
        guardar(destino, hojas)
    }

    // ---------------- Escritura del .xlsx ----------------

    private fun col(i: Int): String {
        var n = i + 1; var s = ""
        while (n > 0) { val r = (n - 1) % 26; s = ('A' + r) + s; n = (n - 1) / 26 }
        return s
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
    private fun num(v: Double) = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
    private fun serial(d: LocalDate) = ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), d)

    private fun hojaXml(h: Hoja): String {
        val sb = StringBuilder()
        h.filas.forEachIndexed { r, fila ->
            val n = r + 1
            sb.append("<row r=\"$n\">")
            fila.forEachIndexed { c, celda ->
                val ref = "${col(c)}$n"
                sb.append(when (celda) {
                    is T -> "<c r=\"$ref\" s=\"${celda.s}\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(celda.v)}</t></is></c>"
                    is N -> "<c r=\"$ref\" s=\"${celda.s}\"><v>${num(celda.v)}</v></c>"
                    is F -> "<c r=\"$ref\" s=\"${celda.s}\"><f>${esc(celda.f)}</f><v>${num(celda.v)}</v></c>"
                    is D -> "<c r=\"$ref\" s=\"$S_FECHA\"><v>${serial(celda.v)}</v></c>"
                    Vacia -> ""
                })
            }
            sb.append("</row>")
        }
        val cols = h.anchos.mapIndexed { i, w -> "<col min=\"${i + 1}\" max=\"${i + 1}\" width=\"$w\" customWidth=\"1\"/>" }.joinToString("")
        return """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
<sheetViews><sheetView workbookViewId="0"><pane ySplit="3" topLeftCell="A4" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
<sheetFormatPr defaultRowHeight="15"/>
<cols>$cols</cols>
<sheetData>$sb</sheetData>
<pageMargins left="0.5" right="0.5" top="0.75" bottom="0.75" header="0.3" footer="0.3"/>
</worksheet>"""
    }

    private fun guardar(destino: File, hojas: List<Hoja>) {
        val tipos = hojas.indices.joinToString("") {
            "<Override PartName=\"/xl/worksheets/sheet${it + 1}.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
        }
        val sheets = hojas.mapIndexed { i, h -> "<sheet name=\"${esc(h.nombre)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>" }.joinToString("")
        val rels = hojas.indices.joinToString("") {
            "<Relationship Id=\"rId${it + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet${it + 1}.xml\"/>"
        } + "<Relationship Id=\"rId${hojas.size + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"

        ZipOutputStream(destino.outputStream()).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            put("[Content_Types].xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
$tipos
<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>""")
            put("_rels/.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets>$sheets</sheets><calcPr calcId="191029" fullCalcOnLoad="1"/></workbook>""")
            put("xl/_rels/workbook.xml.rels", """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>""")
            put("xl/styles.xml", STYLES)
            hojas.forEachIndexed { i, h -> put("xl/worksheets/sheet${i + 1}.xml", hojaXml(h)) }
        }
    }

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<numFmts count="2"><numFmt numFmtId="164" formatCode="&quot;$&quot; #,##0"/><numFmt numFmtId="165" formatCode="dd/mm/yyyy"/></numFmts>
<fonts count="4">
<font><sz val="11"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="13"/><name val="Calibri"/><family val="2"/></font>
<font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/><family val="2"/></font>
<font><i/><sz val="10"/><color rgb="FF666666"/><name val="Calibri"/><family val="2"/></font>
</fonts>
<fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill>
<fill><patternFill patternType="solid"><fgColor rgb="FF1F2A44"/><bgColor indexed="64"/></patternFill></fill></fills>
<borders count="2">
<border><left/><right/><top/><bottom/><diagonal/></border>
<border><left/><right/><top style="thin"/><bottom style="double"/><diagonal/></border>
</borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="9">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
<xf numFmtId="0" fontId="2" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/>
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
<xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment vertical="top"/></xf>
<xf numFmtId="165" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyAlignment="1"><alignment horizontal="left" vertical="top"/></xf>
<xf numFmtId="0" fontId="1" fillId="0" borderId="1" xfId="0" applyFont="1" applyBorder="1" applyAlignment="1"><alignment horizontal="right"/></xf>
<xf numFmtId="164" fontId="1" fillId="0" borderId="1" xfId="0" applyNumberFormat="1" applyFont="1" applyBorder="1"/>
<xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/>
</cellXfs>
<cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
</styleSheet>"""
}
