package com.joseflores.reloj

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Date

class MainActivity : ComponentActivity() {
    override fun onCreate(estado: Bundle?) {
        super.onCreate(estado)
        setContent {
            TemaTictac {
                AppTictac()
            }
        }
    }
}

@Composable
fun TemaTictac(contenido: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFFFFC845),
            onPrimary = Color(0xFF141418),
            background = Color(0xFF0E0E12),
            onBackground = Color(0xFFF7F7FA),
            surface = Color(0xFF16161C),
            onSurface = Color(0xFFF7F7FA)
        ),
        content = contenido
    )
}

sealed interface Pantalla {
    data object Reloj : Pantalla
    data object Ajustes : Pantalla
    data class Opciones(val tipo: TipoOpcion) : Pantalla
}

enum class TipoOpcion {
    INTERVALO,
    SILENCIO_DESDE,
    SILENCIO_HASTA,
    SONIDO,
    MOTOR,
    VOZ,
    VELOCIDAD,
    TONO
}

@Composable
fun AppTictac() {
    val contexto = LocalContext.current
    val almacen = remember { AlmacenAjustes(contexto) }
    var ajustes by remember { mutableStateOf(almacen.leer()) }
    var pantalla by remember { mutableStateOf<Pantalla>(Pantalla.Reloj) }

    fun aplicar(nuevo: Ajustes) {
        ajustes = nuevo
        almacen.guardar(nuevo)
        Alarmas.programar(contexto, nuevo)
    }

    // El aviso de batería sale una sola vez, la primera vez que se abre la app,
    // y solo si de verdad hay algo que arreglar. Cualquiera de los dos botones
    // lo da por visto para siempre. La fila de Ajustes sigue ahí para abrirlo a mano.
    var avisoBateria by remember {
        mutableStateOf(!ajustes.avisoBateriaVisto && !laBateriaNoLimita(contexto))
    }

    fun cerrarAvisoBateria() {
        avisoBateria = false
        if (!ajustes.avisoBateriaVisto) aplicar(ajustes.copy(avisoBateriaVisto = true))
    }

    BackHandler(enabled = pantalla != Pantalla.Reloj) {
        pantalla = if (pantalla is Pantalla.Opciones) Pantalla.Ajustes else Pantalla.Reloj
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        when (val actual = pantalla) {
            Pantalla.Reloj -> PantallaReloj(
                ajustes = ajustes,
                alAbrirAjustes = { pantalla = Pantalla.Ajustes }
            )
            Pantalla.Ajustes -> PantallaAjustes(
                ajustes = ajustes,
                alCambiar = { aplicar(it) },
                alVolver = { pantalla = Pantalla.Reloj },
                alAbrirOpciones = { pantalla = Pantalla.Opciones(it) }
            )
            is Pantalla.Opciones -> PantallaOpciones(
                tipo = actual.tipo,
                ajustes = ajustes,
                alCambiar = { aplicar(it) },
                alVolver = { pantalla = Pantalla.Ajustes }
            )
        }
    }

    if (avisoBateria) {
        DialogoBateria(
            alAceptar = {
                abrirAjustesDelSistema(contexto, exactas = false)
                cerrarAvisoBateria()
            },
            alCancelar = { cerrarAvisoBateria() }
        )
    }
}

@Composable
fun PantallaReloj(ajustes: Ajustes, alAbrirAjustes: () -> Unit) {
    val contexto = LocalContext.current
    var ahora by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        while (true) {
            val momento = LocalDateTime.now()
            ahora = momento
            val siguiente = momento.withSecond(0).withNano(0).plusMinutes(1)
            val espera = Duration.between(LocalDateTime.now(), siguiente).toMillis()
            delay(espera.coerceAtLeast(200) + 40)
        }
    }

    val instante = ahora.atZone(ZoneId.systemDefault()).toInstant()
    val hora = DateFormat.getTimeFormat(contexto).format(Date.from(instante))
    val fecha = java.text.DateFormat.getDateInstance(java.text.DateFormat.FULL).format(Date.from(instante))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Avisos(ajustes)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .testTag("hora")
                    .clickable(onClickLabel = "Escuchar la hora") {
                        val momento = LocalDateTime.now()
                        Lector.hablar(
                            contexto,
                            ajustes,
                            HoraEnPalabras.anuncio(momento.hour, momento.minute, ajustes.prefijo)
                        )
                    }
                    .padding(12.dp)
            ) {
                Text(
                    text = hora,
                    fontSize = 84.sp,
                    lineHeight = 92.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = fecha,
                    fontSize = 18.sp,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
            }
        }

        Fila(
            texto = "Configuración",
            modificador = Modifier.testTag("boton_configuracion"),
            alTocar = alAbrirAjustes
        )
    }
}

