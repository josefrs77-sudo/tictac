package com.joseflores.reloj

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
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
     * Las voces que ofrece un motor.
     *
     * Hay un detalle que importa: si el motor elegido no puede arrancar (por
     * ejemplo, porque no tiene las voces descargadas), Android no avisa, se va
     * al motor del sistema y contesta con SUS voces. Por eso, cuando el motor
     * elegido no es el del sistema, se pide también la lista del motor del
     * sistema y se comparan: si son iguales, la app lo dice en vez de mostrar
     * unas voces que no son las que el usuario pidió.
     */
    suspend fun voces(contexto: Context, motor: String): ListaDeVoces {
        val pedidas = vocesDelMotor(contexto, motor)
        if (motor.isBlank()) {
            return ListaDeVoces(etiquetar(pedidas), "", false, pedidas.isNotEmpty())
        }
        val delSistema = vocesDelMotor(contexto, "")
        val nombresPedidos = pedidas.map { it.name }.toSet()
        val nombresDelSistema = delSistema.map { it.name }.toSet()
        val pareceDelSistema = nombresPedidos.isNotEmpty() && nombresPedidos == nombresDelSistema
        return ListaDeVoces(etiquetar(pedidas), motor, pareceDelSistema, pedidas.isNotEmpty())
    }

    private suspend fun vocesDelMotor(contexto: Context, motor: String): List<Voice> =
        suspendCancellableCoroutine { continuacion ->
            var instancia: TextToSpeech? = null
            var respondido = false

            fun responder(lista: List<Voice>) {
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
                    val lista = runCatching { actual.voices.orEmpty().toList() }.getOrDefault(emptyList())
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

    /**
     * Las voces en español primero, las de más calidad arriba, y en la etiqueta
     * lo que hace falta para elegir: idioma, calidad y nombre de la voz.
     */
    private fun etiquetar(voces: List<Voice>): List<Pair<String, String>> {
        val enEspanol = voces.filter { it.locale.language == "es" }
        val cuales = if (enEspanol.isNotEmpty()) enEspanol else voces
        return cuales
            .sortedWith(compareByDescending<Voice> { it.quality }.thenBy { it.name })
            .map { voz ->
                val idioma = voz.locale.displayName
                val calidad = calidadDe(voz.quality)
                voz.name to "$idioma, $calidad, ${voz.name}"
            }
    }

    private fun calidadDe(calidad: Int): String = when {
        calidad >= Voice.QUALITY_VERY_HIGH -> "calidad muy alta"
        calidad >= Voice.QUALITY_HIGH -> "calidad alta"
        calidad >= Voice.QUALITY_NORMAL -> "calidad normal"
        calidad >= Voice.QUALITY_LOW -> "calidad baja"
        else -> "calidad muy baja"
    }
}

/** Lo que la pantalla necesita saber de la lista de voces. */
data class ListaDeVoces(
    val voces: List<Pair<String, String>>,
    val motorPedido: String,
    val pareceDelSistema: Boolean,
    val tieneVoces: Boolean
)
