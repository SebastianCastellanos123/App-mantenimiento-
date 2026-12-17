package com.jcmantenimiento.app

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.jcmantenimiento.app.bitacora.Recordatorio
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.content.FileProvider
import com.jcmantenimiento.app.ui.BitacoraScreen
import com.jcmantenimiento.app.ui.ResumenScreen
import com.jcmantenimiento.app.ui.ColegioScreen
import com.jcmantenimiento.app.ui.CuentasScreen
import com.jcmantenimiento.app.ui.EditorCuentaScreen
import com.jcmantenimiento.app.ui.CotizacionesScreen
import com.jcmantenimiento.app.ui.EditorCotizacionScreen
import com.jcmantenimiento.app.ui.FotosTrabajoScreen
import com.jcmantenimiento.app.ui.GastosScreen
import com.jcmantenimiento.app.ui.InformesScreen
import com.jcmantenimiento.app.ui.InicioScreen
import com.jcmantenimiento.app.ui.LoginScreen
import com.jcmantenimiento.app.ui.TemaJCM
import com.jcmantenimiento.app.ui.TutorialScreen
import com.jcmantenimiento.app.ui.LocalAyuda
import com.jcmantenimiento.app.ui.temaTutorial
import androidx.compose.runtime.CompositionLocalProvider
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Recordatorio.programar(this)
        setContent {
                // Al llegar al inicio la primera vez, pedir permiso para el recordatorio de las 5 p. m.
                val permisoAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
                LaunchedEffect(vm.pantalla) {
                    val prefs = getSharedPreferences("app", MODE_PRIVATE)
                    if (vm.pantalla == Pantalla.Inicio && Build.VERSION.SDK_INT >= 33 && !prefs.getBoolean("pidio_avisos", false)) {
                        prefs.edit().putBoolean("pidio_avisos", true).apply()
                        permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            TemaJCM { CompositionLocalProvider(LocalAyuda provides { tema: String -> vm.verTutorial(tema) }) {
                LaunchedEffect(vm.aviso) {
                    vm.aviso?.let { Toast.makeText(this@MainActivity, it, Toast.LENGTH_LONG).show(); vm.avisoVisto() }
                }
                LaunchedEffect(vm.compartir) {
                    vm.compartir?.let { compartirArchivos(it); vm.compartido() }
                }
                when (val p = vm.pantalla) {
                    Pantalla.Cargando -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                    Pantalla.Entrar -> LoginScreen(
                        ocupado = vm.ocupado,
                        error = vm.error,
                        servidorConfigurado = vm.servidorConfigurado,
                        onEntrar = vm::entrar,
                    )
                    Pantalla.Inicio -> InicioScreen(
                        sesion = vm.sesion!!,
                        colegios = vm.colegios,
                        error = vm.error,
                        onColegio = vm::abrirColegio,
                        onRecargar = vm::recargarColegios,
                        onSalir = vm::salir,
                        onResumen = vm::abrirResumen,
                        onTutorial = { vm.verTutorial() },
                        onAgregarColegio = { n, nit, listo -> vm.guardarColegio(null, n, nit, listo) },
                        pendientes = vm.pendientes,
                        sincronizando = vm.sincronizando,
                        onSincronizar = vm::sincronizarAhora,
                    )
                    Pantalla.Tutorial -> TutorialScreen(inicio = temaTutorial(vm.temaGuia), onTerminar = vm::terminarTutorial)
                    Pantalla.Resumen -> {
                        BackHandler { vm.irAInicio() }
                        ResumenScreen(
                            periodo = vm.periodo,
                            rango = vm.rango(),
                            colegios = vm.colegios,
                            colegio = vm.colegioResumen,
                            resumen = vm.resumen,
                            cargando = vm.cargandoResumen,
                            error = vm.error,
                            onPeriodo = vm::elegirPeriodo,
                            onColegio = vm::elegirColegioResumen,
                            ocupado = vm.ocupado,
                            onSacarAnio = vm::sacarAnio,
                            onVolver = vm::irAInicio,
                        )
                    }
                    is Pantalla.EnColegio -> {
                        BackHandler { vm.irAInicio() }
                        ColegioScreen(
                            sesion = vm.sesion!!, colegio = p.colegio,
                            onCotizaciones = { vm.abrirCotizaciones(p.colegio) },
                            onFotos = { vm.abrirInformes(p.colegio) },
                            onBitacora = { vm.abrirBitacora(p.colegio) },
                            onCuentas = { vm.abrirCuentas(p.colegio) },
                            onGastos = { vm.abrirGastos(p.colegio) },
                            onEditar = { n, nit, listo -> vm.guardarColegio(p.colegio, n, nit, listo) },
                            onVolver = vm::irAInicio,
                        )
                    }
                    is Pantalla.Cotizaciones -> {
                        BackHandler { vm.abrirColegio(p.colegio) }
                        CotizacionesScreen(
                            colegio = p.colegio,
                            cotizaciones = vm.cotizaciones,
                            cargando = vm.cargandoCotizaciones,
                            error = vm.error,
                            onNueva = { vm.nuevaCotizacion(p.colegio) },
                            onAbrir = { vm.editarCotizacion(p.colegio, it) },
                            onBorrar = { vm.borrarCotizacion(p.colegio, it) },
                            colegios = vm.colegios,
                            onDuplicar = vm::duplicarCotizacion,
                            onVolver = { vm.abrirColegio(p.colegio) },
                        )
                    }
                    is Pantalla.Informes -> {
                        BackHandler { vm.abrirColegio(p.colegio) }
                        InformesScreen(
                            colegio = p.colegio,
                            fotos = vm.fotos,
                            cargando = vm.cargandoFotos,
                            error = vm.error,
                            miniatura = vm.imagenes::miniatura,
                            versionMiniaturas = vm.versionMiniaturas,
                            onTrabajo = { vm.abrirTrabajo(p.colegio, it) },
                            onVolver = { vm.abrirColegio(p.colegio) },
                        )
                    }
                    is Pantalla.FotosTrabajo -> {
                        BackHandler { vm.abrirInformes(p.colegio) }
                        FotosTrabajoScreen(
                            colegio = p.colegio,
                            trabajo = p.trabajo,
                            fotos = vm.fotos,
                            progreso = vm.progresoFotos,
                            ocupado = vm.ocupado,
                            miniatura = vm.imagenes::miniatura,
                            versionMiniaturas = vm.versionMiniaturas,
                            nuevaUriCamara = ::nuevaUriCamara,
                            onAgregar = { tipo, uris -> vm.agregarFotos(p.colegio, p.trabajo, tipo, uris) },
                            onBorrar = vm::borrarFoto,
                            onSacarWord = { vm.sacarInformes(p.colegio, p.trabajo) },
                            marcar = vm.marcarFotos,
                            onMarcar = vm::cambiarMarcarFotos,
                            onVolver = { vm.abrirInformes(p.colegio) },
                        )
                    }
                    is Pantalla.Bitacora -> {
                        BackHandler { vm.abrirColegio(p.colegio) }
                        BitacoraScreen(
                            colegio = p.colegio,
                            dia = vm.diaBitacora,
                            notas = vm.notas,
                            cargando = vm.cargandoNotas,
                            anotando = vm.anotando,
                            error = vm.error,
                            onDia = { vm.verDia(p.colegio, it) },
                            onAnotar = { t, listo -> vm.anotar(p.colegio, t, listo) },
                            onBorrar = vm::borrarNota,
                            onPasarACotizacion = { vm.pasarACotizacion(p.colegio, it) },
                            onAviso = vm::avisar,
                            onVolver = { vm.abrirColegio(p.colegio) },
                        )
                    }
                    is Pantalla.Cuentas -> {
                        BackHandler { vm.abrirColegio(p.colegio) }
                        CuentasScreen(
                            colegio = p.colegio,
                            cuentas = vm.cuentas,
                            cargando = vm.cargandoCuentas,
                            error = vm.error,
                            onNueva = { vm.nuevaCuenta(p.colegio) },
                            onAbrir = { vm.editarCuenta(p.colegio, it) },
                            onBorrar = vm::borrarCuenta,
                            onVolver = { vm.abrirColegio(p.colegio) },
                        )
                    }
                    is Pantalla.EditarCuenta -> EditorCuentaScreen(
                        colegio = p.colegio,
                        inicial = p.cuenta,
                        cotizaciones = vm.cotizaciones,
                        ocupado = vm.ocupado,
                        onGuardar = { c, formato -> vm.guardarCuenta(p.colegio, c, formato) },
                        onVolver = { vm.abrirCuentas(p.colegio) },
                    )
                    is Pantalla.Gastos -> {
                        BackHandler { vm.abrirColegio(p.colegio) }
                        GastosScreen(
                            colegio = p.colegio,
                            gastos = vm.gastos,
                            cotizaciones = vm.cotizaciones,
                            cargando = vm.cargandoGastos,
                            error = vm.error,
                            sinSubir = vm::estaSinSubir,
                            onGuardar = { g, listo -> vm.guardarGasto(p.colegio, g, listo) },
                            onBorrar = vm::borrarGasto,
                            onVolver = { vm.abrirColegio(p.colegio) },
                        )
                    }
                    is Pantalla.EditarCotizacion -> EditorCotizacionScreen(
                        colegio = p.colegio,
                        inicial = p.cotizacion,
                        precios = vm.precios,
                        ocupado = vm.ocupado,
                        onGuardar = { c, formato -> vm.guardarCotizacion(p.colegio, c, formato) },
                        onVolver = { vm.volverDeEditor(p.colegio) },
                    )
                }
            } }
        }
    }

    /** Abre el menú de Android para mandar los archivos por WhatsApp, correo, Drive... */
    private fun compartirArchivos(c: Compartir) {
        val uris = ArrayList(c.archivos.map { FileProvider.getUriForFile(this, "$packageName.archivos", it) })
        val enviar = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        enviar.apply {
            type = c.mime
            putExtra(Intent.EXTRA_SUBJECT, c.archivos.first().nameWithoutExtension)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(enviar, c.titulo))
    }

    /** Archivo temporal donde la cámara deja la foto antes de subirla. */
    private fun nuevaUriCamara(): Uri {
        val carpeta = File(cacheDir, "camara").apply { mkdirs() }
        carpeta.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 86_400_000 }?.forEach { it.delete() }
        val f = File(carpeta, "foto_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(this, "$packageName.archivos", f)
    }
}
