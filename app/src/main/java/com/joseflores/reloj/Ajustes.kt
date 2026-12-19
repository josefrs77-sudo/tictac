package com.joseflores.reloj

import android.content.Context
import java.time.LocalTime

/** Todo lo que el usuario puede cambiar, en un solo objeto inmutable. */
data class Ajustes(
    val anuncios: Boolean = false,
    val intervalo: Int = 15,
    val silencioActivo: Boolean = true,
    val silencioDesde: LocalTime = LocalTime.of(22, 0),
    val silencioHasta: LocalTime = LocalTime.of(7, 0),
    val sonido: String = Sonidos.BIP,
    val sonidoArchivo: String = "",
    val motor: String = "",
    val voz: String = "",
    val velocidad: Int = 100,
    val tono: Int = 100,
    val prefijo: String = "Son las"
)

/** Guarda y lee los ajustes en el telefono. */
class AlmacenAjustes(context: Context) {

    private val preferencias =
        context.applicationContext.getSharedPreferences("tictac", Context.MODE_PRIVATE)

    fun leer(): Ajustes = Ajustes(
        anuncios = preferencias.getBoolean("anuncios", false),
        intervalo = preferencias.getInt("intervalo", 15),
        silencioActivo = preferencias.getBoolean("silencioActivo", true),
        silencioDesde = aHora(preferencias.getInt("silencioDesde", 22 * 60)),
        silencioHasta = aHora(preferencias.getInt("silencioHasta", 7 * 60)),
        sonido = preferencias.getString("sonido", Sonidos.BIP) ?: Sonidos.BIP,
        sonidoArchivo = preferencias.getString("sonidoArchivo", "") ?: "",
        motor = preferencias.getString("motor", "") ?: "",
        voz = preferencias.getString("voz", "") ?: "",
        velocidad = preferencias.getInt("velocidad", 100),
        tono = preferencias.getInt("tono", 100),
        prefijo = preferencias.getString("prefijo", "Son las") ?: "Son las"
    )

    fun guardar(a: Ajustes) {
        preferencias.edit()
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
            .apply()
    }

    private fun aHora(minutos: Int): LocalTime =
        LocalTime.of((minutos / 60).coerceIn(0, 23), (minutos % 60).coerceIn(0, 59))
}
