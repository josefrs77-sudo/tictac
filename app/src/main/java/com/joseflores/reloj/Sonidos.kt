package com.joseflores.reloj

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * El sonido que va antes del anuncio.
 *
 * El bip y la campana se generan en el momento, muestra por muestra: así no hay
 * archivos que se puedan perder ni licencias que revisar. El gallo sí es una
 * grabación, porque un gallo no se puede inventar con una fórmula.
 */
object Sonidos {

    const val BIP = "bip"
    const val CAMPANA = "campana"
    const val GALLO = "gallo"
    const val ARCHIVO = "archivo"
    const val NINGUNO = "ninguno"

    private val OPCIONES = listOf(
        BIP to "Bip digital",
        CAMPANA to "Campana",
        GALLO to "Gallo",
        ARCHIVO to "Archivo propio",
        NINGUNO to "Sin sonido"
    )

    fun opciones(): List<Pair<String, String>> = OPCIONES

    fun etiqueta(tipo: String): String =
        OPCIONES.firstOrNull { it.first == tipo }?.second ?: "Bip digital"

    /**
     * Reproduce el sonido y llama a [alTerminar] cuando acaba, haya sonado o no.
     * Nunca deja colgado al que llama: si algo falla, avisa igual.
     */
    fun reproducir(contexto: Context, tipo: String, archivo: String, alTerminar: () -> Unit) {
        val manejador = Handler(Looper.getMainLooper())
        var avisado = false

        fun avisar() {
            if (avisado) return
            avisado = true
            manejador.post { alTerminar() }
        }

        // Red de seguridad: si el audio se atora, el anuncio sigue de todos modos.
        manejador.postDelayed({ avisar() }, 8000)

        try {
            when (tipo) {
                NINGUNO -> avisar()
                GALLO -> reproducirGrabacion(contexto, "android.resource://" + contexto.packageName + "/" + R.raw.gallo, ::avisar)
                ARCHIVO -> {
                    if (archivo.isBlank()) avisar() else reproducirGrabacion(contexto, archivo, ::avisar)
                }
                else -> reproducirTono(tipo, ::avisar)
            }
        } catch (e: Exception) {
            avisar()
        }
    }

    private fun reproducirGrabacion(contexto: Context, direccion: String, alTerminar: () -> Unit) {
        try {
            val reproductor = MediaPlayer()
            reproductor.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            reproductor.setDataSource(contexto, Uri.parse(direccion))
            reproductor.setOnCompletionListener { quien: MediaPlayer ->
                quien.release()
                alTerminar()
            }
            reproductor.setOnErrorListener { quien: MediaPlayer, _, _ ->
                quien.release()
                alTerminar()
                true
            }
            reproductor.prepare()
            reproductor.start()
        } catch (e: Exception) {
            alTerminar()
        }
    }

    private fun reproducirTono(tipo: String, alTerminar: () -> Unit) {
        val frecuencia = 22050
        val muestras = if (tipo == CAMPANA) campana(frecuencia) else bip(frecuencia)
        val pista = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(frecuencia)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(muestras.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        pista.write(muestras, 0, muestras.size)
        pista.play()
        val duracionMs = muestras.size * 1000L / frecuencia
        Handler(Looper.getMainLooper()).postDelayed({
            runCatching { pista.stop() }
            runCatching { pista.release() }
            alTerminar()
        }, duracionMs + 80)
    }

    /** Dos pitidos cortos y agudos, como los de un reloj de pulsera. */
    private fun bip(frecuencia: Int): ShortArray {
        val tono = 0.07
        val hueco = 0.06
        val total = ((tono * 2) + hueco)
        val n = (total * frecuencia).toInt()
        val salida = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / frecuencia
            var valor = 0.0
            if (t < tono) {
                valor = seno(t, tono, 880.0)
            } else if (t >= tono + hueco) {
                valor = seno(t - tono - hueco, tono, 880.0)
            }
            salida[i] = (valor * 9000).toInt().toShort()
        }
        return salida
    }

    private fun seno(t: Double, duracion: Double, hz: Double): Double {
        val envolvente = when {
            t < 0.006 -> t / 0.006
            t > duracion - 0.010 -> ((duracion - t) / 0.010).coerceAtLeast(0.0)
            else -> 1.0
        }
        return sin(2 * PI * hz * t) * envolvente
    }

    /**
     * Una campana: varios parciales desafinados entre sí, que es lo que hace que
     * una campana suene a campana y no a un tono puro, con la cola apagándose.
     */
    private fun campana(frecuencia: Int): ShortArray {
        val duracion = 1.9
        val base = 660.0
        val parciales = doubleArrayOf(1.0, 2.0, 2.4, 3.0, 4.2, 5.4)
        val volumenes = doubleArrayOf(1.0, 0.5, 0.35, 0.25, 0.15, 0.08)
        val n = (duracion * frecuencia).toInt()
        val salida = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / frecuencia
            var valor = 0.0
            for (k in parciales.indices) {
                val caida = exp(-t * (1.6 + k * 0.9))
                valor += sin(2 * PI * base * parciales[k] * t) * volumenes[k] * caida
            }
            // El golpe del badajo, muy corto.
            if (t < 0.02) valor += sin(2 * PI * 1400.0 * t) * 0.3 * (1 - t / 0.02)
            val ajustado = (valor * 7000).coerceIn(-32000.0, 32000.0)
            salida[i] = ajustado.toInt().toShort()
        }
        return salida
    }
}
