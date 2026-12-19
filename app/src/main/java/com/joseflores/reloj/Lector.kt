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
 * La voz: decir la hora con un motor de voz instalado.
 *
 * El usuario elige el motor y aquí se respeta su elección. Pero en los
 * teléfonos Samsung el motor de Samsung es privado: el teléfono no deja que
 * otras apps se conecten a él y responde con el de Google sin avisar. Por eso,
 * antes de dar por bueno un motor, se le pregunta a la plataforma con cuál
 * quedó conectada la instancia, en vez de suponerlo.
 */
object Lector {

    /** El motor de Google: el que responde en los teléfonos Samsung. */
    const val MOTOR_DE_GOOGLE = "com.google.android.tts"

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
     * Con qué motor contesta de verdad el teléfono cuando se le pide [motor].
     * Devuelve el paquete del motor que responde, o null si no se pudo saber.
     */
    suspend fun motorQueResponde(contexto: Context, motor: String): String? {
        val respuesta = vocesDelMotor(contexto, motor)
        if (respuesta.motor != null) return respuesta.motor
        return averiguarComparando(contexto, respuesta.voces)
    }

    /**
     * Las voces que ofrece el motor elegido.
     *
     * Se aplican los mismos filtros que usa TalkBack al armar su lista: fuera
     * las voces marcadas como no instaladas y las que necesitan internet.
     */
    suspend fun voces(contexto: Context, motor: String): ListaDeVoces {
        val respuesta = vocesDelMotor(contexto, motor)
        val utiles = filtrar(respuesta.voces)
        val real = respuesta.motor ?: averiguarComparando(contexto, respuesta.voces)
        return ListaDeVoces(etiquetar(utiles), motor, real, utiles.isNotEmpty())
    }

    /** Una respuesta del motor: sus voces y, si se pudo saber, con cuál quedó. */
    private data class Respuesta(val voces: List<Voice>, val motor: String?)

    private suspend fun vocesDelMotor(contexto: Context, motor: String): Respuesta =
        suspendCancellableCoroutine { continuacion ->
            var instancia: TextToSpeech? = null
            var respondido = false

            fun responder(respuesta: Respuesta) {
                if (respondido) return
                respondido = true
                runCatching { instancia?.shutdown() }
                if (continuacion.isActive) continuacion.resume(respuesta)
            }

            val oyente = object : TextToSpeech.OnInitListener {
                override fun onInit(estado: Int) {
                    val actual = instancia
                    if (estado != TextToSpeech.SUCCESS || actual == null) {
                        responder(Respuesta(emptyList(), null))
                        return
                    }
                    val lista = runCatching {
                        actual.voices.orEmpty().toList()
                    }.getOrDefault(emptyList())
                    responder(Respuesta(lista, motorReal(actual)))
                }
            }

            instancia = try {
                TextToSpeech(contexto.applicationContext, oyente, motor.ifBlank { null })
            } catch (e: Exception) {
                null
            }
            if (instancia == null) responder(Respuesta(emptyList(), null))

            Handler(Looper.getMainLooper()).postDelayed({ responder(Respuesta(emptyList(), null)) }, 12000)
        }

    /**
     * El motor con el que de verdad quedó conectada la instancia. Es el mismo
     * camino que usa TalkBack: preguntarle a la plataforma en vez de suponer.
     * Si el teléfono no deja preguntarlo, devuelve null y se prueba la comparación.
     */
    private fun motorReal(instancia: TextToSpeech): String? = runCatching {
        val metodo = TextToSpeech::class.java.getMethod("getCurrentEngine")
        metodo.invoke(instancia) as? String
    }.getOrNull()

    /**
     * Respaldo de [motorReal]: se pide la lista al motor de Google por su
     * nombre. Si es la misma que la del motor pedido, es que respondió Google.
     */
    private suspend fun averiguarComparando(contexto: Context, voces: List<Voice>): String? {
        if (voces.isEmpty()) return null
        val deGoogle = vocesDelMotor(contexto, MOTOR_DE_GOOGLE).voces
        if (deGoogle.isEmpty()) return null
        val aqui = voces.map { it.name }.toSet()
        val alla = deGoogle.map { it.name }.toSet()
        return if (aqui == alla) MOTOR_DE_GOOGLE else null
    }

    /** Los filtros de TalkBack: nada de voces sin descargar ni voces que piden internet. */
    private fun filtrar(voces: List<Voice>): List<Voice> = voces.filter { voz ->
        val caracteristicas = runCatching { voz.features }.getOrNull() ?: emptySet<String>()
        val instalada = !caracteristicas.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
        val sinRed = !runCatching { voz.isNetworkConnectionRequired }.getOrDefault(false)
        instalada && sinRed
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
    val motorReal: String?,
    val tieneVoces: Boolean
)
