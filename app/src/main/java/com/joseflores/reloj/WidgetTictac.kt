package com.joseflores.reloj

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

/**
 * El widget de la pantalla de inicio.
 *
 * La hora la dibuja un TextClock, que se actualiza solo cada minuto: el widget
 * no gasta batería despertando la app. Tocar el widget abre la app; desde ahí
 * no se habla, para que nadie suelte la hora sin querer.
 */
class WidgetTictac : AppWidgetProvider() {

    override fun onUpdate(contexto: Context, gestor: AppWidgetManager, ids: IntArray) {
        for (id in ids) {
            val vistas = RemoteViews(contexto.packageName, R.layout.widget_hora)
            val abrir = Intent(contexto, MainActivity::class.java)
            val pendiente = PendingIntent.getActivity(
                contexto,
                0,
                abrir,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            vistas.setOnClickPendingIntent(R.id.widget_raiz, pendiente)
            gestor.updateAppWidget(id, vistas)
        }
    }
}
