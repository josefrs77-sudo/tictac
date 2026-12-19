package com.joseflores.reloj

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import java.time.LocalDateTime

/**
 * Un anuncio: el sonido, la hora en palabras y nada más.
 *
 * Se hace aquí y no en un servicio en primer plano porque dura cinco segundos.
 * Lo que sí hace falta es que el teléfono no se duerma a media palabra, y eso lo
 * sostiene el bloqueo de activación.
 */
object Anunciador {

    fun anunciar(contexto: Context, ajustes: Ajustes, alTerminar: () -> Unit) {
        val energia = contexto.getSystemService(Context.POWER_SERVICE) as PowerManager
        val bloqueo = energia.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "tictac:anuncio")
        runCatching { bloqueo.acquire(30000L) }

        val audio = contexto.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val oyenteFoco = AudioManager.OnAudioFocusChangeListener { }
        val foco = runCatching {
            audio.requestAudioFocus(
                oyenteFoco,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
            )
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)

        var terminado = false

        fun terminar() {
            if (terminado) return
            terminado = true
            if (foco == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
                runCatching { audio.abandonAudioFocus(oyenteFoco) }
            }
            runCatching { if (bloqueo.isHeld) bloqueo.release() }
            alTerminar()
        }

        val ahora = LocalDateTime.now()
        val texto = HoraEnPalabras.anuncio(ahora.hour, ahora.minute, ajustes.prefijo)

        try {
            Sonidos.reproducir(contexto, ajustes.sonido, ajustes.sonidoArchivo) {
                Lector.hablar(contexto, ajustes, texto) { terminar() }
            }
        } catch (e: Exception) {
            terminar()
        }

        // Red de seguridad: pase lo que pase, el anuncio no se queda pegado.
        Handler(Looper.getMainLooper()).postDelayed({ terminar() }, 40000)
    }
}
