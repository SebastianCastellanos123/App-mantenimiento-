package com.jcmantenimiento.app.bitacora

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.jcmantenimiento.app.MainActivity
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** Aviso a las 5 p. m. (lunes a sábado) para anotar en la bitácora lo que se hizo. */
object Recordatorio {
    private const val CANAL = "bitacora"
    private const val TRABAJO = "recordatorio_bitacora"
    private val zona = ZoneId.of("America/Bogota")
    private val hora = LocalTime.of(17, 0)

    fun programar(c: Context) {
        val ahora = LocalDateTime.now(zona)
        var siguiente = ahora.toLocalDate().atTime(hora)
        if (!siguiente.isAfter(ahora)) siguiente = siguiente.plusDays(1)
        val espera = Duration.between(ahora, siguiente).toMinutes()
        val pedido = PeriodicWorkRequestBuilder<Aviso>(24, TimeUnit.HOURS)
            .setInitialDelay(espera, TimeUnit.MINUTES)
            .build()
        // UPDATE: si ya estaba programado, lo deja a las 5 p. m. sin duplicarlo.
        WorkManager.getInstance(c).enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.UPDATE, pedido)
    }

    fun mostrar(c: Context) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(c, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CANAL, "Recordatorio de la bitácora", NotificationManager.IMPORTANCE_DEFAULT))
        val abrir = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, CANAL)
            .setSmallIcon(com.jcmantenimiento.app.R.drawable.ic_notificacion)
            .setColor(0xFFE8772E.toInt())
            .setContentTitle("¿Qué hiciste hoy?")
            .setContentText("Anótalo en la bitácora del colegio antes de que se te olvide.")
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .build()
        nm.notify(1, n)
    }

    class Aviso(c: Context, p: WorkerParameters) : Worker(c, p) {
        override fun doWork(): Result {
            if (LocalDateTime.now(zona).dayOfWeek != DayOfWeek.SUNDAY) mostrar(applicationContext)
            return Result.success()
        }
    }
}