/**
 * El aviso que el usuario necesita oír: si el teléfono no deja usar alarmas
 * exactas. Solo aparece cuando los anuncios están encendidos, que es cuando
 * importa, y desaparece solo en cuanto el permiso queda dado. El de la batería
 * es una ventana aparte, que sale una sola vez: ver [DialogoBateria].
 */
@Composable
fun Avisos(ajustes: Ajustes) {
    if (!ajustes.anuncios) return
    val contexto = LocalContext.current

    var exactas by remember { mutableStateOf(hayAlarmasExactas(contexto)) }
    var dialogo by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            exactas = hayAlarmasExactas(contexto)
            delay(2000)
        }
    }

    if (!exactas) {
        Fila("Aviso: faltan las alarmas exactas. Toca para arreglarlo") { dialogo = true }
    }

    if (dialogo) {
        DialogoPermiso(
            titulo = "Alarmas exactas",
            texto = "Sin este permiso el teléfono puede anunciar la hora tarde. En la pantalla que se abre, busca Tictac y permite las alarmas y recordatorios.",
            alAbrir = {
                abrirAjustesDelSistema(contexto, exactas = true)
                dialogo = false
            },
            alCerrar = { dialogo = false }
        )
    }
}

/**
 * El aviso de batería: una ventana con Aceptar y Cancelar. Aceptar lleva a la
 * pantalla del permiso; Cancelar la cierra y no vuelve a salir sola nunca más.
 */
@Composable
fun DialogoBateria(alAceptar: () -> Unit, alCancelar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCancelar,
        title = { Text("Batería") },
        text = {
            Text(
                "Si el teléfono limita la batería de Tictac, los anuncios pueden no sonar con la pantalla apagada. " +
                    "Aceptar abre la pantalla del permiso: busca Tictac y elige Sin restricciones."
            )
        },
        confirmButton = {
            TextButton(onClick = alAceptar) { Text("Aceptar") }
        },
        dismissButton = {
            TextButton(onClick = alCancelar) { Text("Cancelar") }
        }
    )
}

@Composable
fun DialogoPermiso(titulo: String, texto: String, alAbrir: () -> Unit, alCerrar: () -> Unit) {
    AlertDialog(
        onDismissRequest = alCerrar,
        title = { Text(titulo) },
        text = { Text(texto) },
        confirmButton = {
            TextButton(onClick = alAbrir) { Text("Abrir ajustes") }
        },
        dismissButton = {
            TextButton(onClick = alCerrar) { Text("Ahora no") }
        }
    )
}

fun hayAlarmasExactas(contexto: Context): Boolean {
    if (Build.VERSION.SDK_INT < 31) return true
    val gestor = contexto.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    return runCatching { gestor.canScheduleExactAlarms() }.getOrDefault(true)
}

fun laBateriaNoLimita(contexto: Context): Boolean {
    val energia = contexto.getSystemService(Context.POWER_SERVICE) as PowerManager
    return runCatching { energia.isIgnoringBatteryOptimizations(contexto.packageName) }.getOrDefault(true)
}

/**
 * Abre siempre la pantalla de Tictac, nunca la de otra app: la dirección lleva
 * el paquete de la app y se abre desde la pantalla, no desde el fondo.
 */
fun abrirAjustesDelSistema(contexto: Context, exactas: Boolean) {
    val paquete = Uri.parse("package:" + contexto.packageName)
    val intentos = if (exactas) {
        listOf(
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, paquete),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, paquete)
        )
    } else {
        listOf(
            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, paquete),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, paquete)
        )
    }
    for (intencion in intentos) {
        val abierta = runCatching { contexto.startActivity(intencion); true }.getOrDefault(false)
        if (abierta) return
    }
}

