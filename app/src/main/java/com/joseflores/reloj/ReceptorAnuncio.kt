package com.joseflores.reloj

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Le avisa el sistema cuando toca anunciar la hora. */
class ReceptorAnuncio : BroadcastReceiver() {

    override fun onReceive(contexto: Context, intencion: Intent?) {
        val pendiente = goAsync()
        var cerrado = false

        fun cerrar() {
            if (cerrado) return
            cerrado = true
            runCatching { pendiente.finish() }
        }

        try {
            val ajustes = AlmacenAjustes(contexto).leer()
            if (!ajustes.anuncios) {
                cerrar()
                return
            }
            // Primero el siguiente, para que un anuncio que falle no corte la cadena.
            Alarmas.programar(contexto, ajustes)
            Anunciador.anunciar(contexto, ajustes) { cerrar() }
        } catch (e: Exception) {
            cerrar()
        }
    }
}
