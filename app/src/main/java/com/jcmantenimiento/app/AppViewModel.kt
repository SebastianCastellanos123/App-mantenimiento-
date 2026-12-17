package com.jcmantenimiento.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jcmantenimiento.app.data.Colegio
import com.jcmantenimiento.app.data.Cotizacion
import com.jcmantenimiento.app.data.ErrorServidor
import com.jcmantenimiento.app.data.ItemPrecio
import com.jcmantenimiento.app.data.Sesion
import com.jcmantenimiento.app.data.Supabase
import com.jcmantenimiento.app.excel.XlsxCotizacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import android.net.ConnectivityManager
import android.net.Network
import com.jcmantenimiento.app.data.Local
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import com.jcmantenimiento.app.data.Redactor
import com.jcmantenimiento.app.data.ItemCotizacion
import com.jcmantenimiento.app.data.CuentaCobro
import com.jcmantenimiento.app.excel.XlsxCuentaCobro
import java.time.ZoneId
import com.jcmantenimiento.app.data.NotaBitacora
import com.jcmantenimiento.app.bitacora.Ubicacion
import android.net.Uri
import com.jcmantenimiento.app.data.Foto
import com.jcmantenimiento.app.data.TipoFoto
import com.jcmantenimiento.app.fotos.DocxFotos
import com.jcmantenimiento.app.fotos.Imagenes
import java.time.LocalDate
import com.jcmantenimiento.app.data.Gasto
import com.jcmantenimiento.app.excel.XlsxAnio
import com.jcmantenimiento.app.pdf.PdfDocumentos

sealed interface Pantalla {
    data object Cargando : Pantalla
    data object Entrar : Pantalla
    data object Inicio : Pantalla
    data class EnColegio(val colegio: Colegio) : Pantalla
    data class Cotizaciones(val colegio: Colegio) : Pantalla
    data class EditarCotizacion(val colegio: Colegio, val cotizacion: Cotizacion) : Pantalla
    data class Informes(val colegio: Colegio) : Pantalla
    data class FotosTrabajo(val colegio: Colegio, val trabajo: String) : Pantalla
    data class Bitacora(val colegio: Colegio) : Pantalla
    data object Resumen : Pantalla
    data object Tutorial : Pantalla
    data class Cuentas(val colegio: Colegio) : Pantalla
    data class EditarCuenta(val colegio: Colegio, val cuenta: CuentaCobro) : Pantalla
    data class Gastos(val colegio: Colegio) : Pantalla
}

/** En qué formato sacar un documento para mandarlo. */
enum class Formato { EXCEL, PDF }

/** Archivos listos para mandar por WhatsApp, correo, etc. */
data class Compartir(val archivos: List<File>, val mime: String, val titulo: String)

