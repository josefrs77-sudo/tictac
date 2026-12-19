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
 * Todos se generan en el momento, muestra por muestra: así no hay archivos que
 * se puedan perder ni licencias que revisar. El cucú son dos notas de flauta,
 * una más aguda que la otra, repetidas dos veces, como el reloj de pared.
 */
object Sonidos {

    const val BIP = "bip"
    const val CAMPANA = "campana"
    const val CUCU = "cucu"
    const val ARCHIVO = "archivo"
    const val NINGUNO = "ninguno"

    /** Tope de las grabaciones del usuario: los primeros tres segundos. */
    const val MAXIMO_GRABACION_MS = 3000

    private val OPCIONES = listOf(
        BIP to "Bip digital",
        CAMPANA to "Campana",
        CUCU to "Reloj cucú",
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
    fun reproducir(contexto: Context, tipo: String, archivo: String, alTerminar: () -> Unit = {}) {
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
                ARCHIVO -> {
                    if (archivo.isBlank()) avisar() else reproducirGrabacion(contexto, archivo, ::avisar)
                }
                else -> reproducirTono(tipo, ::avisar)
            }
        } catch (e: Exception) {
            avisar()
        }
    }

    /**
     * Una grabacion del usuario. Se oyen solo los primeros [MAXIMO_GRABACION_MS]
     * milisegundos: si el archivo es mas largo, se corta ahi en vez de rechazarlo.
     */
    private fun reproducirGrabacion(contexto: Context, direccion: String, alTerminar: () -> Unit) {
        var reproductor: MediaPlayer? = null
        var cerrado = false

        fun cerrar() {
            if (cerrado) return
            cerrado = true
            runCatching { reproductor?.stop() }
            runCatching { reproductor?.release() }
            reproductor = null
            alTerminar()
        }

        try {
            val nuevo = MediaPlayer()
            reproductor = nuevo
            nuevo.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            nuevo.setDataSource(contexto, Uri.parse(direccion))
            nuevo.setOnCompletionListener { cerrar() }
            nuevo.setOnErrorListener { _, _, _ ->
                cerrar()
                true
            }
            nuevo.prepare()
            nuevo.start()
            Handler(Looper.getMainLooper()).postDelayed({ cerrar() }, MAXIMO_GRABACION_MS.toLong())
        } catch (e: Exception) {
            cerrar()
        }
    }

    private fun reproducirTono(tipo: String, alTerminar: () -> Unit) {
        val frecuencia = 22050
        val muestras = when (tipo) {
            CAMPANA -> campana(frecuencia)
            CUCU -> cucu(frecuencia)
            else -> bip(frecuencia)
        }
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
        val total = (tono * 2) + hueco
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
            if (t < 0.02) valor += sin(2 * PI * 1400.0 * t) * 0.3 * (1 - t / 0.02)
            val ajustado = (valor * 7000).coerceIn(-32000.0, 32000.0)
            salida[i] = ajustado.toInt().toShort()
        }
        return salida
    }

    /**
     * El cucú: dos notas de flauta, la segunda más grave, y la llamada repetida
     * dos veces, como el pájaro del reloj de pared.
     */
    private fun cucu(frecuencia: Int): ShortArray {
        val llamada = 0.95
        val total = llamada * 2
        val n = (total * frecuencia).toInt()
        val salida = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / frecuencia
            var valor = 0.0
            for (vuelta in 0..1) {
                val inicio = vuelta * llamada
                val t1 = t - inicio
                if (t1 >= 0.0 && t1 < 0.20) valor += notaCucu(t1, 0.20, 740.0)
                val t2 = t - inicio - 0.24
                if (t2 >= 0.0 && t2 < 0.26) valor += notaCucu(t2, 0.26, 590.0)
            }
            val ajustado = (valor * 8000).coerceIn(-32000.0, 32000.0)
            salida[i] = ajustado.toInt().toShort()
        }
        return salida
    }

    /** Una nota de flauta: seno con un poco de segundo armonico y ataque suave. */
    private fun notaCucu(t: Double, duracion: Double, hz: Double): Double {
        val ataque = (t / 0.02).coerceAtMost(1.0)
        val caida = ((duracion - t) / 0.06).coerceIn(0.0, 1.0)
        val envolvente = ataque * caida
        val fundamental = sin(2 * PI * hz * t)
        val armonico = sin(2 * PI * hz * 2 * t) * 0.15
        return (fundamental + armonico) * envolvente
    }
}
