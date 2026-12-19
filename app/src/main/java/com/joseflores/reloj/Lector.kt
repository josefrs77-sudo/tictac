package com.joseflores.reloj

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * La voz: decir la hora con el motor de voz que el usuario tenga instalado.
 *
 * Cada vez que hay que hablar se abre el motor, se dicen las palabras y se
 * cierra. Cuesta un segundo de más, pero así lo que suena es siempre lo que el
 * usuario tiene configurado, sin quedarse con una voz vieja en memoria.
 */
object Lector {

    /** Dice [texto] y avisa al terminar, salga bien o mal. */
    fun hablar(contexto: Context, ajustes: Ajustes, texto: String, alTerminar: () -> Unit = {}) {
        val app = contexto.applicationContext
        val manejador = Handler(Looper.getMainLooper())
        var terminado = false
        var motor: TextToSpeech? = null

        fun cerrar() {
            if (terminado) return
            terminado = true
            runCatching { motor?.stop() }
            runCatching { motor?.shutdown() }
            motor = null
            manejador.post { alTerminar() }
        }

        val oyente = object : TextToSpeech.OnInitListener {
            override fun onInit(estado: Int) {
                val actual = motor
                if (estado != TextToSpeech.SUCCESS || actual == null) {
                    cerrar()
                    return
                }
                if (ajustes.voz.isNotBlank()) {
                    val elegida = runCatching {
                        actual.voices?.firstOrNull { it.name == ajustes.voz }
                    }.getOrNull()
                    if (elegida != null) runCatching { actual.voice = elegida }
                }
                // La escala del usuario va de 10 a 100 con el 50 de centro, así
                // que el 50 % es la voz normal del motor.
                runCatching { actual.setSpeechRate(ajustes.velocidad / 50f) }
                runCatching { actual.setPitch(ajustes.tono / 50f) }
                actual.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit
                    override fun onDone(id: String?) = cerrar()
                    @Deprecated("Deprecado en Android, pero sigue siendo obligatorio")
                    override fun onError(id: String?) = cerrar()
                })
                val resultado = runCatching {
                    actual.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "tictac")
                }.getOrDefault(TextToSpeech.ERROR)
                if (resultado != TextToSpeech.SUCCESS) cerrar()
            }
        }

        motor = try {
            TextToSpeech(app, oyente, ajustes.motor.ifBlank { null })
        } catch (e: Exception) {
            null
        }
        if (motor == null) cerrar()

        // Si el motor se queda mudo, no dejar el anuncio colgado para siempre.
        manejador.postDelayed({ cerrar() }, 25000)
    }

    /** Los motores de voz instalados: identificador del paquete y nombre visible. */
    fun motores(contexto: Context): List<Pair<String, String>> {
        val gestor = contexto.packageManager
        val intencion = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
        val servicios = runCatching { gestor.queryIntentServices(intencion, 0) }.getOrDefault(emptyList())
        return servicios.mapNotNull { servicio ->
            val paquete = servicio.serviceInfo?.packageName ?: return@mapNotNull null
            val nombre = runCatching { servicio.loadLabel(gestor).toString() }.getOrDefault(paquete)
            paquete to nombre
        }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
    }

    /**
     * Las voces que ofrece un motor. Hay que abrir el motor para preguntárselo,
     * así que esto puede tardar un par de segundos.
     */
    suspend fun voces(contexto: Context, motor: String): List<Pair<String, String>> =
        suspendCancellableCoroutine { continuacion ->
            var instancia: TextToSpeech? = null
            var respondido = false

            fun responder(lista: List<Pair<String, String>>) {
                if (respondido) return
                respondido = true
                runCatching { instancia?.shutdown() }
                if (continuacion.isActive) continuacion.resume(lista)
            }

            val oyente = object : TextToSpeech.OnInitListener {
                override fun onInit(estado: Int) {
                    val actual = instancia
                    if (estado != TextToSpeech.SUCCESS || actual == null) {
                        responder(emptyList())
                        return
                    }
                    val lista = runCatching {
                        actual.voices.orEmpty()
                            .sortedWith(
                                compareBy<android.speech.tts.Voice>(
                                    { if (it.locale.language == "es") 0 else 1 },
                                    { it.locale.toString() },
                                    { it.name }
                                )
                            )
                            .map { it.name to "${it.locale.displayName} (${it.name})" }
                    }.getOrDefault(emptyList())
                    responder(lista)
                }
            }

            instancia = try {
                TextToSpeech(contexto.applicationContext, oyente, motor.ifBlank { null })
            } catch (e: Exception) {
                null
            }
            if (instancia == null) responder(emptyList())

            Handler(Looper.getMainLooper()).postDelayed({ responder(emptyList()) }, 12000)
        }
}
