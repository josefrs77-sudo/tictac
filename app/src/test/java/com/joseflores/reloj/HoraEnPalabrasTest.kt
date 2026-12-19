package com.joseflores.reloj

import org.junit.Assert.assertEquals
import org.junit.Test

class HoraEnPalabrasTest {

    @Test
    fun las_horas_en_punto() {
        assertEquals("doce en punto de la madrugada", HoraEnPalabras.tiempo(0, 0))
        assertEquals("una en punto de la madrugada", HoraEnPalabras.tiempo(1, 0))
        assertEquals("doce en punto de la mañana", HoraEnPalabras.tiempo(6, 0))
        assertEquals("doce en punto de la tarde", HoraEnPalabras.tiempo(12, 0))
        assertEquals("ocho en punto de la noche", HoraEnPalabras.tiempo(20, 0))
        assertEquals("once en punto de la noche", HoraEnPalabras.tiempo(23, 0))
    }

    @Test
    fun los_cuartos_y_la_media() {
        assertEquals("tres y cuarto de la tarde", HoraEnPalabras.tiempo(15, 15))
        assertEquals("tres y media de la tarde", HoraEnPalabras.tiempo(15, 30))
        assertEquals("tres y cuarenta y cinco de la tarde", HoraEnPalabras.tiempo(15, 45))
    }

    @Test
    fun los_minutos_en_palabras() {
        assertEquals("cero", HoraEnPalabras.numero(0))
        assertEquals("quince", HoraEnPalabras.numero(15))
        assertEquals("veintidós", HoraEnPalabras.numero(22))
        assertEquals("treinta", HoraEnPalabras.numero(30))
        assertEquals("cuarenta y uno", HoraEnPalabras.numero(41))
        assertEquals("cincuenta y nueve", HoraEnPalabras.numero(59))
    }

    @Test
    fun la_hora_en_formato_de_doce() {
        assertEquals(12, HoraEnPalabras.hora12(0))
        assertEquals(12, HoraEnPalabras.hora12(12))
        assertEquals(1, HoraEnPalabras.hora12(13))
        assertEquals(9, HoraEnPalabras.hora12(21))
    }

    @Test
    fun el_anuncio_usa_el_prefijo_del_usuario() {
        assertEquals("Son las tres y cuarto de la tarde", HoraEnPalabras.anuncio(15, 15, "Son las"))
        assertEquals("Ahora son las siete en punto de la noche", HoraEnPalabras.anuncio(19, 0, "Ahora son las"))
    }

    @Test
    fun la_una_cambia_el_prefijo_por_defecto() {
        assertEquals("Es la una y media de la tarde", HoraEnPalabras.anuncio(13, 30, "Son las"))
        assertEquals("Es la una en punto de la madrugada", HoraEnPalabras.anuncio(1, 0, "Son las"))
    }

    @Test
    fun un_prefijo_propio_no_se_toca() {
        assertEquals("Ahora son las una y media de la tarde", HoraEnPalabras.anuncio(13, 30, "Ahora son las"))
    }

    @Test
    fun sin_prefijo_empieza_con_mayuscula() {
        assertEquals("Tres y cuarto de la tarde", HoraEnPalabras.anuncio(15, 15, "   "))
    }
}
