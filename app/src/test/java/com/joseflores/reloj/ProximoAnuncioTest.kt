package com.joseflores.reloj

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.LocalTime

class ProximoAnuncioTest {

    private val veintidos = LocalTime.of(22, 0)
    private val siete = LocalTime.of(7, 0)

    private fun en(hora: Int, minuto: Int): LocalDateTime =
        LocalDateTime.of(2026, 12, 19, hora, minuto)

    @Test
    fun cae_en_la_rejilla_de_cuartos() {
        assertEquals(en(12, 15), ProximoAnuncio.calcular(en(12, 7), 15, false, veintidos, siete))
        assertEquals(en(12, 30), ProximoAnuncio.calcular(en(12, 15), 15, false, veintidos, siete))
        assertEquals(en(13, 0), ProximoAnuncio.calcular(en(12, 59), 15, false, veintidos, siete))
    }

    @Test
    fun con_intervalo_de_una_hora_anuncia_en_punto() {
        assertEquals(en(13, 0), ProximoAnuncio.calcular(en(12, 30), 60, false, veintidos, siete))
        assertEquals(en(13, 0), ProximoAnuncio.calcular(en(12, 1), 60, false, veintidos, siete))
    }

    @Test
    fun el_silencio_manda_el_anuncio_a_la_mañana() {
        assertEquals(en(21, 45), ProximoAnuncio.calcular(en(21, 31), 15, true, veintidos, siete))
        assertEquals(
            LocalDateTime.of(2026, 12, 20, 7, 0),
            ProximoAnuncio.calcular(en(21, 50), 15, true, veintidos, siete)
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 19, 7, 0),
            ProximoAnuncio.calcular(en(2, 30), 15, true, veintidos, siete)
        )
        assertEquals(
            LocalDateTime.of(2026, 12, 19, 7, 0),
            ProximoAnuncio.calcular(en(6, 45), 15, true, veintidos, siete)
        )
    }

    @Test
    fun sin_silencio_anuncia_de_noche() {
        assertEquals(en(22, 0), ProximoAnuncio.calcular(en(21, 50), 15, false, veintidos, siete))
    }

    @Test
    fun el_silencio_puede_ser_de_dia() {
        val desde = LocalTime.of(13, 0)
        val hasta = LocalTime.of(15, 0)
        assertEquals(en(15, 0), ProximoAnuncio.calcular(en(12, 50), 30, true, desde, hasta))
        assertEquals(en(15, 0), ProximoAnuncio.calcular(en(14, 10), 30, true, desde, hasta))
    }

    @Test
    fun el_silencio_de_horas_iguales_no_es_silencio() {
        assertEquals(en(22, 0), ProximoAnuncio.calcular(en(21, 50), 15, true, veintidos, veintidos))
    }

    @Test
    fun la_rejilla_sigue_despues_de_medianoche() {
        assertEquals(
            LocalDateTime.of(2026, 12, 20, 0, 0),
            ProximoAnuncio.calcular(en(23, 50), 15, false, veintidos, siete)
        )
    }
}
