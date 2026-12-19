package com.joseflores.reloj

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.time.LocalDateTime
import java.time.ZoneId

/** Programa y cancela el próximo anuncio. */
object Alarmas {

    const val ACCION = "com.joseflores.reloj.ANUNCIAR"

    fun programar(contexto: Context, ajustes: Ajustes) {
        val gestor = contexto.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pendiente = pendiente(contexto)
        gestor.cancel(pendiente)
        if (!ajustes.anuncios) return

        val ahora = LocalDateTime.now()
        val proximo = ProximoAnuncio.calcular(
            ahora,
            ajustes.intervalo,
            ajustes.silencioActivo,
            ajustes.silencioDesde,
            ajustes.silencioHasta
        )
        val cuando = proximo.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        try {
            val puedeExactas = Build.VERSION.SDK_INT < 31 || gestor.canScheduleExactAlarms()
            if (puedeExactas) {
                gestor.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pendiente)
            } else {
                // Sin permiso de alarmas exactas el sistema igual avisa, solo que
                // puede llegar tarde. Mejor eso que nada, y el aviso en pantalla
                // le dice al usuario qué arreglar.
                gestor.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pendiente)
            }
        } catch (e: SecurityException) {
            runCatching { gestor.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pendiente) }
        }
    }

    fun cancelar(contexto: Context) {
        val gestor = contexto.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        gestor.cancel(pendiente(contexto))
    }

    private fun pendiente(contexto: Context): PendingIntent {
        val intencion = Intent(contexto, ReceptorAnuncio::class.java).setAction(ACCION)
        return PendingIntent.getBroadcast(
            contexto,
            1,
            intencion,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
