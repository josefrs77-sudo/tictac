package com.joseflores.reloj

import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Cuando toca el proximo anuncio.
 *
 * Los anuncios caen en una rejilla fija desde la medianoche: cada 15 minutos
 * son las :00, :15, :30 y :45. Asi el reloj siempre anuncia en punto, y no se
 * va corriendo con cada reinicio del telefono.
 *
 * Es logica pura, sin Android, para poder probarla en el ordenador.
 */
object ProximoAnuncio {

    /** Proximo anuncio estrictamente despues de [ahora]. */
    fun calcular(
        ahora: LocalDateTime,
        intervaloMinutos: Int,
        silencioActivo: Boolean,
        silencioDesde: LocalTime,
        silencioHasta: LocalTime
    ): LocalDateTime {
        require(intervaloMinutos in 1..1440) { "intervalo fuera de rango: $intervaloMinutos" }
        var candidato = siguienteEnLaRejilla(ahora, intervaloMinutos)
        if (!silencioActivo || silencioDesde == silencioHasta) return candidato

        var vueltas = 0
        while (enSilencio(candidato.toLocalTime(), silencioDesde, silencioHasta) && vueltas < 1000) {
            val base = if (candidato.toLocalTime() < silencioHasta) {
                candidato.toLocalDate().atTime(silencioHasta)
            } else {
                candidato.toLocalDate().plusDays(1).atTime(silencioHasta)
            }
            candidato = primerPuntoEnLaRejilla(base, intervaloMinutos)
            vueltas++
        }
        return candidato
    }

    /** Si la hora cae dentro del silencio. El silencio puede cruzar la medianoche. */
    fun enSilencio(t: LocalTime, desde: LocalTime, hasta: LocalTime): Boolean {
        if (desde == hasta) return false
        return if (desde < hasta) {
            t >= desde && t < hasta
        } else {
            t >= desde || t < hasta
        }
    }

    /** El primer punto de la rejilla estrictamente despues de [desde]. */
    fun siguienteEnLaRejilla(desde: LocalDateTime, intervaloMinutos: Int): LocalDateTime {
        val minutoDelDia = desde.hour * 60 + desde.minute
        val resto = minutoDelDia % intervaloMinutos
        val falta = if (resto == 0) intervaloMinutos else intervaloMinutos - resto
        return desde.withSecond(0).withNano(0).plusMinutes(falta.toLong())
    }

    /** El primer punto de la rejilla en [base] o despues. */
    private fun primerPuntoEnLaRejilla(base: LocalDateTime, intervaloMinutos: Int): LocalDateTime {
        val minutoDelDia = base.hour * 60 + base.minute
        val resto = minutoDelDia % intervaloMinutos
        val limpio = base.withSecond(0).withNano(0)
        return if (resto == 0) limpio else limpio.plusMinutes((intervaloMinutos - resto).toLong())
    }
}
