package com.jcmantenimiento.app.data

import android.content.Context
import com.jcmantenimiento.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit
import java.net.URLEncoder
import java.time.LocalDate

class ErrorServidor(mensaje: String, val sinConexion: Boolean = false) : Exception(mensaje)

/**
 * Cliente mínimo de Supabase (Auth + REST) sin librerías extra.
 * Cada empresa entra con usuario y contraseña; por dentro el usuario se vuelve
 * un correo "<usuario>@empresas.jcm.app". Lo que cada empresa ve lo decide
 * la base de datos (RLS), no la app.
 */
class Supabase(context: Context) {
    private val url = BuildConfig.SUPABASE_URL.trimEnd('/')
    private val anonKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val prefs = context.getSharedPreferences("sesion", Context.MODE_PRIVATE)

    val configurado: Boolean get() = url.isNotBlank() && anonKey.isNotBlank()

    private var accessToken: String? = null
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    suspend fun entrar(usuario: String, contrasena: String): Sesion {
        val u = usuario.trim().lowercase()
        val body = JSONObject().put("email", correoDe(u)).put("password", contrasena)
        val r = pedir("POST", "/auth/v1/token?grant_type=password", body.toString(), autenticado = false)
        guardarTokens(JSONObject(r))
        return cargarSesion()
    }

    /**
     * Reabre la última sesión guardada. Sin internet (obra sin señal) no la cierra:
     * abre con los datos guardados de la empresa y renueva el token cuando vuelva la conexión.
     * Solo la cierra si el servidor dice que ya no es válida.
     */
    suspend fun reanudar(): Sesion? {
        val refresh = prefs.getString("refresh", null) ?: return null
        return try {
            val body = JSONObject().put("refresh_token", refresh)
            val r = pedir("POST", "/auth/v1/token?grant_type=refresh_token", body.toString(), autenticado = false)
            guardarTokens(JSONObject(r))
            cargarSesion()
        } catch (e: ErrorServidor) {
            if (e.sinConexion) sesionGuardada() else { salir(); null }
        }
    }

    private fun sesionGuardada(): Sesion? {
        val o = prefs.getString("sesion", null)?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return null
        return Sesion(
            usuario = o.getString("usuario"),
            empresa = Empresa(o.getString("id"), o.getString("nombre"), o.optStringOrNull("nit"), o.optStringOrNull("representante"),
                o.optStringOrNull("cargo") ?: "Representante legal", o.optStringOrNull("regimen")),
        )
    }

    fun salir() {
        accessToken = null
        prefs.edit().clear().apply()
    }

    /** Crea (id null) o actualiza un colegio. */
    suspend fun guardarColegio(id: String?, nombre: String, nit: String?): Colegio {
        val fila = JSONObject().put("nombre", nombre).put("nit", nit?.takeIf { it.isNotBlank() } ?: JSONObject.NULL)
        val r = try {
            if (id == null) pedir("POST", "/rest/v1/colegios", fila.toString(), prefer = "return=representation")
            else pedir("PATCH", "/rest/v1/colegios?id=eq.${enc(id)}", fila.toString(), prefer = "return=representation")
        } catch (e: ErrorServidor) {
            if (e.message.orEmpty().contains("409") || e.message.orEmpty().contains("duplicate"))
                throw ErrorServidor("Ya existe un colegio con ese nombre.")
            if (e.message.orEmpty().contains("403") || e.message.orEmpty().contains("42501") || e.message.orEmpty().contains("row-level"))
                throw ErrorServidor("Falta correr en el servidor el archivo 04_colegios_y_sin_internet.sql.")
            throw e
        }
        val arr = JSONArray(r)
        if (arr.length() == 0) throw ErrorServidor("Falta correr en el servidor el archivo 04_colegios_y_sin_internet.sql.")
        val o = arr.getJSONObject(0)
        return Colegio(o.getString("id"), o.getString("nombre"), o.optStringOrNull("sigla"), o.optStringOrNull("nit"))
    }

