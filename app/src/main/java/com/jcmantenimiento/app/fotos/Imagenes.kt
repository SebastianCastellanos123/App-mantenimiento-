package com.jcmantenimiento.app.fotos

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max

private val FMT_MARCA = DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a", Locale.forLanguageTag("es-CO"))

/**
 * Fotos en el celular: comprimir antes de subir y guardar una copia local para
 * no bajarlas cada vez. Una foto de celular (3-5 MB) queda en ~300-500 KB.
 */
class Imagenes(private val context: Context) {
    private val carpeta = File(context.filesDir, "fotos").apply { mkdirs() }
    private val miniaturas = LruCache<String, ImageBitmap>(80)

    fun archivoLocal(ruta: String) = File(carpeta, ruta.replace('/', '_'))

    /** Lo que se escribe sobre la foto como evidencia: colegio y trabajo (la fecha y hora salen de la foto). */
    data class Marca(val colegio: String, val trabajo: String)

    /**
     * Lee la foto (cámara o galería), la endereza, la reduce a 1600 px y la pasa a JPEG.
     * Con [marca], le escribe abajo la fecha y hora en que se tomó, el colegio y el trabajo.
     */
    fun prepararParaSubir(uri: Uri, marca: Marca? = null, ladoMax: Int = 1600, calidad: Int = 80): ByteArray {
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
        var final = if (m.isIdentity) bmp else Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        if (marca != null) {
            if (!final.isMutable) final = final.copy(Bitmap.Config.ARGB_8888, true)
            val tomada = runCatching { cr.openInputStream(uri).use { ExifInterface(it!!) }.let(::fechaDeExif) }.getOrNull()
                ?: LocalDateTime.now(ZoneId.of("America/Bogota"))
            dibujarMarca(final, listOf(FMT_MARCA.format(tomada), marca.colegio, marca.trabajo).filter { it.isNotBlank() })
        }
        return ByteArrayOutputStream().use { out ->
            final.compress(Bitmap.CompressFormat.JPEG, calidad, out)
            out.toByteArray()
        }
    }

    /** Fecha en que se tomó la foto según la cámara (las de galería conservan la suya). */
    private fun fechaDeExif(e: ExifInterface): LocalDateTime? {
        val t = e.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: e.getAttribute(ExifInterface.TAG_DATETIME) ?: return null
        return runCatching { LocalDateTime.parse(t.trim(), DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")) }.getOrNull()
    }

    /** Franja oscura abajo a la izquierda con letra blanca, del tamaño justo para leerse en el Word. */
    private fun dibujarMarca(b: Bitmap, lineas: List<String>) {
        val c = Canvas(b)
        val tam = max(b.width, b.height) / 38f
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = tam; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(tam / 8, 0f, 0f, Color.BLACK)
        }
        val margen = tam * 0.6f
        val maxAncho = b.width - margen * 4
        // Si una línea no cabe, se corta con "…".
        val textos = lineas.map { l ->
            var t = l
            while (t.length > 4 && p.measureText(t) > maxAncho) t = t.dropLast(2)
            if (t != l) "$t…" else t
        }
        val alto = textos.size * tam * 1.25f + margen * 1.4f
        val ancho = textos.maxOf { p.measureText(it) } + margen * 2
        val fondo = Paint().apply { color = Color.argb(140, 0, 0, 0) }
        c.drawRoundRect(RectF(margen, b.height - margen - alto, margen + ancho, b.height - margen), tam / 2, tam / 2, fondo)
        textos.forEachIndexed { i, t ->
            c.drawText(t, margen * 2, b.height - margen - alto + margen * 0.7f + tam * (i + 1) * 1.25f - tam * 0.25f, p)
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
