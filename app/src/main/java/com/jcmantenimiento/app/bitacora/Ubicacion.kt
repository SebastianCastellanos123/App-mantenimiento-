package com.jcmantenimiento.app.bitacora

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Ubicación actual con el GPS del celular, sin servicios de Google.
 * Si no hay permiso o no se consigue en 15 s, devuelve la última conocida (o null).
 */
object Ubicacion {
    fun hayPermiso(c: Context) =
        ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun actual(c: Context): Location? {
        if (!hayPermiso(c)) return null
        val lm = c.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val proveedores = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { lm.isProviderEnabled(it) }
        val ultima = proveedores.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
        // Una ubicación de hace menos de 2 minutos sirve igual.
        if (ultima != null && System.currentTimeMillis() - ultima.time < 120_000) return ultima
        val proveedor = proveedores.firstOrNull() ?: return ultima
        val nueva = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine<Location?> { cont ->
                if (Build.VERSION.SDK_INT >= 30) {
                    val cancelar = CancellationSignal()
                    cont.invokeOnCancellation { cancelar.cancel() }
                    lm.getCurrentLocation(proveedor, cancelar, c.mainExecutor) { cont.resume(it) }
                } else {
                    @Suppress("DEPRECATION")
                    lm.requestSingleUpdate(proveedor, { cont.resume(it) }, c.mainLooper)
                }
            }
        }
        return nueva ?: ultima
    }
}