const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
const val MIME_DOCX = "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
const val MIME_PDF = "application/pdf"

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val api = Supabase(app)
    private val local = Local(app)
    private val zona = ZoneId.of("America/Bogota")
    private val prefs = app.getSharedPreferences("app", android.content.Context.MODE_PRIVATE)

    /** Cosas hechas sin internet que todavía no se han subido. */
    var pendientes by mutableStateOf(local.cola().size); private set
    var sincronizando by mutableStateOf(false); private set
    private val candado = Mutex()

    /** Cuando el celular recupera internet, se sube lo pendiente solo. */
    private val red = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { viewModelScope.launch { sincronizar() } }
    }

    var pantalla by mutableStateOf<Pantalla>(Pantalla.Cargando); private set
    var sesion by mutableStateOf<Sesion?>(null); private set
    var colegios by mutableStateOf<List<Colegio>>(emptyList()); private set
    var error by mutableStateOf<String?>(null); private set
    var ocupado by mutableStateOf(false); private set

    var cotizaciones by mutableStateOf<List<Cotizacion>>(emptyList()); private set
    var cargandoCotizaciones by mutableStateOf(false); private set
    var precios by mutableStateOf<List<ItemPrecio>>(emptyList()); private set
    var aviso by mutableStateOf<String?>(null); private set

    /** Archivos listos para compartir; la actividad abre el menú y luego llama a [compartido]. */
    var compartir by mutableStateOf<Compartir?>(null); private set

    val imagenes = Imagenes(app)
    var fotos by mutableStateOf<List<Foto>>(emptyList()); private set
    var cargandoFotos by mutableStateOf(false); private set
    var progresoFotos by mutableStateOf<String?>(null); private set
    /** Sube cada vez que llega una foto nueva al celular, para redibujar las miniaturas. */
    var versionMiniaturas by mutableStateOf(0); private set

    val servidorConfigurado get() = api.configurado

    init {
        runCatching { app.getSystemService(ConnectivityManager::class.java).registerDefaultNetworkCallback(red) }
        viewModelScope.launch {
            val s = if (api.configurado) api.reanudar() else null
            if (s != null) abrir(s) else pantalla = Pantalla.Entrar
        }
    }

    fun entrar(usuario: String, contrasena: String) {
        if (usuario.isBlank() || contrasena.isBlank()) {
            error = "Escribe el usuario y la contraseña."; return
        }
        viewModelScope.launch {
            ocupado = true; error = null
            try { abrir(api.entrar(usuario, contrasena)) }
            catch (e: ErrorServidor) { error = e.message }
            finally { ocupado = false }
        }
    }

    fun salir() {
        api.salir(); sesion = null; colegios = emptyList(); cotizaciones = emptyList(); precios = emptyList(); fotos = emptyList(); notas = emptyList(); cuentas = emptyList(); gastos = emptyList()
        pantalla = Pantalla.Entrar
    }

    fun abrirColegio(c: Colegio) { pantalla = Pantalla.EnColegio(c) }
    fun irAInicio() { pantalla = Pantalla.Inicio }

    fun recargarColegios() {
        viewModelScope.launch {
            try { colegios = conCopia("colegios", { api.colegios() }, Local::colegioJ, Local::colegioDe); error = null }
            catch (e: ErrorServidor) { error = e.message }
            sincronizar()
        }
    }

    override fun onCleared() {
        runCatching { getApplication<Application>().getSystemService(ConnectivityManager::class.java).unregisterNetworkCallback(red) }
    }

    // ---------- Sin internet: copia local y cola de pendientes ----------

    /** Baja la lista y guarda copia; sin internet devuelve la última copia y avisa. */
    private suspend fun <T> conCopia(clave: String, bajar: suspend () -> List<T>, a: (T) -> JSONObject, de: (JSONObject) -> T): List<T> =
        try {
            val l = bajar()
            withContext(Dispatchers.IO) { local.guardar(clave, Local.json(l, a)) }
            l
        } catch (e: ErrorServidor) {
            if (!e.sinConexion) throw e
            val copia = withContext(Dispatchers.IO) { Local.lista(local.leer(clave), de) }
            aviso = if (copia != null) "Sin internet: estás viendo lo último guardado en el celular."
                else "Sin internet. Lo que hagas se guarda en el celular y se sube cuando vuelva la señal."
            copia ?: emptyList()
        }

    private fun pendientesDe(tipo: String) = local.cola().filter { it.getString("tipo") == tipo }

    private fun actualizarPendientes() { pendientes = local.cola().size }

    /** Sube en orden lo hecho sin internet. Para si vuelve a faltar la señal. */
    fun sincronizarAhora() { viewModelScope.launch { sincronizar(avisar = true) } }

    private suspend fun sincronizar(avisar: Boolean = false) {
        if (sesion == null || local.cola().isEmpty()) { actualizarPendientes(); return }
        if (!candado.tryLock()) return
        sincronizando = true
        var subidos = 0
        try {
            for (op in local.cola()) {
                val clave = op.getString("clave")
                try {
                    when (op.getString("tipo")) {
                        "nota" -> api.anotar(op.getString("empresa_id"), op.getString("colegio_id"), op.getString("texto"),
                            if (op.isNull("lat")) null else op.getDouble("lat"), if (op.isNull("lng")) null else op.getDouble("lng"),
                            momento = op.getString("momento"))
                        "foto" -> {
                            val ruta = op.getString("ruta")
                            val datos = withContext(Dispatchers.IO) { imagenes.archivoLocal(ruta).takeIf { it.exists() }?.readBytes() }
                            if (datos != null) api.subirFoto(op.getString("empresa_id"), op.getString("colegio_id"), op.getString("trabajo"),
                                TipoFoto.de(op.getString("tipo_foto")), datos, ruta = ruta, momento = op.getString("momento"))
                        }
                        "cotizacion" -> {
                            val cot = Local.cotizacionDe(op.getJSONObject("cot"))
                            val idReal = local.real(cot.id)
                            val nueva = api.guardarCotizacion(op.getString("empresa_id"), cot.copy(id = if (Local.esLocal(idReal)) null else idReal))
                            if (Local.esLocal(cot.id)) local.mapear(cot.id!!, nueva)
                            runCatching { api.recordarPrecios(op.getString("empresa_id"), cot.items, precios) }
                        }
                        "gasto" -> {
                            val g = Local.gastoDe(op.getJSONObject("gasto"))
                            // Si el gasto quedó ligado a una cotización hecha sin internet, se usa su id real.
                            val cot = local.real(g.cotizacionId)?.takeUnless { Local.esLocal(it) }
                            // Uno nuevo hecho sin internet se crea; uno ya subido que se editó sin internet se actualiza.
                            api.guardarGasto(op.getString("empresa_id"), g.copy(id = g.id?.takeUnless { Local.esLocal(it) }, cotizacionId = cot))
                        }
                    }
                    local.quitar(clave); subidos++
                } catch (e: ErrorServidor) {
                    if (e.sinConexion) break
                    if (local.reintento(clave) >= 5) { local.quitar(clave); aviso = "No se pudo subir algo guardado sin internet: ${e.message}" }
                }
            }
        } finally {
            sincronizando = false
            candado.unlock()
            actualizarPendientes()
        }
        if (subidos > 0) {
            aviso = if (pendientes == 0) "Listo: se subió lo que guardaste sin internet." else "Se subieron $subidos; quedan $pendientes."
            recargarPantalla()
        } else if (avisar && pendientes > 0) aviso = "Todavía no hay internet. Se sube solo cuando vuelva."
    }

    /** Vuelve a bajar lo de la pantalla abierta (las ids locales pasan a ser las reales). */
    private fun recargarPantalla() {
        when (val p = pantalla) {
            is Pantalla.Cotizaciones -> cargarCotizaciones(p.colegio)
            is Pantalla.Informes, is Pantalla.FotosTrabajo -> cargarFotos(if (p is Pantalla.Informes) p.colegio else (p as Pantalla.FotosTrabajo).colegio)
            is Pantalla.Bitacora -> verDia(p.colegio, diaBitacora)
            is Pantalla.Gastos -> abrirGastos(p.colegio)
            else -> {}
        }
    }

    /** Normaliza como están en la base: "COLEGIO ... IED" en mayúsculas. */
    fun nombreOficial(t: String): String {
        var n = t.trim().uppercase().replace(Regex("\\s+"), " ")
        if (!n.startsWith("COLEGIO ")) n = "COLEGIO $n"
        if (!n.endsWith(" IED")) n = "$n IED"
        return n
    }

    fun guardarColegio(existente: Colegio?, nombre: String, nit: String, onListo: () -> Unit) {
        if (nombre.isBlank()) { aviso = "Escribe el nombre del colegio."; return }
        viewModelScope.launch {
            try {
                val c = api.guardarColegio(existente?.id, nombreOficial(nombre), nit.trim())
                colegios = (colegios.filterNot { it.id == c.id } + c).sortedBy { it.nombre }
                if (pantalla is Pantalla.EnColegio) pantalla = Pantalla.EnColegio(c)
                aviso = if (existente == null) "Colegio agregado." else "Colegio actualizado."
                onListo()
            } catch (e: ErrorServidor) { aviso = e.message }
        }
    }

    // ---------- Cotizaciones ----------

    fun abrirCotizaciones(c: Colegio) {
        pantalla = Pantalla.Cotizaciones(c)
        cargarCotizaciones(c)
    }

    private fun cargarCotizaciones(c: Colegio) {
        viewModelScope.launch {
            cargandoCotizaciones = true; error = null
            try {
                cotizaciones = conPendientes(c.id, conCopia("cot_${c.id}", { api.cotizaciones(c.id) }, Local::cotizacionJ, Local::cotizacionDe))
                precios = conCopia("precios", { api.precios() }, Local::precioJ, Local::precioDe)
            } catch (e: ErrorServidor) { error = e.message }
            finally { cargandoCotizaciones = false }
        }
    }

    /** Las cotizaciones guardadas sin internet aparecen en la lista aunque no se hayan subido. */
    private fun conPendientes(colegioId: String, lista: List<Cotizacion>): List<Cotizacion> {
        val sinSubir = pendientesDe("cotizacion").map { Local.cotizacionDe(it.getJSONObject("cot")) }.filter { it.colegioId == colegioId }
        return sinSubir + lista.filterNot { c -> sinSubir.any { it.id == c.id } }
    }

    fun estaSinSubir(id: String?) = id != null && local.cola().any { it.getString("clave") == "cot:$id" || it.getString("clave") == "nota:$id" || it.getString("clave") == "gasto:$id" }

    fun nuevaCotizacion(c: Colegio) {
        pantalla = Pantalla.EditarCotizacion(
            c, Cotizacion(null, c.id, LocalDate.now(), "", Cotizacion.INTRO, emptyList()),
        )
    }

    /** Copia de una cotización (mismos ítems, fecha de hoy), sin guardar, para el colegio escogido. */
    fun duplicarCotizacion(c: Cotizacion, destino: Colegio) {
        pantalla = Pantalla.EditarCotizacion(destino, c.copy(id = null, colegioId = destino.id, fecha = hoy()))
    }

    fun editarCotizacion(colegio: Colegio, c: Cotizacion) { pantalla = Pantalla.EditarCotizacion(colegio, c) }

    /** Guarda en el servidor; con [formato], además arma el Excel o el PDF para compartirlo. */
    fun guardarCotizacion(colegio: Colegio, c: Cotizacion, formato: Formato?) {
        val s = sesion ?: return
        if (c.titulo.isBlank()) { aviso = "Ponle un nombre al trabajo, por ejemplo \"Ornamentación Ágora\"."; return }
        if (c.items.isEmpty()) { aviso = "Agrega al menos un ítem."; return }
        if (c.items.any { it.valorUnitario <= 0 }) { aviso = "Hay ítems sin precio. Tócalos para ponerles el valor."; return }
        viewModelScope.launch {
            ocupado = true
            try {
                val idReal = local.real(c.id)
                val guardada = try {
                    val id = api.guardarCotizacion(s.empresa.id, c.copy(id = if (Local.esLocal(idReal)) null else idReal))
                    if (Local.esLocal(c.id)) { local.mapear(c.id!!, id); local.quitar("cot:${c.id}"); actualizarPendientes() }
                    c.copy(id = id)
                } catch (e: ErrorServidor) {
                    if (!e.sinConexion) throw e
                    // Sin señal: queda en el celular y se sube sola después.
                    val local1 = c.copy(id = c.id ?: Local.nuevaId())
                    local.encolar(JSONObject().put("clave", "cot:${local1.id}").put("tipo", "cotizacion")
                        .put("empresa_id", s.empresa.id).put("cot", Local.cotizacionJ(local1)))
                    actualizarPendientes()
                    aviso = "Sin internet: la cotización quedó guardada en el celular y se sube sola cuando vuelva la señal."
                    local1
                }
                if (!Local.esLocal(guardada.id)) runCatching { api.recordarPrecios(s.empresa.id, c.items, precios); precios = api.precios() }
                pantalla = Pantalla.EditarCotizacion(colegio, guardada)
                if (formato != null) {
                    val f = withContext(Dispatchers.IO) { crearCotizacion(s, colegio, guardada, formato) }
                    compartir = Compartir(listOf(f), if (formato == Formato.PDF) MIME_PDF else MIME_XLSX, "Enviar cotización")
                } else if (!Local.esLocal(guardada.id)) aviso = "Cotización guardada."
            } catch (e: ErrorServidor) {
                aviso = e.message
            } finally { ocupado = false }
        }
    }

    fun borrarCotizacion(colegio: Colegio, c: Cotizacion) {
        val id = c.id ?: return
        if (Local.esLocal(id)) { local.quitar("cot:$id"); actualizarPendientes(); cotizaciones = cotizaciones.filterNot { it.id == id }; return }
        viewModelScope.launch {
            try { api.borrarCotizacion(id); cotizaciones = cotizaciones.filterNot { it.id == id }; aviso = "Cotización borrada." }
            catch (e: ErrorServidor) { aviso = e.message }
        }
    }

    fun volverDeEditor(colegio: Colegio) {
        pantalla = Pantalla.Cotizaciones(colegio)
        cargarCotizaciones(colegio)
    }

    fun compartido() { compartir = null }
    fun avisoVisto() { aviso = null }
    fun avisar(m: String) { aviso = m }

    /** Carpeta vacía en el caché para dejar el archivo que se va a mandar. */
    private fun carpetaLimpia(nombre: String) = File(getApplication<Application>().cacheDir, nombre).apply {
        mkdirs(); listFiles()?.forEach { it.delete() }
    }

    private fun crearCotizacion(s: Sesion, colegio: Colegio, c: Cotizacion, formato: Formato): File {
        val carpeta = carpetaLimpia("cotizaciones")
        val corto = colegio.nombre.removePrefix("COLEGIO ").removeSuffix(" IED")
        val nombre = "COTIZACION ${c.titulo} ${corto} ${c.fecha}".uppercase()
            .replace(Regex("[^A-Z0-9ÁÉÍÓÚÑ .-]"), "").replace(Regex("\\s+"), " ").trim()
        return if (formato == Formato.PDF) File(carpeta, "$nombre.pdf").also { PdfDocumentos.cotizacion(it, s.empresa, colegio.nombre, c) }
        else File(carpeta, "$nombre.xlsx").also { XlsxCotizacion.escribir(it, s.empresa, colegio.nombre, c) }
    }

    // ---------- Fotos antes y después ----------

    fun abrirInformes(c: Colegio) {
        pantalla = Pantalla.Informes(c)
        cargarFotos(c)
    }

    fun abrirTrabajo(c: Colegio, trabajo: String) {
        pantalla = Pantalla.FotosTrabajo(c, trabajo.trim())
    }

    private fun cargarFotos(c: Colegio) {
        viewModelScope.launch {
            cargandoFotos = true; error = null
            try {
                val sinSubir = pendientesDe("foto").filter { it.getString("colegio_id") == c.id }.map {
                    Foto(it.getString("id"), c.id, it.getString("trabajo"), TipoFoto.de(it.getString("tipo_foto")), it.getString("ruta"), it.getString("momento"))
                }
                fotos = conCopia("fotos_${c.id}", { api.fotos(c.id) }, Local::fotoJ, Local::fotoDe) + sinSubir
                bajarFaltantes(fotos.filterNot { Local.esLocal(it.id) })
            } catch (e: ErrorServidor) { error = e.message }
            finally { cargandoFotos = false }
        }
    }

    /** Baja al celular las fotos que no estén (por ejemplo, si se tomaron en otro teléfono). */
    private suspend fun bajarFaltantes(lista: List<Foto>) {
        val faltan = lista.filterNot { imagenes.archivoLocal(it.ruta).exists() }
        // De a 4 a la vez: rápido sin ahogar el internet del celular.
        faltan.chunked(4).forEach { grupo ->
            coroutineScope {
                grupo.map { f ->
                    async {
                        try {
                            val datos = api.descargarFoto(f.ruta)
                            withContext(Dispatchers.IO) { imagenes.guardarLocal(f.ruta, datos) }
                        } catch (e: ErrorServidor) { /* se intenta otra vez la próxima */ }
                    }
                }.awaitAll()
            }
            versionMiniaturas++
        }
    }

    fun agregarFotos(colegio: Colegio, trabajo: String, tipo: TipoFoto, uris: List<Uri>) {
        val s = sesion ?: return
        if (uris.isEmpty()) return
        viewModelScope.launch {
            var fallas = 0
            var sinSenal = false
            uris.forEachIndexed { i, uri ->
                progresoFotos = if (sinSenal) "Guardando foto ${i + 1} de ${uris.size} en el celular…" else "Subiendo foto ${i + 1} de ${uris.size}…"
                try {
                    val marca = if (marcarFotos) Imagenes.Marca(colegio.nombre, trabajo) else null
                    val jpeg = withContext(Dispatchers.Default) { imagenes.prepararParaSubir(uri, marca) }
                    val ruta = api.rutaNuevaFoto(s.empresa.id, colegio.id)
                    withContext(Dispatchers.IO) { imagenes.guardarLocal(ruta, jpeg) }
                    val f = try {
                        if (sinSenal) throw ErrorServidor("sin señal", sinConexion = true)
                        api.subirFoto(s.empresa.id, colegio.id, trabajo, tipo, jpeg, ruta = ruta)
                    } catch (e: ErrorServidor) {
                        if (!e.sinConexion) throw e
                        // Sin señal: la foto queda en el celular y se sube sola después.
                        sinSenal = true
                        val id = Local.nuevaId()
                        val momento = java.time.OffsetDateTime.now(zona).toString()
                        local.encolar(JSONObject().put("clave", "foto:$id").put("tipo", "foto").put("id", id)
                            .put("empresa_id", s.empresa.id).put("colegio_id", colegio.id).put("trabajo", trabajo)
                            .put("tipo_foto", tipo.clave).put("ruta", ruta).put("momento", momento))
                        actualizarPendientes()
                        Foto(id, colegio.id, trabajo, tipo, ruta, momento)
                    }
                    fotos = fotos + f
                    versionMiniaturas++
                } catch (e: ErrorServidor) {
                    fallas++; aviso = e.message
                } catch (e: Exception) {
                    fallas++; aviso = "No se pudo leer una de las fotos."
                }
            }
            progresoFotos = null
            if (sinSenal) aviso = "Sin internet: las fotos quedaron en el celular y se suben solas cuando vuelva la señal."
            else if (fallas == 0) aviso = if (uris.size == 1) "Foto guardada." else "${uris.size} fotos guardadas."
        }
    }

    /** Escribir fecha, hora, colegio y trabajo sobre las fotos nuevas (se puede apagar). */
    var marcarFotos by mutableStateOf(prefs.getBoolean("marcar_fotos", true)); private set
    fun cambiarMarcarFotos(si: Boolean) { marcarFotos = si; prefs.edit().putBoolean("marcar_fotos", si).apply() }

    fun borrarFoto(f: Foto) {
        if (Local.esLocal(f.id)) {
            local.quitar("foto:${f.id}"); imagenes.olvidar(f.ruta); fotos = fotos.filterNot { it.id == f.id }; actualizarPendientes(); return
        }
        viewModelScope.launch {
            try {
                api.borrarFoto(f); imagenes.olvidar(f.ruta); fotos = fotos.filterNot { it.id == f.id }
            } catch (e: ErrorServidor) { aviso = e.message }
        }
    }

    /** Arma los Word de ANTES y DESPUÉS del trabajo (los que tengan fotos) y los deja para compartir. */
    fun sacarInformes(colegio: Colegio, trabajo: String) {
        val delTrabajo = fotos.filter { it.trabajo == trabajo }
        if (delTrabajo.isEmpty()) { aviso = "Primero agrega fotos."; return }
        viewModelScope.launch {
            ocupado = true
            try {
                bajarFaltantes(delTrabajo)
                val archivos = withContext(Dispatchers.IO) {
                    val carpeta = File(getApplication<Application>().cacheDir, "informes").apply { mkdirs() }
                    carpeta.listFiles()?.forEach { it.delete() }
                    TipoFoto.entries.mapNotNull { tipo ->
                        val lista = delTrabajo.filter { it.tipo == tipo }
                            .map { imagenes.archivoLocal(it.ruta) }.filter { it.exists() }
                        if (lista.isEmpty()) return@mapNotNull null
                        val docs = lista.map { f -> imagenes.tamano(f).let { (w, h) -> DocxFotos.FotoDoc(f, w, h) } }
                        val corto = colegio.nombre.removePrefix("COLEGIO ").removeSuffix(" IED")
                        val nombre = "FOTOS ${tipo.titulo} $corto ${trabajo}".uppercase()
                            .replace(Regex("[^A-Z0-9ÁÉÍÓÚÑ .-]"), "").replace(Regex("\\s+"), " ").trim()
                        File(carpeta, "$nombre.docx").also {
                            DocxFotos.escribir(it, colegio.nombre, trabajo, LocalDate.now().year, tipo.titulo, docs)
                        }
                    }
                }
                if (archivos.isEmpty()) aviso = "No se pudieron bajar las fotos. Revisa el internet."
                else compartir = Compartir(archivos, MIME_DOCX, "Enviar informe de fotos")
            } finally { ocupado = false }
        }
    }

    // ---------- Bitácora ----------

    var notas by mutableStateOf<List<NotaBitacora>>(emptyList()); private set
    var diaBitacora by mutableStateOf(hoy()); private set
    var cargandoNotas by mutableStateOf(false); private set
    var anotando by mutableStateOf(false); private set

    private fun hoy() = LocalDate.now(ZoneId.of("America/Bogota"))

    fun abrirBitacora(c: Colegio) {
        pantalla = Pantalla.Bitacora(c)
        verDia(c, hoy())
    }

    fun verDia(c: Colegio, dia: LocalDate) {
        if (dia.isAfter(hoy())) return
        diaBitacora = dia
        viewModelScope.launch {
            cargandoNotas = true; error = null
            try {
                val sinSubir = pendientesDe("nota").filter { it.getString("colegio_id") == c.id }.map {
                    NotaBitacora(it.getString("id"), c.id, java.time.OffsetDateTime.parse(it.getString("momento")), it.getString("texto"),
                        if (it.isNull("lat")) null else it.getDouble("lat"), if (it.isNull("lng")) null else it.getDouble("lng"))
                }.filter { it.momento.atZoneSameInstant(zona).toLocalDate() == dia }
                notas = (conCopia("bit_${c.id}_$dia", { api.bitacora(c.id, dia) }, Local::notaJ, Local::notaDe) + sinSubir).sortedBy { it.momento }
            } catch (e: ErrorServidor) { error = e.message; notas = emptyList() }
            finally { cargandoNotas = false }
        }
    }

    /** Guarda la nota con la hora del servidor y la ubicación del celular, si hay permiso. */
    fun anotar(c: Colegio, texto: String, onListo: () -> Unit) {
        val s = sesion ?: return
        if (texto.isBlank()) return
        viewModelScope.launch {
            anotando = true
            try {
                val lugar = Ubicacion.actual(getApplication())
                val n = try {
                    api.anotar(s.empresa.id, c.id, texto.trim(), lugar?.latitude, lugar?.longitude)
                } catch (e: ErrorServidor) {
                    if (!e.sinConexion) throw e
                    // Sin señal: queda con la hora y el lugar de este momento y se sube sola después.
                    val id = Local.nuevaId()
                    val momento = java.time.OffsetDateTime.now(zona)
                    local.encolar(JSONObject().put("clave", "nota:$id").put("tipo", "nota").put("id", id)
                        .put("empresa_id", s.empresa.id).put("colegio_id", c.id).put("texto", texto.trim())
                        .put("lat", lugar?.latitude ?: JSONObject.NULL).put("lng", lugar?.longitude ?: JSONObject.NULL)
                        .put("momento", momento.toString()))
                    actualizarPendientes()
                    aviso = "Sin internet: la nota quedó guardada en el celular y se sube sola cuando vuelva la señal."
                    NotaBitacora(id, c.id, momento, texto.trim(), lugar?.latitude, lugar?.longitude)
                }
                if (diaBitacora == hoy()) notas = notas + n
                if (lugar == null && !Local.esLocal(n.id)) aviso = "Nota guardada sin ubicación (activa el GPS para que quede dónde estabas)."
                onListo()
            } catch (e: ErrorServidor) { aviso = e.message }
            finally { anotando = false }
        }
    }

    /** Convierte notas de la bitácora en los ítems de una cotización nueva (sin precio: él lo pone). */
    fun pasarACotizacion(c: Colegio, elegidas: List<NotaBitacora>) {
        if (elegidas.isEmpty()) return
        viewModelScope.launch {
            if (precios.isEmpty()) runCatching { precios = conCopia("precios", { api.precios() }, Local::precioJ, Local::precioDe) }
            val items = elegidas.flatMap { Redactor.separar(it.texto) }.map { frase ->
                val p = Redactor.formal(frase)
                ItemCotizacion(p.cantidad, p.descripcion, 0.0)
            }
            pantalla = Pantalla.EditarCotizacion(
                c, Cotizacion(null, c.id, diaBitacora, "Trabajos ${XlsxCotizacion.fechaLarga(diaBitacora)}", Cotizacion.INTRO, items),
            )
        }
    }

    fun borrarNota(n: NotaBitacora) {
        if (Local.esLocal(n.id)) { local.quitar("nota:${n.id}"); notas = notas.filterNot { it.id == n.id }; actualizarPendientes(); return }
        viewModelScope.launch {
            try { api.borrarNota(n.id); notas = notas.filterNot { it.id == n.id } } catch (e: ErrorServidor) { aviso = e.message }
        }
    }

    // ---------- Cuentas de cobro ----------

    var cuentas by mutableStateOf<List<CuentaCobro>>(emptyList()); private set
    var cargandoCuentas by mutableStateOf(false); private set

    fun abrirCuentas(c: Colegio) {
        pantalla = Pantalla.Cuentas(c)
        viewModelScope.launch {
            cargandoCuentas = true; error = null
            try {
                cuentas = conCopia("cuentas_${c.id}", { api.cuentasCobro(c.id) }, Local::cuentaJ, Local::cuentaDe)
                // para llenar una cuenta desde una cotización
                cotizaciones = conCopia("cot_${c.id}", { api.cotizaciones(c.id) }, Local::cotizacionJ, Local::cotizacionDe)
            } catch (e: ErrorServidor) {
                error = if (e.message.orEmpty().contains("cuentas_cobro"))
                    "Falta crear la tabla de cuentas de cobro en el servidor (archivo 02_cuentas_cobro.sql)." else e.message
            } finally { cargandoCuentas = false }
        }
    }

    fun nuevaCuenta(c: Colegio) {
        viewModelScope.launch {
            val anio = hoy().year
            val numero = try { api.siguienteNumero(anio) ?: 1 } catch (e: ErrorServidor) {
                // El consecutivo solo lo sabe el servidor: sin internet se podría repetir un número.
                if (e.sinConexion) { aviso = "Para sacar una cuenta de cobro se necesita internet (el número tiene que ser el siguiente)."; return@launch }
                1
            }
            pantalla = Pantalla.EditarCuenta(c, CuentaCobro(null, c.id, numero, anio, hoy(), 0.0, "", null))
        }
    }

    fun editarCuenta(c: Colegio, cuenta: CuentaCobro) { pantalla = Pantalla.EditarCuenta(c, cuenta) }

    fun guardarCuenta(colegio: Colegio, c: CuentaCobro, formato: Formato?) {
        val s = sesion ?: return
        if (c.valor <= 0) { aviso = "Escribe el valor."; return }
        if (c.concepto.isBlank()) { aviso = "Escribe el concepto."; return }
        viewModelScope.launch {
            ocupado = true
            try {
                val guardada = api.guardarCuenta(s.empresa.id, c.copy(anio = c.fecha.year))
                pantalla = Pantalla.EditarCuenta(colegio, guardada)
                if (formato != null) {
                    val f = withContext(Dispatchers.IO) {
                        val carpeta = carpetaLimpia("cotizaciones")
                        val corto = colegio.nombre.removePrefix("COLEGIO ").removeSuffix(" IED")
                        val nombre = "CUENTA DE COBRO ${guardada.numeroTexto} ${corto.uppercase()}"
                        if (formato == Formato.PDF) File(carpeta, "$nombre.pdf").also {
                            PdfDocumentos.cuentaCobro(it, s.empresa, colegio.nombre, colegio.nit, guardada)
                        } else File(carpeta, "$nombre.xlsx").also {
                            XlsxCuentaCobro.escribir(it, s.empresa, colegio.nombre, colegio.nit, guardada)
                        }
                    }
                    compartir = Compartir(listOf(f), if (formato == Formato.PDF) MIME_PDF else MIME_XLSX, "Enviar cuenta de cobro")
                } else aviso = "Cuenta de cobro No. ${guardada.numeroTexto} guardada."
            } catch (e: ErrorServidor) { aviso = e.message }
            finally { ocupado = false }
        }
    }

    fun borrarCuenta(c: CuentaCobro) {
        val id = c.id ?: return
        viewModelScope.launch {
            try { api.borrarCuenta(id); cuentas = cuentas.filterNot { it.id == id } } catch (e: ErrorServidor) { aviso = e.message }
        }
    }

    // ---------- Gastos (opcional) ----------

    var gastos by mutableStateOf<List<Gasto>>(emptyList()); private set
    var cargandoGastos by mutableStateOf(false); private set

    fun abrirGastos(c: Colegio) {
        pantalla = Pantalla.Gastos(c)
        viewModelScope.launch {
            cargandoGastos = true; error = null
            try {
                // las cotizaciones, para poder decir de qué trabajo es cada gasto
                cotizaciones = conPendientes(c.id, conCopia("cot_${c.id}", { api.cotizaciones(c.id) }, Local::cotizacionJ, Local::cotizacionDe))
                val sinSubir = pendientesDe("gasto").map { Local.gastoDe(it.getJSONObject("gasto")) }.filter { it.colegioId == c.id }
                gastos = sinSubir + conCopia("gastos_${c.id}", { api.gastos(c.id) }, Local::gastoJ, Local::gastoDe)
            } catch (e: ErrorServidor) { error = e.message; gastos = emptyList() }
            finally { cargandoGastos = false }
        }
    }

    fun guardarGasto(colegio: Colegio, g: Gasto, onListo: () -> Unit) {
        val s = sesion ?: return
        if (g.descripcion.isBlank()) { aviso = "Escribe en qué se gastó."; return }
        if (g.valor <= 0) { aviso = "Escribe cuánto costó."; return }
        viewModelScope.launch {
            try {
                if (Local.esLocal(g.id)) throw ErrorServidor("local", sinConexion = true)  // sigue en la cola: se reemplaza
                val guardado = api.guardarGasto(s.empresa.id, g.copy(cotizacionId = local.real(g.cotizacionId)?.takeUnless { Local.esLocal(it) }))
                gastos = listOf(guardado) + gastos.filterNot { it.id == guardado.id }
                aviso = "Gasto guardado."
                onListo()
            } catch (e: ErrorServidor) {
                if (!e.sinConexion) { aviso = e.message; return@launch }
                // Sin señal: queda en el celular y se sube solo después.
                val local1 = g.copy(id = g.id ?: Local.nuevaId())
                local.encolar(JSONObject().put("clave", "gasto:${local1.id}").put("tipo", "gasto")
                    .put("empresa_id", s.empresa.id).put("gasto", Local.gastoJ(local1)))
                actualizarPendientes()
                gastos = listOf(local1) + gastos.filterNot { it.id == local1.id }
                aviso = "Sin internet: el gasto quedó en el celular y se sube solo cuando vuelva la señal."
                onListo()
            }
        }
    }

    fun borrarGasto(g: Gasto) {
        val id = g.id ?: return
        if (Local.esLocal(id)) { local.quitar("gasto:$id"); actualizarPendientes(); gastos = gastos.filterNot { it.id == id }; return }
        viewModelScope.launch {
            try { api.borrarGasto(id); gastos = gastos.filterNot { it.id == id } } catch (e: ErrorServidor) { aviso = e.message }
        }
    }

    // ---------- Excel del año (para el contador) ----------

    fun sacarAnio(anio: Int) {
        val s = sesion ?: return
        viewModelScope.launch {
            ocupado = true
            try {
                val datos = api.anio(anio)
                if (datos.cuentas.isEmpty() && datos.cotizaciones.isEmpty() && datos.gastos.isEmpty()) {
                    aviso = "No hay nada guardado en $anio."; return@launch
                }
                val f = withContext(Dispatchers.IO) {
                    File(carpetaLimpia("anio"), "J.C. MANTENIMIENTO $anio.xlsx").also {
                        XlsxAnio.escribir(it, s.empresa, anio, colegios, datos)
                    }
                }
                compartir = Compartir(listOf(f), MIME_XLSX, "Enviar el año $anio")
            } catch (e: ErrorServidor) {
                aviso = if (e.sinConexion) "Para sacar el año se necesita internet." else e.message
            } finally { ocupado = false }
        }
    }

    // ---------- Resumen ----------

    enum class Periodo(val titulo: String) { HOY("Hoy"), AYER("Ayer"), SEMANA("Esta semana"), MES("Este mes"), ANIO("Este año") }

    var periodo by mutableStateOf(Periodo.HOY); private set
    var colegioResumen by mutableStateOf<Colegio?>(null); private set
    var resumen by mutableStateOf<com.jcmantenimiento.app.data.Resumen?>(null); private set
    var cargandoResumen by mutableStateOf(false); private set

    fun abrirResumen() { pantalla = Pantalla.Resumen; cargarResumen() }
    fun elegirPeriodo(p: Periodo) { periodo = p; cargarResumen() }
    fun elegirColegioResumen(c: Colegio?) { colegioResumen = c; cargarResumen() }

    fun rango(p: Periodo = periodo): Pair<LocalDate, LocalDate> {
        val h = hoy()
        return when (p) {
            Periodo.HOY -> h to h
            Periodo.AYER -> h.minusDays(1) to h.minusDays(1)
            Periodo.SEMANA -> h.with(java.time.DayOfWeek.MONDAY) to h
            Periodo.MES -> h.withDayOfMonth(1) to h
            Periodo.ANIO -> h.withDayOfYear(1) to h
        }
    }

    private fun cargarResumen() {
        val (desde, hasta) = rango()
        val col = colegioResumen
        viewModelScope.launch {
            cargandoResumen = true; error = null
            try { resumen = api.resumen(desde, hasta, col?.id) } catch (e: ErrorServidor) { error = e.message }
            finally { cargandoResumen = false }
        }
    }

    // ---------- Tutorial ----------

    /** Tema en el que se abre la guía y pantalla a la que se vuelve al cerrarla. */
    var temaGuia by mutableStateOf<String?>(null); private set
    private var antesDeGuia: Pantalla? = null

    fun verTutorial(tema: String? = null) {
        antesDeGuia = pantalla.takeIf { it != Pantalla.Tutorial && it != Pantalla.Inicio && it != Pantalla.Cargando }
        temaGuia = tema
        pantalla = Pantalla.Tutorial
    }
    fun terminarTutorial() {
        prefs.edit().putBoolean("tutorial_visto", true).apply()
        pantalla = antesDeGuia ?: Pantalla.Inicio
        antesDeGuia = null; temaGuia = null
    }

    private suspend fun abrir(s: Sesion) {
        sesion = s
        // La primera vez en este celular sale la guía de bienvenida.
        pantalla = if (prefs.getBoolean("tutorial_visto", false)) Pantalla.Inicio else Pantalla.Tutorial
        try { colegios = conCopia("colegios", { api.colegios() }, Local::colegioJ, Local::colegioDe) } catch (e: ErrorServidor) { error = e.message }
        sincronizar()
    }
}
