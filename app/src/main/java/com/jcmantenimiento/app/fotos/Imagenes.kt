package com.jcmantenimiento.app.fotos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/**
 * Fotos en el celular: comprimir antes de subir y guardar una copia local para
 * no bajarlas cada vez. Una foto de celular (3-5 MB) queda en ~300-500 KB.
 */
class Imagenes(private val context: Context) {
    private val carpeta = File(context.filesDir, "fotos").apply { mkdirs() }
    private val miniaturas = LruCache<String, ImageBitmap>(80)

    fun archivoLocal(ruta: String) = File(carpeta, ruta.replace('/', '_'))

    /** Lee la foto (cámara o galería), la endereza, la reduce a 1600 px y la pasa a JPEG. */
    fun prepararParaSubir(uri: Uri, ladoMax: Int = 1600, calidad: Int = 80): ByteArray {
        val cr = context.contentResolver
        val limites = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, limites) }
        var muestra = 1
        while (max(limites.outWidth, limites.outHeight) / (muestra * 2) >= ladoMax) muestra *= 2
        val bmp = cr.openInputStream(uri).use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = muestra })
        } ?: throw IllegalArgumentException("No se pudo leer la foto")

        val giro = runCatching {
            cr.openInputStream(uri).use { ExifInterface(it!!) }
                .getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val grados = when (giro) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        val escala = ladoMax.toFloat() / max(bmp.width, bmp.height)
        val m = Matrix().apply {
            if (escala < 1f) postScale(escala, escala)
            if (grados != 0f) postRotate(grados)
        }
        val final = if (m.isIdentity) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        return ByteArrayOutputStream().use { out ->
            final.compress(Bitmap.CompressFormat.JPEG, calidad, out)
            out.toByteArray()
        }
    }

    fun guardarLocal(ruta: String, jpeg: ByteArray) = archivoLocal(ruta).writeBytes(jpeg)

    /** Miniatura para la cuadrícula; null si la foto aún no está en el celular. */
    fun miniatura(ruta: String, lado: Int = 360): ImageBitmap? {
        miniaturas.get(ruta)?.let { return it }
        val f = archivoLocal(ruta)
        if (!f.exists()) return null
        val lim = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, lim)
        var muestra = 1
        while (max(lim.outWidth, lim.outHeight) / (muestra * 2) >= lado) muestra *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = muestra }) ?: return null
        return bmp.asImageBitmap().also { miniaturas.put(ruta, it) }
    }

    /** Ancho y alto en píxeles de una foto ya guardada. */
    fun tamano(f: File): Pair<Int, Int> {
        val lim = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, lim)
        return lim.outWidth to lim.outHeight
    }

    fun olvidar(ruta: String) {
        miniaturas.remove(ruta); archivoLocal(ruta).delete()
    }
}
