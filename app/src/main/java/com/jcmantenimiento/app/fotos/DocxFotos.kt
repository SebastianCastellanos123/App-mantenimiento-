package com.jcmantenimiento.app.fotos

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Informe de fotos en Word con el formato de J.C. Mantenimiento: hoja carta, encabezado
 * centrado en negrilla (colegio / FOTOS <trabajo> <año> / ANTES o DESPUES) y una tabla
 * de dos columnas con las fotos. Sin librerías: un .docx es un zip con XML.
 */
object DocxFotos {
    data class FotoDoc(val archivo: File, val ancho: Int, val alto: Int)

    private const val EMU_CM = 360_000L
    private const val ANCHO_MAX = 7.4 * EMU_CM     // cabe en cada columna (~7.8 cm)
    private const val ALTO_MAX = 9.2 * EMU_CM      // dos filas de fotos por hoja, como él

    fun escribir(destino: File, colegio: String, trabajo: String, anio: Int, tipo: String, fotos: List<FotoDoc>) {
        val filas = StringBuilder()
        fotos.chunked(2).forEachIndexed { i, par ->
            filas.append("<w:tr>")
            par.forEachIndexed { j, f -> filas.append(celda(imagen(f, i * 2 + j + 1))) }
            if (par.size == 1) filas.append(celda("<w:p/>"))
            filas.append("</w:tr>")
        }
        val documento = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document $NS><w:body>
<w:tbl><w:tblPr><w:tblW w:w="8838" w:type="dxa"/><w:jc w:val="center"/>
<w:tblBorders><w:top w:val="single" w:sz="4" w:space="0" w:color="auto"/><w:left w:val="single" w:sz="4" w:space="0" w:color="auto"/><w:bottom w:val="single" w:sz="4" w:space="0" w:color="auto"/><w:right w:val="single" w:sz="4" w:space="0" w:color="auto"/><w:insideH w:val="single" w:sz="4" w:space="0" w:color="auto"/><w:insideV w:val="single" w:sz="4" w:space="0" w:color="auto"/></w:tblBorders>
<w:tblLayout w:type="fixed"/><w:tblCellMar><w:top w:w="85" w:type="dxa"/><w:bottom w:w="85" w:type="dxa"/></w:tblCellMar></w:tblPr>
<w:tblGrid><w:gridCol w:w="4419"/><w:gridCol w:w="4419"/></w:tblGrid>
$filas</w:tbl><w:p><w:pPr><w:spacing w:before="0" w:after="0" w:line="20" w:lineRule="exact"/><w:rPr><w:sz w:val="2"/></w:rPr></w:pPr></w:p>
<w:sectPr><w:headerReference w:type="default" r:id="rIdH"/><w:pgSz w:w="12240" w:h="15840"/>
<w:pgMar w:top="1417" w:right="1701" w:bottom="1417" w:left="1701" w:header="708" w:footer="708" w:gutter="0"/></w:sectPr>
</w:body></w:document>"""

        val encabezado = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:hdr $NS>${lineaEncabezado(colegio)}${lineaEncabezado("FOTOS ${trabajo.uppercase()} $anio")}${lineaEncabezado(tipo)}<w:p/></w:hdr>"""

        val rels = StringBuilder()
        rels.append("""<Relationship Id="rIdH" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/header" Target="header1.xml"/>""")
        fotos.indices.forEach { n ->
            rels.append("""<Relationship Id="rIdF${n + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/foto${n + 1}.jpg"/>""")
        }

        ZipOutputStream(destino.outputStream()).use { z ->
            fun put(nombre: String, contenido: String) {
                z.putNextEntry(ZipEntry(nombre)); z.write(contenido.toByteArray(Charsets.UTF_8)); z.closeEntry()
            }
            put("[Content_Types].xml", CONTENT_TYPES)
            put("_rels/.rels", RELS)
            put("word/document.xml", documento)
            put("word/header1.xml", encabezado)
            put("word/_rels/document.xml.rels",
                """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">$rels</Relationships>""")
            fotos.forEachIndexed { n, f ->
                z.putNextEntry(ZipEntry("word/media/foto${n + 1}.jpg"))
                f.archivo.inputStream().use { it.copyTo(z) }
                z.closeEntry()
            }
        }
    }

    private fun celda(contenido: String) =
        """<w:tc><w:tcPr><w:tcW w:w="4419" w:type="dxa"/><w:vAlign w:val="center"/></w:tcPr>$contenido</w:tc>"""

    private fun lineaEncabezado(texto: String) =
        """<w:p><w:pPr><w:jc w:val="center"/><w:spacing w:after="0"/></w:pPr><w:r><w:rPr><w:rFonts w:ascii="Agency FB" w:hAnsi="Agency FB" w:cs="Arial"/><w:b/><w:bCs/><w:sz w:val="26"/></w:rPr><w:t xml:space="preserve">${esc(texto)}</w:t></w:r></w:p>"""

    private fun imagen(f: FotoDoc, n: Int): String {
        // Ajusta la foto a la celda sin deformarla.
        val escala = min(ANCHO_MAX / f.ancho, ALTO_MAX / f.alto)
        val cx = (f.ancho * escala).roundToLong()
        val cy = (f.alto * escala).roundToLong()
        return """<w:p><w:pPr><w:jc w:val="center"/><w:spacing w:before="60" w:after="60"/></w:pPr><w:r><w:drawing><wp:inline distT="0" distB="0" distL="0" distR="0"><wp:extent cx="$cx" cy="$cy"/><wp:docPr id="$n" name="Foto $n"/><wp:cNvGraphicFramePr><a:graphicFrameLocks noChangeAspect="1"/></wp:cNvGraphicFramePr><a:graphic><a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture"><pic:pic><pic:nvPicPr><pic:cNvPr id="$n" name="foto$n.jpg"/><pic:cNvPicPr/></pic:nvPicPr><pic:blipFill><a:blip r:embed="rIdF$n"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill><pic:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="$cx" cy="$cy"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></pic:spPr></pic:pic></a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>"""
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

    private const val NS = """xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main" xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture""""

    private const val CONTENT_TYPES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
<Default Extension="xml" ContentType="application/xml"/>
<Default Extension="jpg" ContentType="image/jpeg"/>
<Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
<Override PartName="/word/header1.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.header+xml"/>
</Types>"""

    private const val RELS = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""
}