@Composable
fun PantallaAjustes(
    ajustes: Ajustes,
    alCambiar: (Ajustes) -> Unit,
    alVolver: () -> Unit,
    alAbrirOpciones: (TipoOpcion) -> Unit
) {
    val contexto = LocalContext.current
    var editandoPrefijo by remember { mutableStateOf(false) }

    var sinLimiteBateria by remember { mutableStateOf(laBateriaNoLimita(contexto)) }
    var abrirBateria by remember { mutableStateOf(false) }

    val motores = remember(ajustes.motor) { Lector.motores(contexto) }
    val nombreMotor = if (ajustes.motor.isBlank()) {
        "el del sistema"
    } else {
        motores.firstOrNull { it.first == ajustes.motor }?.second ?: ajustes.motor
    }

    LaunchedEffect(Unit) {
        while (true) {
            sinLimiteBateria = laBateriaNoLimita(contexto)
            delay(2000)
        }
    }

    val anuncios = ajustes.anuncios
    val silencio = ajustes.anuncios && ajustes.silencioActivo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = "Ajustes",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(4.dp))

        Text(
            text = "Anuncios",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 12.dp)
                .semantics { heading() }
        )
        Fila("Anuncios periódicos: " + siNo(anuncios)) {
            alCambiar(ajustes.copy(anuncios = !ajustes.anuncios))
        }
        Fila("Intervalo: " + textoIntervalo(ajustes.intervalo), habilitada = anuncios) {
            alAbrirOpciones(TipoOpcion.INTERVALO)
        }
        Fila("Silencio: " + siNo(ajustes.silencioActivo), habilitada = anuncios) {
            alCambiar(ajustes.copy(silencioActivo = !ajustes.silencioActivo))
        }
        Fila("Silencio desde: " + textoHora(ajustes.silencioDesde), habilitada = silencio) {
            alAbrirOpciones(TipoOpcion.SILENCIO_DESDE)
        }
        Fila("Silencio hasta: " + textoHora(ajustes.silencioHasta), habilitada = silencio) {
            alAbrirOpciones(TipoOpcion.SILENCIO_HASTA)
        }
        // Un solo renglón para el sonido previo, se llame como se llame: con un
        // archivo propio se lee el nombre del archivo, y al lado va su botón.
        // Tocar el renglón elige, como con cualquier sonido; no abre archivos.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Fila(
                texto = "Sonido previo: " + textoDelSonido(ajustes),
                modificador = Modifier.weight(1f),
                habilitada = anuncios
            ) {
                alAbrirOpciones(TipoOpcion.SONIDO)
            }
            if (ajustes.sonido == Sonidos.ARCHIVO) {
                TextButton(
                    onClick = {
                        Sonidos.reproducir(contexto, Sonidos.ARCHIVO, ajustes.sonidoArchivo)
                    },
                    modifier = Modifier.semantics {
                        contentDescription = "Reproducir el sonido elegido"
                    }
                ) {
                    Text("Reproducir")
                }
            }
        }

        Text(
            text = "Voz",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 20.dp)
                .semantics { heading() }
        )
        Fila("Motor de voz: " + nombreMotor) { alAbrirOpciones(TipoOpcion.MOTOR) }
        Fila("Voz: " + if (ajustes.voz.isBlank()) "la del motor" else ajustes.voz) {
            alAbrirOpciones(TipoOpcion.VOZ)
        }
        Fila("Velocidad: " + ajustes.velocidad + " %") { alAbrirOpciones(TipoOpcion.VELOCIDAD) }
        Fila("Tono: " + ajustes.tono + " %") { alAbrirOpciones(TipoOpcion.TONO) }
        Fila("Prefijo del anuncio: " + ajustes.prefijo) { editandoPrefijo = true }
        Fila("Probar voz") {
            val momento = LocalDateTime.now()
            Lector.hablar(
                contexto,
                ajustes,
                HoraEnPalabras.anuncio(momento.hour, momento.minute, ajustes.prefijo)
            )
        }
        Fila("Restablecer voz") {
            alCambiar(ajustes.copy(motor = "", voz = "", velocidad = 50, tono = 50))
        }

        Text(
            text = "Permisos",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 20.dp)
                .semantics { heading() }
        )
        Fila("Batería: " + if (sinLimiteBateria) "sin restricciones" else "con restricción") {
            abrirBateria = true
        }

        Spacer(Modifier.height(24.dp))
        Fila("Volver", modificador = Modifier.testTag("boton_volver"), alTocar = alVolver)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Tictac 0.4.4",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(bottom = 16.dp)
        )
    }

    if (editandoPrefijo) {
        var texto by remember { mutableStateOf(ajustes.prefijo) }
        AlertDialog(
            onDismissRequest = { editandoPrefijo = false },
            title = { Text("Prefijo del anuncio") },
            text = {
                Column {
                    Text("Va antes de la hora. Por ejemplo: Son las.")
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = texto,
                        onValueChange = { texto = it },
                        label = { Text("Prefijo") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    alCambiar(ajustes.copy(prefijo = texto.trim()))
                    editandoPrefijo = false
                }) {
                    Text("Aceptar")
                }
            },
            dismissButton = {
                TextButton(onClick = { editandoPrefijo = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    if (abrirBateria) {
        DialogoBateria(
            alAceptar = {
                abrirAjustesDelSistema(contexto, exactas = false)
                abrirBateria = false
            },
            alCancelar = { abrirBateria = false }
        )
    }
}

@Composable
fun PantallaOpciones(
    tipo: TipoOpcion,
    ajustes: Ajustes,
    alCambiar: (Ajustes) -> Unit,
    alVolver: () -> Unit
) {
    val contexto = LocalContext.current
    var cargando by remember { mutableStateOf(true) }
    var opciones by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var avisoVoces by remember { mutableStateOf("") }

    val selector = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { elegido ->
        if (elegido != null) {
            runCatching {
                contexto.contentResolver.takePersistableUriPermission(
                    elegido,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            alCambiar(ajustes.copy(sonido = Sonidos.ARCHIVO, sonidoArchivo = elegido.toString()))
        }
    }

    val sonidoDelSistema = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == android.app.Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val elegido = resultado.data
                ?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) as? Uri
            if (elegido != null) {
                alCambiar(ajustes.copy(sonido = Sonidos.ARCHIVO, sonidoArchivo = elegido.toString()))
            }
        }
    }

    val seleccionada = when (tipo) {
        TipoOpcion.INTERVALO -> ajustes.intervalo.toString()
        TipoOpcion.SILENCIO_DESDE, TipoOpcion.SILENCIO_HASTA -> ""
        TipoOpcion.SONIDO -> ajustes.sonido
        TipoOpcion.MOTOR -> ajustes.motor
        TipoOpcion.VOZ -> ajustes.voz
        TipoOpcion.VELOCIDAD -> ajustes.velocidad.toString()
        TipoOpcion.TONO -> ajustes.tono.toString()
    }

    LaunchedEffect(tipo) {
        cargando = true
        avisoVoces = ""
        opciones = when (tipo) {
            TipoOpcion.INTERVALO ->
                listOf(5, 10, 15, 20, 30, 45, 60).map { it.toString() to textoIntervalo(it) }
            TipoOpcion.SILENCIO_DESDE, TipoOpcion.SILENCIO_HASTA -> emptyList()
            TipoOpcion.SONIDO -> emptyList()
            TipoOpcion.MOTOR -> listOf("" to "El del sistema") + Lector.motores(contexto)
            TipoOpcion.VOZ -> {
                val lista = Lector.voces(contexto, ajustes.motor)
                avisoVoces = textoDeVoces(lista)
                listOf("" to "La del motor") + lista.voces
            }
            TipoOpcion.VELOCIDAD, TipoOpcion.TONO ->
                (10..100 step 10).map { it.toString() to "$it %" }
        }
        cargando = false
    }

    fun elegir(valor: String) {
        when (tipo) {
            TipoOpcion.INTERVALO -> {
                alCambiar(ajustes.copy(intervalo = valor.toIntOrNull() ?: 60))
                alVolver()
            }
            TipoOpcion.SILENCIO_DESDE, TipoOpcion.SILENCIO_HASTA -> Unit
            TipoOpcion.MOTOR -> Unit
            TipoOpcion.SONIDO -> Unit
            TipoOpcion.VOZ -> {
                alCambiar(ajustes.copy(voz = valor))
                alVolver()
            }
            TipoOpcion.VELOCIDAD -> {
                alCambiar(ajustes.copy(velocidad = valor.toIntOrNull() ?: 50))
                alVolver()
            }
            TipoOpcion.TONO -> {
                alCambiar(ajustes.copy(tono = valor.toIntOrNull() ?: 50))
                alVolver()
            }
        }
    }

    val alcance = rememberCoroutineScope()
    var probando by remember { mutableStateOf(false) }
    var motorAviso by remember { mutableStateOf("") }

    /**
     * Antes de dar por bueno un motor se le pregunta al teléfono con cuál
     * contestó. Si contestó otro (en Samsung pasa con el de Samsung), se avisa
     * y el usuario decide si sigue igual o vuelve.
     */
    fun pedirMotor(valor: String) {
        if (valor.isBlank()) {
            alCambiar(ajustes.copy(motor = "", voz = ""))
            alVolver()
            return
        }
        probando = true
        alcance.launch {
            val real = Lector.motorQueResponde(contexto, valor)
            probando = false
            if (real != null && real != valor) {
                motorAviso = valor
            } else {
                alCambiar(ajustes.copy(motor = valor, voz = ""))
                alVolver()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            text = tituloDe(tipo),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(8.dp))

        if (probando) {
            Text(
                text = "Comprobando el motor…",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }

        if (tipo == TipoOpcion.SILENCIO_DESDE || tipo == TipoOpcion.SILENCIO_HASTA) {
            FormularioHora(
                inicial = if (tipo == TipoOpcion.SILENCIO_DESDE) ajustes.silencioDesde else ajustes.silencioHasta,
                alGuardar = { hora ->
                    alCambiar(
                        if (tipo == TipoOpcion.SILENCIO_DESDE) {
                            ajustes.copy(silencioDesde = hora)
                        } else {
                            ajustes.copy(silencioHasta = hora)
                        }
                    )
                    alVolver()
                },
                alCancelar = alVolver
            )
        } else if (tipo == TipoOpcion.SONIDO) {
            OpcionesDeSonido(
                ajustes = ajustes,
                alCambiar = alCambiar,
                alElegirArchivo = { runCatching { selector.launch(arrayOf("audio/*")) } },
                alElegirDelSistema = {
                    runCatching { sonidoDelSistema.launch(intencionSonidoDelSistema()) }
                }
            )
        } else {
            if (avisoVoces.isNotEmpty()) {
                Text(
                    text = avisoVoces,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            if (cargando) {
                Text(
                    text = "Cargando…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else if (opciones.isEmpty()) {
                Text(
                    text = "No hay nada que elegir aquí.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.Top) {
                    for (opcion in opciones) {
                        Opcion(
                            texto = opcion.second,
                            seleccionada = opcion.first == seleccionada,
                            alTocar = {
                                if (tipo == TipoOpcion.MOTOR) {
                                    pedirMotor(opcion.first)
                                } else {
                                    elegir(opcion.first)
                                }
                            }
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        Fila("Volver", alTocar = alVolver)
    }

    if (motorAviso.isNotBlank()) {
        AlertDialog(
            onDismissRequest = { motorAviso = "" },
            title = { Text("Motor de voz") },
            text = {
                Text(
                    "El teléfono no deja que otras apps usen las voces de " + nombreDeMotor(motorAviso) +
                        ". Si continúa, Tictac usará las voces de Google."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val elegido = motorAviso
                    motorAviso = ""
                    alCambiar(ajustes.copy(motor = elegido, voz = ""))
                    alVolver()
                }) {
                    Text("Continuar")
                }
            },
            dismissButton = {
                TextButton(onClick = { motorAviso = "" }) {
                    Text("Volver")
                }
            }
        )
    }
}

/**
 * Las opciones del sonido previo, en el orden en que se leen.
 *
 * Los sonidos incluidos se eligen como cualquier otra opción. Elegir un archivo
 * por cualquiera de las dos vías lo deja elegido al momento, sin marcar nada
 * aparte: aparece como una fila con su nombre y su botón, ya marcada, y se
 * queda ahí por si vuelve a ella después de probar otro sonido. "Sin sonido"
 * va al final y no se escucha, porque no hay nada que escuchar.
 */
@Composable
fun OpcionesDeSonido(
    ajustes: Ajustes,
    alCambiar: (Ajustes) -> Unit,
    alElegirArchivo: () -> Unit,
    alElegirDelSistema: () -> Unit
) {
    val contexto = LocalContext.current
    val incluidos = Sonidos.opciones().filter {
        it.first != Sonidos.ARCHIVO && it.first != Sonidos.NINGUNO
    }

    for (opcion in incluidos) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Opcion(
                texto = opcion.second,
                seleccionada = ajustes.sonido == opcion.first,
                modificador = Modifier.weight(1f),
                alTocar = { alCambiar(ajustes.copy(sonido = opcion.first)) }
            )
            TextButton(
                onClick = { Sonidos.reproducir(contexto, opcion.first, ajustes.sonidoArchivo) },
                modifier = Modifier.semantics {
                    contentDescription = "Reproducir " + opcion.second
                }
            ) {
                Text("Reproducir")
            }
        }
    }

    // El sonido propio va antes que los avisos: un solo archivo a la vez, y se
    // muestra ya marcado para confirmar cuál es antes de guardar.
    if (ajustes.sonidoArchivo.isNotBlank()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Opcion(
                texto = "Sonido elegido: " + nombreArchivo(ajustes.sonidoArchivo),
                seleccionada = ajustes.sonido == Sonidos.ARCHIVO,
                modificador = Modifier.weight(1f),
                alTocar = { alCambiar(ajustes.copy(sonido = Sonidos.ARCHIVO)) }
            )
            TextButton(
                onClick = { Sonidos.reproducir(contexto, Sonidos.ARCHIVO, ajustes.sonidoArchivo) },
                modifier = Modifier.semantics {
                    contentDescription = "Reproducir el sonido elegido"
                }
            ) {
                Text("Reproducir")
            }
        }
    }

    // Los avisos van antes de las filas de elegir, en el orden en que se leen.
    Text(
        text = "Los sonidos propios se reproducen hasta 3 segundos.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 8.dp)
    )
    if (ajustes.sonidoArchivo.isBlank()) {
        Text(
            text = "No hay archivo elegido todavía.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
        )
    }

    Fila("Elegir un sonido del teléfono") { alElegirArchivo() }
    Fila("Elegir un sonido del sistema") { alElegirDelSistema() }

    Opcion(
        texto = Sonidos.etiqueta(Sonidos.NINGUNO),
        seleccionada = ajustes.sonido == Sonidos.NINGUNO,
        alTocar = { alCambiar(ajustes.copy(sonido = Sonidos.NINGUNO)) }
    )
}

/**
 * La hora escrita a mano: horas y minutos, sin lista de por medio. La tecla
 * Siguiente salta de las horas a los minutos, y Listo cierra y guarda. Los
 * minutos vacíos cuentan como cero.
 */
@Composable
fun FormularioHora(
    inicial: LocalTime,
    alGuardar: (LocalTime) -> Unit,
    alCancelar: () -> Unit
) {
    var horas by remember { mutableStateOf(inicial.hour.toString()) }
    var minutos by remember {
        mutableStateOf(if (inicial.minute == 0) "" else inicial.minute.toString())
    }
    val focoMinutos = remember { FocusRequester() }

    fun guardar() {
        val h = (horas.toIntOrNull() ?: 0).coerceIn(0, 23)
        val m = (minutos.toIntOrNull() ?: 0).coerceIn(0, 59)
        alGuardar(LocalTime.of(h, m))
    }

    Column {
        Text(
            text = "Escribe la hora y los minutos. Los minutos vacíos cuentan como cero.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = horas,
                onValueChange = { nuevo -> horas = nuevo.filter { it.isDigit() }.take(2) },
                label = { Text("Horas") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                keyboardActions = KeyboardActions(onNext = { focoMinutos.requestFocus() }),
                modifier = Modifier
                    .weight(1f)
                    .testTag("horas")
            )
            Spacer(Modifier.width(12.dp))
            OutlinedTextField(
                value = minutos,
                onValueChange = { nuevo -> minutos = nuevo.filter { it.isDigit() }.take(2) },
                label = { Text("Minutos") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { guardar() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focoMinutos)
                    .testTag("minutos")
            )
        }
        Spacer(Modifier.height(16.dp))
        Fila("Listo", alTocar = { guardar() })
        Fila("Cancelar", alTocar = alCancelar)
    }
}

@Composable
fun Fila(
    texto: String,
    modificador: Modifier = Modifier,
    habilitada: Boolean = true,
    alTocar: () -> Unit
) {
    val color = if (habilitada) {
        MaterialTheme.colorScheme.onBackground
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    Row(
        modifier = modificador
            .fillMaxWidth()
            .clickable(enabled = habilitada, role = Role.Button, onClick = alTocar)
            .semantics { if (!habilitada) disabled() }
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyLarge,
            color = color
        )
    }
}

@Composable
fun Opcion(
    texto: String,
    seleccionada: Boolean,
    modificador: Modifier = Modifier,
    alTocar: () -> Unit
) {
    Row(
        modifier = modificador
            .fillMaxWidth()
            .selectable(selected = seleccionada, role = Role.RadioButton, onClick = alTocar)
            .padding(horizontal = 4.dp, vertical = 16.dp)
    ) {
        Text(
            text = texto,
            style = MaterialTheme.typography.bodyLarge,
            color = if (seleccionada) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
    }
}

/** El mismo selector de sonidos que sale al elegir el tono de una notificación. */
fun intencionSonidoDelSistema(): Intent =
    Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
        putExtra(
            RingtoneManager.EXTRA_RINGTONE_TYPE,
            RingtoneManager.TYPE_NOTIFICATION or RingtoneManager.TYPE_ALARM or RingtoneManager.TYPE_RINGTONE
        )
        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Sonido del anuncio")
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
    }

/** Cómo se lee el sonido previo en Ajustes: el nombre del archivo o el del sonido. */
fun textoDelSonido(ajustes: Ajustes): String =
    if (ajustes.sonido == Sonidos.ARCHIVO) {
        nombreArchivo(ajustes.sonidoArchivo)
    } else {
        Sonidos.etiqueta(ajustes.sonido)
    }

fun siNo(valor: Boolean): String = if (valor) "Activado" else "Desactivado"

fun textoIntervalo(minutos: Int): String =
    if (minutos == 60) "cada hora" else "cada $minutos minutos"

fun textoHora(hora: LocalTime): String = String.format("%02d:%02d", hora.hour, hora.minute)

fun nombreArchivo(direccion: String): String {
    if (direccion.isBlank()) return "sin elegir"
    return runCatching { Uri.parse(direccion).lastPathSegment ?: "elegido" }.getOrDefault("elegido")
}

fun tituloDe(tipo: TipoOpcion): String = when (tipo) {
    TipoOpcion.INTERVALO -> "Intervalo"
    TipoOpcion.SILENCIO_DESDE -> "Silencio desde"
    TipoOpcion.SILENCIO_HASTA -> "Silencio hasta"
    TipoOpcion.SONIDO -> "Sonido previo"
    TipoOpcion.MOTOR -> "Motor de voz"
    TipoOpcion.VOZ -> "Voz"
    TipoOpcion.VELOCIDAD -> "Velocidad"
    TipoOpcion.TONO -> "Tono"
}

/**
 * Lo que dice la pantalla de Voz antes de la lista. El hecho, no la sospecha:
 * en los teléfonos Samsung el motor de Samsung es privado y no se deja usar
 * desde otras apps, así que responde el de Google.
 */
fun textoDeVoces(lista: ListaDeVoces): String {
    val lineas = mutableListOf<String>()
    val real = lista.motorReal
    if (real == null || real == Lector.MOTOR_DE_GOOGLE) {
        lineas.add(
            "Tu teléfono no deja que otras apps usen las voces de Samsung. Tictac usa las voces de Google."
        )
    } else if (lista.motorPedido.isNotBlank() && real != lista.motorPedido) {
        lineas.add("El motor que responde es: " + nombreDeMotor(real) + ".")
    }
    if (!lista.tieneVoces) {
        lineas.add("Este motor no ofrece voces para elegir.")
    }
    return lineas.joinToString("\n")
}

fun nombreDeMotor(paquete: String): String = when (paquete) {
    "com.google.android.tts" -> "Google"
    "com.samsung.SMT" -> "Samsung"
    else -> paquete
}
