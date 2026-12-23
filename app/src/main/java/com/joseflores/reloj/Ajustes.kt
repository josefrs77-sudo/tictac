package com.joseflores.reloj

import android.content.Context
import java.time.LocalTime
import kotlin.math.roundToInt

/** Todo lo que el usuario puede cambiar, en un solo objeto inmutable. */
data class Ajustes(
    val anuncios: Boolean = false,
    val intervalo: Int = 60,
    val silencioActivo: Boolean = true,
    val silencioDesde: LocalTime = LocalTime.of(22, 0),
    val silencioHasta: LocalTime = LocalTime.of(7, 0),
    val sonido: String = Sonidos.CASIO,
    val sonidoArchivo: String = "",
    val motor: String = "",
    val voz: String = "",
    val velocidad: Int = 50,
    val tono: Int = 50,
    val prefijo: String = "Son las",
    val avisoBateriaVisto: Boolean = false
)

/** Guarda y lee los ajustes en el teléfono. */
class AlmacenAjustes(context: Context) {

    private val preferencias =
        context.applicationContext.getSharedPreferences("tictac", Context.MODE_PRIVATE)

    fun leer(): Ajustes {
        val esquema = preferencias.getInt("esquema", 1)

        var velocidad = preferencias.getInt("velocidad", 100)
        var tono = preferencias.getInt("tono", 100)
        if (esquema < 2) {
            // La escala vieja iba de 50 a 200 con 100 de centro. La nueva va de 10
            // a 100 con 50 de centro, para que el 50 % sea la voz normal.
            velocidad = aEscalaNueva(velocidad)
            tono = aEscalaNueva(tono)
        }

        var intervalo = preferencias.getInt("intervalo", 60)
        if (esquema < 3 && intervalo == 15) {
            // El defecto viejo era cada 15 minutos. Si nadie lo cambió, pasa al
            // defecto nuevo: cada hora.
            intervalo = 60
        }

        var sonido = preferencias.getString("sonido", Sonidos.CASIO) ?: Sonidos.CASIO
        // Los nombres viejos: el gallo que se cambió por el cucú, y el bip
        // genérico que ahora es el bip Casio.
        if (sonido == "gallo") sonido = Sonidos.CUCU
        if (sonido == "bip") sonido = Sonidos.CASIO

        val ajustes = Ajustes(
            anuncios = preferencias.getBoolean("anuncios", false),
            intervalo = intervalo,
            silencioActivo = preferencias.getBoolean("silencioActivo", true),
            silencioDesde = aHora(preferencias.getInt("silencioDesde", 22 * 60)),
            silencioHasta = aHora(preferencias.getInt("silencioHasta", 7 * 60)),
            sonido = sonido,
            sonidoArchivo = preferencias.getString("sonidoArchivo", "") ?: "",
            motor = preferencias.getString("motor", "") ?: "",
            voz = preferencias.getString("voz", "") ?: "",
            velocidad = velocidad,
            tono = tono,
            prefijo = preferencias.getString("prefijo", "Son las") ?: "Son las",
            avisoBateriaVisto = preferencias.getBoolean("avisoBateriaVisto", false)
        )

        if (esquema < 4) guardar(ajustes)
        return ajustes
    }

    fun guardar(a: Ajustes) {
        preferencias.edit()
            .putInt("esquema", 4)
            .putBoolean("anuncios", a.anuncios)
            .putInt("intervalo", a.intervalo)
            .putBoolean("silencioActivo", a.silencioActivo)
            .putInt("silencioDesde", a.silencioDesde.hour * 60 + a.silencioDesde.minute)
            .putInt("silencioHasta", a.silencioHasta.hour * 60 + a.silencioHasta.minute)
            .putString("sonido", a.sonido)
            .putString("sonidoArchivo", a.sonidoArchivo)
            .putString("motor", a.motor)
            .putString("voz", a.voz)
            .putInt("velocidad", a.velocidad)
            .putInt("tono", a.tono)
            .putString("prefijo", a.prefijo)
            .putBoolean("avisoBateriaVisto", a.avisoBateriaVisto)
            .apply()
    }

    private fun aHora(minutos: Int): LocalTime =
        LocalTime.of((minutos / 60).coerceIn(0, 23), (minutos % 60).coerceIn(0, 59))

    private fun aEscalaNueva(viejo: Int): Int {
        val nuevo = (viejo / 2.0 / 10.0).roundToInt() * 10
        return nuevo.coerceIn(10, 100)
    }
}