    suspend fun colegios(): List<Colegio> {
        val arr = JSONArray(pedir("GET", "/rest/v1/colegios?select=id,nombre,sigla,nit&activo=eq.true&order=nombre"))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Colegio(o.getString("id"), o.getString("nombre"), o.optStringOrNull("sigla"), o.optStringOrNull("nit"))
        }
    }

    // ---------- Cotizaciones ----------
    // RLS solo deja ver y escribir las de la empresa del usuario; empresa_id va igual por la regla "with check".

    suspend fun cotizaciones(colegioId: String): List<Cotizacion> {
        val q = "/rest/v1/cotizaciones?select=id,colegio_id,fecha,titulo,introduccion," +
            "cotizacion_items(orden,cantidad,descripcion,valor_unitario)" +
            "&colegio_id=eq.${enc(colegioId)}&order=fecha.desc,created_at.desc"
        val arr = JSONArray(pedir("GET", q))
        return (0 until arr.length()).map { cotizacionDe(arr.getJSONObject(it)) }
    }

    private fun cotizacionDe(o: JSONObject): Cotizacion {
        val its = o.getJSONArray("cotizacion_items")
        val items = (0 until its.length()).map { its.getJSONObject(it) }
            .sortedBy { it.optInt("orden") }
            .map { ItemCotizacion(it.getDouble("cantidad"), it.getString("descripcion"), it.getDouble("valor_unitario")) }
        return Cotizacion(
            id = o.getString("id"),
            colegioId = o.getString("colegio_id"),
            fecha = LocalDate.parse(o.getString("fecha")),
            titulo = o.getString("titulo"),
            introduccion = o.optStringOrNull("introduccion") ?: Cotizacion.INTRO,
            items = items,
        )
    }

    /** Crea o actualiza la cotización con todos sus ítems. Devuelve el id. */
    suspend fun guardarCotizacion(empresaId: String, c: Cotizacion): String {
        val cab = JSONObject()
            .put("empresa_id", empresaId)
            .put("colegio_id", c.colegioId)
            .put("fecha", c.fecha.toString())
            .put("titulo", c.titulo)
            .put("introduccion", c.introduccion)
        val id = if (c.id == null) {
            JSONArray(pedir("POST", "/rest/v1/cotizaciones", cab.toString(), prefer = "return=representation"))
                .getJSONObject(0).getString("id")
        } else {
            pedir("PATCH", "/rest/v1/cotizaciones?id=eq.${enc(c.id)}", cab.toString())
            pedir("DELETE", "/rest/v1/cotizacion_items?cotizacion_id=eq.${enc(c.id)}")
            c.id
        }
        if (c.items.isNotEmpty()) {
            val filas = JSONArray()
            c.items.forEachIndexed { i, it ->
                filas.put(JSONObject().put("cotizacion_id", id).put("orden", i + 1)
                    .put("cantidad", it.cantidad).put("descripcion", it.descripcion).put("valor_unitario", it.valorUnitario))
            }
            pedir("POST", "/rest/v1/cotizacion_items", filas.toString())
        }
        return id
    }

    suspend fun borrarCotizacion(id: String) {
        pedir("DELETE", "/rest/v1/cotizaciones?id=eq.${enc(id)}")
    }

    // ---------- Lista de precios ----------

    suspend fun precios(): List<ItemPrecio> {
        val arr = JSONArray(pedir("GET", "/rest/v1/items_precio?select=id,descripcion,valor_unitario&order=updated_at.desc"))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            ItemPrecio(o.getString("id"), o.getString("descripcion"), o.getDouble("valor_unitario"))
        }
    }

    /** Lo que se cotizó queda en la lista de precios: nuevo si no estaba, precio al día si cambió. */
    suspend fun recordarPrecios(empresaId: String, items: List<ItemCotizacion>, conocidos: List<ItemPrecio>) {
        val porTexto = conocidos.associateBy { normalizar(it.descripcion) }
        val nuevos = JSONArray()
        for (it in items.distinctBy { normalizar(it.descripcion) }) {
            val previo = porTexto[normalizar(it.descripcion)]
            if (previo == null) {
                nuevos.put(JSONObject().put("empresa_id", empresaId).put("descripcion", it.descripcion.trim())
                    .put("valor_unitario", it.valorUnitario))
            } else if (previo.valorUnitario != it.valorUnitario) {
                val cambio = JSONObject().put("valor_unitario", it.valorUnitario).put("updated_at", java.time.Instant.now().toString())
                pedir("PATCH", "/rest/v1/items_precio?id=eq.${enc(previo.id)}", cambio.toString())
            }
        }
        if (nuevos.length() > 0) pedir("POST", "/rest/v1/items_precio", nuevos.toString())
    }

    // ---------- Fotos ----------
    // El archivo va al bucket privado "fotos" en la carpeta de la empresa; la fila en la tabla "fotos".

    suspend fun fotos(colegioId: String): List<Foto> {
        val q = "/rest/v1/fotos?select=id,colegio_id,trabajo,tipo,storage_path,momento" +
            "&colegio_id=eq.${enc(colegioId)}&order=momento.asc"
        val arr = JSONArray(pedir("GET", q))
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Foto(o.getString("id"), o.getString("colegio_id"), o.getString("trabajo"),
                TipoFoto.de(o.getString("tipo")), o.getString("storage_path"), o.getString("momento"))
        }
    }

    fun rutaNuevaFoto(empresaId: String, colegioId: String) = "$empresaId/$colegioId/${java.util.UUID.randomUUID()}.jpg"

    suspend fun subirFoto(
        empresaId: String, colegioId: String, trabajo: String, tipo: TipoFoto, jpeg: ByteArray,
        ruta: String = rutaNuevaFoto(empresaId, colegioId), momento: String? = null,
    ): Foto {
        try { pedirBytes("POST", "/storage/v1/object/fotos/$ruta", jpeg, "image/jpeg") }
        catch (e: ErrorServidor) { if (!e.message.orEmpty().contains("exists") && !e.message.orEmpty().contains("409")) throw e }
        val fila = JSONObject().put("empresa_id", empresaId).put("colegio_id", colegioId)
            .put("trabajo", trabajo).put("tipo", tipo.clave).put("storage_path", ruta)
        momento?.let { fila.put("momento", it) }
        val o = JSONArray(pedir("POST", "/rest/v1/fotos", fila.toString(), prefer = "return=representation")).getJSONObject(0)
        return Foto(o.getString("id"), colegioId, trabajo, tipo, ruta, o.getString("momento"))
    }

    suspend fun descargarFoto(ruta: String): ByteArray =
        pedirBytes("GET", "/storage/v1/object/authenticated/fotos/$ruta", null, null)

    suspend fun borrarFoto(f: Foto) {
        pedir("DELETE", "/rest/v1/fotos?id=eq.${enc(f.id)}")
        runCatching { pedirBytes("DELETE", "/storage/v1/object/fotos/${f.ruta}", null, null) }
    }

    private suspend fun pedirBytes(metodo: String, ruta: String, cuerpo: ByteArray?, tipo: String?): ByteArray =
        withContext(Dispatchers.IO) {
            if (!configurado) throw ErrorServidor("La app aún no está conectada al servidor.")
            if (accessToken == null) {
                try { renovarTokenSync() } catch (e: IOException) {
                    throw ErrorServidor("No hay conexión con el servidor. Revisa el internet e intenta de nuevo.", sinConexion = true)
                }
            }
            fun armar() = Request.Builder().url(url + ruta)
                .header("apikey", anonKey)
                .apply { accessToken?.let { header("Authorization", "Bearer $it") } }
                .method(metodo, cuerpo?.toRequestBody(tipo?.toMediaType()))
                .build()
            try {
                var r = http.newCall(armar()).execute()
                if ((r.code == 401 || r.code == 400 && r.peekBody(2048).string().contains("exp")) && renovarTokenSync()) {
                    r.close(); r = http.newCall(armar()).execute()
                }
                r.use {
                    val datos = it.body?.bytes() ?: ByteArray(0)
                    if (!it.isSuccessful) throw ErrorServidor(mensajeDeError(ruta, it.code, String(datos)))
                    datos
                }
            } catch (e: IOException) {
                throw ErrorServidor("No hay conexión con el servidor. Revisa el internet e intenta de nuevo.", sinConexion = true)
            }
        }

    // ---------- Bitácora ----------

    /** Notas de un día (hora de Colombia) en un colegio. */
    suspend fun bitacora(colegioId: String, dia: LocalDate): List<NotaBitacora> {
        val zona = java.time.ZoneId.of("America/Bogota")
        val desde = dia.atStartOfDay(zona).toOffsetDateTime().toString()
        val hasta = dia.plusDays(1).atStartOfDay(zona).toOffsetDateTime().toString()
        val q = "/rest/v1/bitacora?select=id,colegio_id,momento,texto,lat,lng&colegio_id=eq.${enc(colegioId)}" +
            "&momento=gte.${enc(desde)}&momento=lt.${enc(hasta)}&order=momento.asc"
        val arr = JSONArray(pedir("GET", q))
        return (0 until arr.length()).map { notaDe(arr.getJSONObject(it)) }
    }

    suspend fun anotar(empresaId: String, colegioId: String, texto: String, lat: Double?, lng: Double?, momento: String? = null): NotaBitacora {
        val fila = JSONObject().put("empresa_id", empresaId).put("colegio_id", colegioId).put("texto", texto)
        momento?.let { fila.put("momento", it) }
        if (lat != null && lng != null) fila.put("lat", lat).put("lng", lng)
        val o = JSONArray(pedir("POST", "/rest/v1/bitacora", fila.toString(), prefer = "return=representation")).getJSONObject(0)
        return notaDe(o)
    }

    suspend fun borrarNota(id: String) {
        pedir("DELETE", "/rest/v1/bitacora?id=eq.${enc(id)}")
    }

    private fun notaDe(o: JSONObject) = NotaBitacora(
        id = o.getString("id"),
        colegioId = o.optStringOrNull("colegio_id"),
        momento = java.time.OffsetDateTime.parse(o.getString("momento")),
        texto = o.getString("texto"),
        lat = if (o.isNull("lat")) null else o.getDouble("lat"),
        lng = if (o.isNull("lng")) null else o.getDouble("lng"),
    )

    // ---------- Cuentas de cobro ----------

    suspend fun cuentasCobro(colegioId: String): List<CuentaCobro> {
        val q = "/rest/v1/cuentas_cobro?select=id,colegio_id,numero,anio,fecha,valor,concepto,cotizacion_id" +
            "&colegio_id=eq.${enc(colegioId)}&order=anio.desc,numero.desc"
        val arr = JSONArray(pedir("GET", q))
        return (0 until arr.length()).map { cuentaDe(arr.getJSONObject(it)) }
    }

    /** Siguiente número del año para la empresa (todas los colegios comparten el consecutivo). */
    suspend fun siguienteNumero(anio: Int): Int? {
        val arr = JSONArray(pedir("GET", "/rest/v1/cuentas_cobro?select=numero&anio=eq.$anio&order=numero.desc&limit=1"))
        return if (arr.length() == 0) null else arr.getJSONObject(0).getInt("numero") + 1
    }

    suspend fun guardarCuenta(empresaId: String, c: CuentaCobro): CuentaCobro {
        val fila = JSONObject().put("empresa_id", empresaId).put("colegio_id", c.colegioId)
            .put("numero", c.numero).put("anio", c.anio).put("fecha", c.fecha.toString())
            .put("valor", c.valor).put("concepto", c.concepto)
            .put("cotizacion_id", c.cotizacionId ?: JSONObject.NULL)
        val r = try {
            if (c.id == null) pedir("POST", "/rest/v1/cuentas_cobro", fila.toString(), prefer = "return=representation")
            else pedir("PATCH", "/rest/v1/cuentas_cobro?id=eq.${enc(c.id)}", fila.toString(), prefer = "return=representation")
        } catch (e: ErrorServidor) {
            if (e.message.orEmpty().contains("409") || e.message.orEmpty().contains("duplicate"))
                throw ErrorServidor("Ya existe la cuenta de cobro No. ${c.numeroTexto}. Cambia el número.")
            if (e.message.orEmpty().contains("404") || e.message.orEmpty().contains("cuentas_cobro"))
                throw ErrorServidor("Falta crear la tabla de cuentas de cobro en el servidor (archivo 02_cuentas_cobro.sql).")
            throw e
        }
        return cuentaDe(JSONArray(r).getJSONObject(0))
    }

    suspend fun borrarCuenta(id: String) {
        pedir("DELETE", "/rest/v1/cuentas_cobro?id=eq.${enc(id)}")
    }

    private fun cuentaDe(o: JSONObject) = CuentaCobro(
        id = o.getString("id"),
        colegioId = o.getString("colegio_id"),
        numero = o.getInt("numero"),
        anio = o.getInt("anio"),
        fecha = LocalDate.parse(o.getString("fecha")),
        valor = o.getDouble("valor"),
        concepto = o.getString("concepto"),
        cotizacionId = o.optStringOrNull("cotizacion_id"),
    )

    // ---------- Gastos (opcional) ----------

    private val SIN_GASTOS = "Falta crear la tabla de gastos en el servidor (archivo 05_gastos.sql)."
    private fun faltaTablaGastos(e: ErrorServidor) = e.message.orEmpty().let { it.contains("gastos") || it.contains("404") || it.contains("42P01") }

    suspend fun gastos(colegioId: String): List<Gasto> {
        val q = "/rest/v1/gastos?select=id,colegio_id,cotizacion_id,fecha,tipo,descripcion,valor" +
            "&colegio_id=eq.${enc(colegioId)}&order=fecha.desc,created_at.desc"
        val arr = try { JSONArray(pedir("GET", q)) } catch (e: ErrorServidor) {
            if (!e.sinConexion && faltaTablaGastos(e)) throw ErrorServidor(SIN_GASTOS); throw e
        }
        return (0 until arr.length()).map { gastoDe(arr.getJSONObject(it)) }
    }

    suspend fun guardarGasto(empresaId: String, g: Gasto): Gasto {
        val fila = JSONObject().put("empresa_id", empresaId).put("colegio_id", g.colegioId)
            .put("cotizacion_id", g.cotizacionId ?: JSONObject.NULL).put("fecha", g.fecha.toString())
            .put("tipo", g.tipo).put("descripcion", g.descripcion).put("valor", g.valor)
        val r = try {
            if (g.id == null) pedir("POST", "/rest/v1/gastos", fila.toString(), prefer = "return=representation")
            else pedir("PATCH", "/rest/v1/gastos?id=eq.${enc(g.id)}", fila.toString(), prefer = "return=representation")
        } catch (e: ErrorServidor) {
            if (!e.sinConexion && faltaTablaGastos(e)) throw ErrorServidor(SIN_GASTOS); throw e
        }
        return gastoDe(JSONArray(r).getJSONObject(0))
    }

    suspend fun borrarGasto(id: String) {
        pedir("DELETE", "/rest/v1/gastos?id=eq.${enc(id)}")
    }

    private fun gastoDe(o: JSONObject) = Gasto(
        id = o.getString("id"),
        colegioId = o.getString("colegio_id"),
        cotizacionId = o.optStringOrNull("cotizacion_id"),
        fecha = LocalDate.parse(o.getString("fecha")),
        tipo = o.optStringOrNull("tipo") ?: "Materiales",
        descripcion = o.getString("descripcion"),
        valor = o.getDouble("valor"),
    )

    /** Gastos entre dos fechas; si la tabla no existe todavía (gastos sin usar) devuelve lista vacía. */
    private suspend fun gastosEntre(desde: LocalDate, hasta: LocalDate, col: String): List<Gasto> {
        val a = try {
            JSONArray(pedir("GET", "/rest/v1/gastos?select=id,colegio_id,cotizacion_id,fecha,tipo,descripcion,valor" +
                "&fecha=gte.$desde&fecha=lte.$hasta$col&order=fecha.asc&limit=3000"))
        } catch (e: ErrorServidor) { if (e.sinConexion) throw e; JSONArray() }
        return (0 until a.length()).map { gastoDe(a.getJSONObject(it)) }
    }

    /** Todo lo de un año para el Excel del contador: cotizaciones, cuentas de cobro y gastos. */
    suspend fun anio(anio: Int): Resumen = coroutineScope {
        val desde = LocalDate.of(anio, 1, 1); val hasta = LocalDate.of(anio, 12, 31)
        val cots = async {
            val a = JSONArray(pedir("GET", "/rest/v1/cotizaciones?select=id,colegio_id,fecha,titulo,introduccion,cotizacion_items(orden,cantidad,descripcion,valor_unitario)" +
                "&fecha=gte.$desde&fecha=lte.$hasta&order=fecha.asc&limit=3000"))
            (0 until a.length()).map { cotizacionDe(a.getJSONObject(it)) }
        }
        val cuentas = async {
            val a = JSONArray(pedir("GET", "/rest/v1/cuentas_cobro?select=id,colegio_id,numero,anio,fecha,valor,concepto,cotizacion_id" +
                "&fecha=gte.$desde&fecha=lte.$hasta&order=numero.asc&limit=3000"))
            (0 until a.length()).map { cuentaDe(a.getJSONObject(it)) }
        }
        val gastos = async { gastosEntre(desde, hasta, "") }
        Resumen(emptyList(), cots.await(), cuentas.await(), emptyList(), gastos.await())
    }

    // ---------- Resumen (sin IA: consultas fijas) ----------

    /** Bitácora, cotizaciones, cuentas de cobro y fotos entre dos fechas (inclusive), de todos o un colegio. */
    suspend fun resumen(desde: LocalDate, hasta: LocalDate, colegioId: String?): Resumen = coroutineScope {
        val zona = java.time.ZoneId.of("America/Bogota")
        val ini = enc(desde.atStartOfDay(zona).toOffsetDateTime().toString())
        val fin = enc(hasta.plusDays(1).atStartOfDay(zona).toOffsetDateTime().toString())
        val col = colegioId?.let { "&colegio_id=eq.${enc(it)}" } ?: ""
        val notas = async {
            val a = JSONArray(pedir("GET", "/rest/v1/bitacora?select=id,colegio_id,momento,texto,lat,lng&momento=gte.$ini&momento=lt.$fin$col&order=momento.asc&limit=500"))
            (0 until a.length()).map { notaDe(a.getJSONObject(it)) }
        }
        val cots = async {
            val a = JSONArray(pedir("GET", "/rest/v1/cotizaciones?select=id,colegio_id,fecha,titulo,introduccion,cotizacion_items(orden,cantidad,descripcion,valor_unitario)" +
                "&fecha=gte.$desde&fecha=lte.$hasta$col&order=fecha.desc&limit=300"))
            (0 until a.length()).map { cotizacionDe(a.getJSONObject(it)) }
        }
        val cuentas = async {
            val r = runCatching {
                JSONArray(pedir("GET", "/rest/v1/cuentas_cobro?select=id,colegio_id,numero,anio,fecha,valor,concepto,cotizacion_id" +
                    "&fecha=gte.$desde&fecha=lte.$hasta$col&order=anio.desc,numero.desc&limit=300"))
            }.getOrNull() ?: JSONArray()
            (0 until r.length()).map { cuentaDe(r.getJSONObject(it)) }
        }
        val fotos = async {
            val a = JSONArray(pedir("GET", "/rest/v1/fotos?select=id,colegio_id,trabajo,tipo,storage_path,momento&momento=gte.$ini&momento=lt.$fin$col&limit=2000"))
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Foto(o.getString("id"), o.getString("colegio_id"), o.getString("trabajo"), TipoFoto.de(o.getString("tipo")),
                    o.getString("storage_path"), o.getString("momento"))
            }
        }
        val gastos = async { gastosEntre(desde, hasta, col) }
        Resumen(notas.await(), cots.await(), cuentas.await(), fotos.await(), gastos.await())
    }

    private suspend fun cargarSesion(): Sesion {
        val uid = prefs.getString("uid", null) ?: throw ErrorServidor("Sesión inválida")
        val q = "/rest/v1/perfiles?select=usuario,empresa:empresas(id,nombre,nit,representante,cargo,regimen)&user_id=eq.${enc(uid)}"
        val arr = JSONArray(pedir("GET", q))
        if (arr.length() == 0) {
            salir()
            throw ErrorServidor("Este usuario no tiene una empresa asignada. Pídele al administrador que lo ligue a su empresa.")
        }
        val p = arr.getJSONObject(0)
        val e = p.getJSONObject("empresa")
        prefs.edit().putString("sesion", JSONObject(e.toString()).put("usuario", p.getString("usuario")).toString()).apply()
        return Sesion(
            usuario = p.getString("usuario"),
            empresa = Empresa(
                e.getString("id"), e.getString("nombre"), e.optStringOrNull("nit"), e.optStringOrNull("representante"),
                e.optStringOrNull("cargo") ?: "Representante legal",
                e.optStringOrNull("regimen"),
            ),
        )
    }

    private fun guardarTokens(o: JSONObject) {
        accessToken = o.getString("access_token")
        prefs.edit()
            .putString("refresh", o.getString("refresh_token"))
            .putString("uid", o.getJSONObject("user").getString("id"))
            .apply()
    }

    private suspend fun pedir(
        metodo: String, ruta: String, cuerpo: String? = null, autenticado: Boolean = true, prefer: String? = null,
    ): String =
        withContext(Dispatchers.IO) {
            if (!configurado) throw ErrorServidor("La app aún no está conectada al servidor.")
            if (autenticado && accessToken == null) {
                try { renovarTokenSync() } catch (e: IOException) {
                    throw ErrorServidor("No hay conexión con el servidor. Revisa el internet e intenta de nuevo.", sinConexion = true)
                }
            }
            val req = Request.Builder().url(url + ruta)
                // La clave publicable (sb_publishable_...) va solo en "apikey": no es un JWT.
                // "Authorization" lleva únicamente el token de la sesión del usuario.
                .header("apikey", anonKey)
                .apply {
                    val token = if (autenticado) accessToken else null
                    if (token != null) header("Authorization", "Bearer $token")
                    prefer?.let { header("Prefer", it) }
                }
                .method(metodo, cuerpo?.toRequestBody(JSON))
                .build()
            try {
                var (codigo, texto) = ejecutar(req)
                // El token de sesión dura una hora: si venció, se renueva una vez y se repite.
                if (codigo == 401 && autenticado && renovarTokenSync()) {
                    val (c2, t2) = ejecutar(req.newBuilder().header("Authorization", "Bearer $accessToken").build())
                    codigo = c2; texto = t2
                }
                if (codigo !in 200..299) throw ErrorServidor(mensajeDeError(ruta, codigo, texto))
                texto
            } catch (e: IOException) {
                throw ErrorServidor("No hay conexión con el servidor. Revisa el internet e intenta de nuevo.", sinConexion = true)
            }
        }

    private fun ejecutar(req: Request): Pair<Int, String> =
        http.newCall(req).execute().use { r -> r.code to r.body?.string().orEmpty() }

    @Synchronized
    private fun renovarTokenSync(): Boolean {
        val refresh = prefs.getString("refresh", null) ?: return false
        val req = Request.Builder().url("$url/auth/v1/token?grant_type=refresh_token")
            .header("apikey", anonKey)
            .post(JSONObject().put("refresh_token", refresh).toString().toRequestBody(JSON))
            .build()
        val (codigo, texto) = ejecutar(req)
        if (codigo !in 200..299) return false
        guardarTokens(JSONObject(texto))
        return true
    }

    private fun mensajeDeError(ruta: String, codigo: Int, texto: String): String {
        val detalle = runCatching { JSONObject(texto) }.getOrNull()
        val code = detalle?.optString("error_code").orEmpty()
        return when {
            code == "invalid_credentials" || (codigo == 400 && ruta.startsWith("/auth/")) -> "Usuario o contraseña incorrectos."
            codigo == 401 || codigo == 403 -> "La sesión venció. Vuelve a entrar."
            else -> "Error del servidor ($codigo): ${detalle?.optString("message").orEmpty()}".trimEnd(' ', ':')
        }
    }

    companion object {
        const val DOMINIO = "empresas.jcm.app"
        private val JSON = "application/json".toMediaType()
        fun correoDe(usuario: String) = "$usuario@$DOMINIO"
        fun normalizar(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
        private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
        private fun JSONObject.optStringOrNull(k: String): String? =
            if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() }
    }
}
