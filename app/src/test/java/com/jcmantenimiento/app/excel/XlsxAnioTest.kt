package com.jcmantenimiento.app.excel

import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.data.CuentaCobro
import com.jcmantenimiento.app.data.Empresa
import com.jcmantenimiento.app.data.Gasto
import com.jcmantenimiento.app.data.ItemCotizacion
import com.jcmantenimiento.app.data.Resumen
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipFile

/** El Excel del año se arma bien, con y sin gastos (datos de ejemplo, no reales). */
class XlsxAnioTest {
    private val empresa = Empresa("e", "Mi Empresa", "900.000.000-1", "Pepe Pérez")
    private val colegios = listOf(Colegio("a", "COLEGIO UNO IED", "U"), Colegio("b", "COLEGIO DOS IED", "D"))
    private val cots = listOf(
        Cotizacion("c1", "a", LocalDate.of(2026, 3, 2), "Pintura", "", listOf(ItemCotizacion(2.0, "Pintar muro", 150000.0))),
        Cotizacion("c2", "b", LocalDate.of(2026, 5, 9), "Baños", "", listOf(ItemCotizacion(1.0, "Arreglar & cambiar <llave>", 80000.0))),
    )
    private val cuentas = listOf(
        CuentaCobro("k1", "a", 19, 2026, LocalDate.of(2026, 3, 20), 300000.0, "Pintura", "c1"),
        CuentaCobro("k2", "b", 20, 2026, LocalDate.of(2026, 12, 1), 80000.0, "Baños", "c2"),
    )
    private val gastos = listOf(Gasto("g1", "a", "c1", LocalDate.of(2026, 3, 5), "Materiales", "Pintura blanca", 90000.0))

    private fun hojas(f: File) = ZipFile(f).use { z -> z.entries().toList().map { it.name } }

    @Test fun conGastos() {
        val f = File(System.getProperty("java.io.tmpdir"), "anio_con_gastos.xlsx")
        XlsxAnio.escribir(f, empresa, 2026, colegios, Resumen(emptyList(), cots, cuentas, emptyList(), gastos))
        val h = hojas(f)
        assertTrue(h.contains("xl/worksheets/sheet5.xml"))
        println("con gastos: ${f.absolutePath}")
    }

    @Test fun sinGastos() {
        val f = File(System.getProperty("java.io.tmpdir"), "anio_sin_gastos.xlsx")
        XlsxAnio.escribir(f, empresa, 2026, colegios, Resumen(emptyList(), cots, cuentas, emptyList()))
        val h = hojas(f)
        assertTrue(h.contains("xl/worksheets/sheet4.xml") && !h.contains("xl/worksheets/sheet5.xml"))
    }

    @Test fun vacio() {
        val f = File(System.getProperty("java.io.tmpdir"), "anio_vacio.xlsx")
        XlsxAnio.escribir(f, empresa, 2026, colegios, Resumen(emptyList(), emptyList(), emptyList(), emptyList()))
        assertTrue(f.length() > 0)
    }
}
