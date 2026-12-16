package com.jcmantenimiento.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class RedactorTest {
    private fun f(s: String) = Redactor.formal(s)

    @Test fun instalar() {
        assertEquals("Suministro e instalación de bombillo en el salón 5", f("Hoy instalé un bombillo en el salón 5").descripcion)
        assertEquals(1.0, f("Hoy instalé un bombillo en el salón 5").cantidad, 0.0)
    }
    @Test fun cantidad() {
        val p = f("cambié 3 chapas de los baños del segundo piso")
        assertEquals("Cambio de chapas de los baños del segundo piso", p.descripcion)
        assertEquals(3.0, p.cantidad, 0.0)
    }
    @Test fun sinTildesDictado() = assertEquals("Soldar sillas del aula 313", f("ya solde sillas del aula 313").descripcion)
    @Test fun pinturaM2() {
        val p = f("pintamos 40 metros de pared del pasillo")
        assertEquals("M2 aplicar pintura a 2 manos en pared del pasillo", p.descripcion)
        assertEquals(40.0, p.cantidad, 0.0)
    }
    @Test fun pinturaConArticulo() = assertEquals("Aplicar pintura a 2 manos en la puerta del comedor", f("pinté la puerta del comedor").descripcion)
    @Test fun acaboDe() = assertEquals("Destapar cañería del baño de niñas", f("acabo de destapar la cañería del baño de niñas").descripcion)
    @Test fun leCambie() = assertEquals("Cambio de guardas a la puerta de rectoría", f("le cambié las guardas a la puerta de rectoría").descripcion)
    @Test fun sinVerboConocido() = assertEquals("Mantenimiento a motobombas", f("mantenimiento a motobombas").descripcion)
    @Test fun separar() = assertEquals(
        listOf("cambié 2 chapas", "pinté la puerta del salón 3"),
        Redactor.separar("cambié 2 chapas y pinté la puerta del salón 3"),
    )
    @Test fun noSepararYNormal() = assertEquals(listOf("cambié chapas y bisagras"), Redactor.separar("cambié chapas y bisagras"))
    @Test fun parecidos() {
        val lista = listOf(
            ItemPrecio("1", "Suministro e instalacion de bombillos LED 18W pasillos", 35000.0),
            ItemPrecio("2", "Soldar espaldares sillas aula 313", 22000.0),
            ItemPrecio("3", "Cambio de guardas (con dos llaves)", 90000.0),
        )
        assertEquals("1", Redactor.parecidos("Suministro e instalación de bombillo en el salón 5", lista).first().id)
        assertEquals("3", Redactor.parecidos("cambio de guarda", lista).first().id)
    }
}
