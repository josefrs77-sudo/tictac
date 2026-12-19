package com.joseflores.reloj

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Después de reiniciar el teléfono, después de una actualización y cuando el
 * usuario cambia la hora, el sistema borra las alarmas. Aquí se vuelven a poner.
 */
class ReceptorArranque : BroadcastReceiver() {

    override fun onReceive(contexto: Context, intencion: Intent?) {
        val ajustes = AlmacenAjustes(contexto).leer()
        if (ajustes.anuncios) {
            Alarmas.programar(contexto, ajustes)
        } else {
            Alarmas.cancelar(contexto)
        }
    }
}
