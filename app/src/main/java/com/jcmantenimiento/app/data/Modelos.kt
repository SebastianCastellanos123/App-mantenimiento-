package com.jcmantenimiento.app.data

import java.time.LocalDate

data class Empresa(
    val id: String,
    val nombre: String,
    val nit: String?,
    val representante: String?,
    val cargo: String = "Representante legal",
    val regimen: String? = null,
)

data class Colegio(
    val id: String,
    val nombre: String,
    val sigla: String?,
    val nit: String? = null,
)

/** Sesión abierta: el usuario y la única empresa a la que pertenece. */
data class Sesion(
    val usuario: String,
    val empresa: Empresa,
)

data class ItemCotizacion(
    val cantidad: Double,
    val descripcion: String,
    val valorUnitario: Double,
) {
    val total: Double get() = cantidad * valorUnitario
}

data class Cotizacion(
    val id: String?,                 // null = todavía no se ha guardado
    val colegioId: String,
    val fecha: LocalDate,
    val titulo: String,
    val introduccion: String,
    val items: List<ItemCotizacion>,
) {
    val total: Double get() = items.sumOf { it.total }

    companion object {
        const val INTRO = "Me permito cotizar el mantenimiento preventivo, correctivo según corresponda,"
    }
}

/** Un trabajo de la lista de precios propia de la empresa. */
data class ItemPrecio(
    val id: String,
    val descripcion: String,
    val valorUnitario: Double,
)

enum class TipoFoto(val clave: String, val titulo: String) {
    ANTES("antes", "ANTES"), DESPUES("despues", "DESPUES");
    companion object { fun de(clave: String) = entries.first { it.clave == clave } }
}

data class Foto(
    val id: String,
    val colegioId: String,
    val trabajo: String,
    val tipo: TipoFoto,
    val ruta: String,        // ruta dentro del bucket "fotos": <empresa>/<colegio>/<uuid>.jpg
    val momento: String,
)

/** Una nota de lo que se estaba haciendo, con hora y (si se pudo) ubicación. */
data class NotaBitacora(
    val id: String,
    val colegioId: String?,
    val momento: java.time.OffsetDateTime,
    val texto: String,
    val lat: Double?,
    val lng: Double?,
)

/** Cuenta de cobro (documento equivalente): "No. 19-2026". */
data class CuentaCobro(
    val id: String?,
    val colegioId: String,
    val numero: Int,
    val anio: Int,
    val fecha: LocalDate,
    val valor: Double,
    val concepto: String,
    val cotizacionId: String?,
) {
    val numeroTexto get() = "${numero.toString().padStart(2, '0')}-$anio"
}


/** Lo que se gastó en un trabajo (opcional): materiales, ayudantes, transporte... */
data class Gasto(
    val id: String?,
    val colegioId: String,
    val cotizacionId: String?,
    val fecha: LocalDate,
    val tipo: String,
    val descripcion: String,
    val valor: Double,
) {
    companion object {
        val TIPOS = listOf("Materiales", "Ayudantes", "Transporte", "Herramienta", "Otro")
    }
}

/** Todo lo de un periodo (y opcionalmente un colegio) para el resumen. */
data class Resumen(
    val notas: List<NotaBitacora>,
    val cotizaciones: List<Cotizacion>,
    val cuentas: List<CuentaCobro>,
    val fotos: List<Foto>,
    val gastos: List<Gasto> = emptyList(),
)
