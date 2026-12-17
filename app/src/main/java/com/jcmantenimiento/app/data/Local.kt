package com.jcmantenimiento.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * Lo que vive en el celular para trabajar sin señal:
 * - una copia de lo último que se bajó (colegios, cotizaciones, precios, bitácora, fotos, cuentas);
 * - una cola de cosas hechas sin internet (notas, fotos, cotizaciones) que se suben solas después.
 */
class Local(context: Context) {
    private val carpeta = File(context.filesDir, "copia").apply { mkdirs() }
    private val archivoCola = File(context.filesDir, "cola.json")

    // ---------- Copia de lo bajado ----------
    fun guardar(clave: String, json: String) = File(carpeta, clave.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json").writeText(json)
    fun leer(clave: String): String? = File(carpeta, clave.replace(Regex("[^A-Za-z0-9_-]"), "_") + ".json").takeIf { it.exists() }?.readText()

    // ---------- Cola de pendientes ----------
    @Synchronized fun cola(): List<JSONObject> = runCatching {
        val a = JSONArray(archivoCola.readText()); (0 until a.length()).map { a.getJSONObject(it) }
    }.getOrDefault(emptyList())

    @Synchronized private fun escribir(l: List<JSONObject>) = archivoCola.writeText(JSONArray(l).toString())

    /** Agrega o reemplaza (misma "clave") una operación pendiente. */
    @Synchronized fun encolar(op: JSONObject) {
        val clave = op.getString("clave")
        escribir(cola().filterNot { it.getString("clave") == clave } + op)
    }

    @Synchronized fun quitar(clave: String) = escribir(cola().filterNot { it.getString("clave") == clave })

    @Synchronized fun reintento(clave: String): Int {
        val l = cola(); var n = 0
        l.firstOrNull { it.getString("clave") == clave }?.let { n = it.optInt("intentos") + 1; it.put("intentos", n) }
        escribir(l); return n
    }

    // ---------- Ids locales que ya tienen id real (para no duplicar al volver a guardar) ----------
    private val archivoIds = File(context.filesDir, "ids.json")
    @Synchronized fun mapear(local: String, real: String) {
        val o = runCatching { JSONObject(archivoIds.readText()) }.getOrDefault(JSONObject())
        archivoIds.writeText(o.put(local, real).toString())
    }
    @Synchronized fun real(id: String?): String? {
        if (!esLocal(id)) return id
        return runCatching { JSONObject(archivoIds.readText()).optString(id).takeIf { it.isNotBlank() } }.getOrNull() ?: id
    }

    companion object {
        fun nuevaId() = "local-" + java.util.UUID.randomUUID()
        fun esLocal(id: String?) = id?.startsWith("local-") == true

        // ---------- Conversión a JSON ----------
        fun colegioJ(c: Colegio) = JSONObject().put("id", c.id).put("nombre", c.nombre).put("sigla", c.sigla ?: JSONObject.NULL).put("nit", c.nit ?: JSONObject.NULL)
        fun colegioDe(o: JSONObject) = Colegio(o.getString("id"), o.getString("nombre"), o.optStringN("sigla"), o.optStringN("nit"))

        fun cotizacionJ(c: Cotizacion) = JSONObject().put("id", c.id ?: JSONObject.NULL).put("colegio_id", c.colegioId)
            .put("fecha", c.fecha.toString()).put("titulo", c.titulo).put("introduccion", c.introduccion)
            .put("items", JSONArray(c.items.map { JSONObject().put("cantidad", it.cantidad).put("descripcion", it.descripcion).put("valor_unitario", it.valorUnitario) }))
        fun cotizacionDe(o: JSONObject): Cotizacion {
            val its = o.getJSONArray("items")
            return Cotizacion(o.optStringN("id"), o.getString("colegio_id"), LocalDate.parse(o.getString("fecha")), o.getString("titulo"),
                o.optString("introduccion", Cotizacion.INTRO),
                (0 until its.length()).map { its.getJSONObject(it) }.map { ItemCotizacion(it.getDouble("cantidad"), it.getString("descripcion"), it.getDouble("valor_unitario")) })
        }

        fun precioJ(p: ItemPrecio) = JSONObject().put("id", p.id).put("descripcion", p.descripcion).put("valor_unitario", p.valorUnitario)
        fun precioDe(o: JSONObject) = ItemPrecio(o.getString("id"), o.getString("descripcion"), o.getDouble("valor_unitario"))

        fun notaJ(n: NotaBitacora) = JSONObject().put("id", n.id).put("colegio_id", n.colegioId ?: JSONObject.NULL).put("momento", n.momento.toString())
            .put("texto", n.texto).put("lat", n.lat ?: JSONObject.NULL).put("lng", n.lng ?: JSONObject.NULL)
        fun notaDe(o: JSONObject) = NotaBitacora(o.getString("id"), o.optStringN("colegio_id"), OffsetDateTime.parse(o.getString("momento")), o.getString("texto"),
            if (o.isNull("lat")) null else o.getDouble("lat"), if (o.isNull("lng")) null else o.getDouble("lng"))

        fun fotoJ(f: Foto) = JSONObject().put("id", f.id).put("colegio_id", f.colegioId).put("trabajo", f.trabajo).put("tipo", f.tipo.clave)
            .put("ruta", f.ruta).put("momento", f.momento)
        fun fotoDe(o: JSONObject) = Foto(o.getString("id"), o.getString("colegio_id"), o.getString("trabajo"), TipoFoto.de(o.getString("tipo")), o.getString("ruta"), o.getString("momento"))

        fun cuentaJ(c: CuentaCobro) = JSONObject().put("id", c.id ?: JSONObject.NULL).put("colegio_id", c.colegioId).put("numero", c.numero).put("anio", c.anio)
            .put("fecha", c.fecha.toString()).put("valor", c.valor).put("concepto", c.concepto).put("cotizacion_id", c.cotizacionId ?: JSONObject.NULL)
        fun cuentaDe(o: JSONObject) = CuentaCobro(o.optStringN("id"), o.getString("colegio_id"), o.getInt("numero"), o.getInt("anio"),
            LocalDate.parse(o.getString("fecha")), o.getDouble("valor"), o.getString("concepto"), o.optStringN("cotizacion_id"))

        fun gastoJ(g: Gasto) = JSONObject().put("id", g.id ?: JSONObject.NULL).put("colegio_id", g.colegioId)
            .put("cotizacion_id", g.cotizacionId ?: JSONObject.NULL).put("fecha", g.fecha.toString()).put("tipo", g.tipo)
            .put("descripcion", g.descripcion).put("valor", g.valor)
        fun gastoDe(o: JSONObject) = Gasto(o.optStringN("id"), o.getString("colegio_id"), o.optStringN("cotizacion_id"),
            LocalDate.parse(o.getString("fecha")), o.optString("tipo", "Materiales"), o.getString("descripcion"), o.getDouble("valor"))

        fun <T> lista(json: String?, de: (JSONObject) -> T): List<T>? = json?.let { s ->
            runCatching { val a = JSONArray(s); (0 until a.length()).map { de(a.getJSONObject(it)) } }.getOrNull()
        }
        fun <T> json(l: List<T>, a: (T) -> JSONObject) = JSONArray(l.map(a)).toString()

        private fun JSONObject.optStringN(k: String): String? = if (!has(k) || isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
    }
}
