package com.joseflores.reloj

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Base64
import java.io.File
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * El sonido que va antes del anuncio.
 *
 * Tres sonidos trae la app: el bip Casio, la campana y el cucú. El bip y el
 * cucú son grabaciones libres que viajan en el código como texto codificado y
 * se convierten en audio al sonar; la campana se genera en el momento, muestra
 * por muestra. Además, el usuario puede poner un archivo
 * suyo, y siempre puede dejar el anuncio sin sonido.
 */
object Sonidos {

    const val CASIO = "casio"
    const val CAMPANA = "campana"
    const val CUCU = "cucu"
    const val ARCHIVO = "archivo"
    const val NINGUNO = "ninguno"

    /** Tope de las grabaciones del usuario: los primeros tres segundos. */
    const val MAXIMO_GRABACION_MS = 3000

    /** El orden de la lista: el Casio primero, que es el que viene puesto. */
    private val OPCIONES = listOf(
        CASIO to "Bip Casio",
        CAMPANA to "Campana",
        CUCU to "Cucú",
        ARCHIVO to "Archivo propio",
        NINGUNO to "Sin sonido"
    )

    fun opciones(): List<Pair<String, String>> = OPCIONES

    fun etiqueta(tipo: String): String =
        OPCIONES.firstOrNull { it.first == tipo }?.second ?: "Bip Casio"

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
                    if (archivo.isBlank()) avisar() else reproducirUri(contexto, Uri.parse(archivo), ::avisar)
                }
                CASIO -> reproducirUri(contexto, Uri.fromFile(grabacion(contexto, SonidosGrabados.BIP_CASIO, "bip_casio")), ::avisar)
                CUCU -> reproducirUri(contexto, Uri.fromFile(grabacion(contexto, SonidosGrabados.CUCU_RELOJ, "cucu_reloj")), ::avisar)
                else -> reproducirTono(::avisar)
            }
        } catch (e: Exception) {
            avisar()
        }
    }

    /**
     * Las grabaciones viajan en el código como texto codificado. Aquí se
     * convierten en un archivo de audio en la caché. El nombre lleva la huella
     * del contenido: si el sonido cambia, cambia el nombre y se escribe el
     * nuevo; si no cambia, se reusa el que ya está.
     */
    private fun grabacion(contexto: Context, texto: String, nombre: String): File {
        val huella = texto.hashCode().toUInt().toString(16)
        val archivo = File(contexto.cacheDir, "$nombre-$huella.ogg")
        if (archivo.length() == 0L) {
            archivo.writeBytes(Base64.decode(texto, Base64.DEFAULT))
        }
        return archivo
    }

    /**
     * Suena un archivo, sea del usuario o un recurso de la app. Se oyen solo los
     * primeros [MAXIMO_GRABACION_MS] milisegundos: si el archivo es más largo, se
     * corta ahí en vez de rechazarlo.
     */
    private fun reproducirUri(contexto: Context, direccion: Uri, alTerminar: () -> Unit) {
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
            nuevo.setDataSource(contexto, direccion)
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

    private fun reproducirTono(alTerminar: () -> Unit) {
        val frecuencia = 22050
        val muestras = campana(frecuencia)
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
}
