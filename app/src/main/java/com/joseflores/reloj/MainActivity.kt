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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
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
 * Los avisos que el usuario necesita oír: si el teléfono no deja usar alarmas
 * exactas o si la batería puede cortar los anuncios. Solo aparecen cuando los
 * anuncios están encendidos, que es cuando importan, y desaparecen solos en
 * cuanto el permiso queda dado.
 */
@Composable
fun Avisos(ajustes: Ajustes) {
    if (!ajustes.anuncios) return
    val contexto = LocalContext.current

    var exactas by remember { mutableStateOf(hayAlarmasExactas(contexto)) }
    var sinLimite by remember { mutableStateOf(laBateriaNoLimita(contexto)) }
    var dialogo by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        while (true) {
            exactas = hayAlarmasExactas(contexto)
            sinLimite = laBateriaNoLimita(contexto)
            delay(2000)
        }
    }

    if (!exactas) {
        Fila("Aviso: faltan las alarmas exactas. Toca para arreglarlo") { dialogo = "exactas" }
    }
    if (!sinLimite) {
        Fila("Aviso: la batería puede cortar los anuncios. Toca para arreglarlo") { dialogo = "bateria" }
    }

    if (dialogo == "exactas") {
        DialogoPermiso(
            titulo = "Alarmas exactas",
            texto = "Sin este permiso el teléfono puede anunciar la hora tarde. En la pantalla que se abre, busca Tictac y permite las alarmas y recordatorios.",
            alAbrir = {
                abrirAjustesDelSistema(contexto, exactas = true)
                dialogo = ""
            },
            alCerrar = { dialogo = "" }
        )
    }
    if (dialogo == "bateria") {
        DialogoPermiso(
            titulo = "Batería",
            texto = "Si el teléfono limita la batería de Tictac, los anuncios con la pantalla apagada pueden no sonar. En la pantalla que se abre, elige Sin restricciones para Tictac.",
            alAbrir = {
                abrirAjustesDelSistema(contexto, exactas = false)
                dialogo = ""
            },
            alCerrar = { dialogo = "" }
        )
    }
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

    val motores = remember(ajustes.motor) { Lector.motores(contexto) }
    val nombreMotor = if (ajustes.motor.isBlank()) {
        "el del sistema"
    } else {
        motores.firstOrNull { it.first == ajustes.motor }?.second ?: ajustes.motor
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
        Fila("Sonido previo: " + Sonidos.etiqueta(ajustes.sonido), habilitada = anuncios) {
            alAbrirOpciones(TipoOpcion.SONIDO)
        }
        if (ajustes.sonido == Sonidos.ARCHIVO) {
            Fila("Archivo del sonido: " + nombreArchivo(ajustes.sonidoArchivo), habilitada = anuncios) {
                selector.launch(arrayOf("audio/*"))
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

        Spacer(Modifier.height(24.dp))
        Fila("Volver", modificador = Modifier.testTag("boton_volver"), alTocar = alVolver)
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Tictac 0.3.0",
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
        TipoOpcion.SILENCIO_DESDE -> minutosDe(ajustes.silencioDesde).toString()
        TipoOpcion.SILENCIO_HASTA -> minutosDe(ajustes.silencioHasta).toString()
        TipoOpcion.SONIDO -> ajustes.sonido
        TipoOpcion.MOTOR -> ajustes.motor
        TipoOpcion.VOZ -> ajustes.voz
        TipoOpcion.VELOCIDAD -> ajustes.velocidad.toString()
        TipoOpcion.TONO -> ajustes.tono.toString()
    }

    LaunchedEffect(tipo, ajustes.motor) {
        cargando = true
        avisoVoces = ""
        opciones = when (tipo) {
            TipoOpcion.INTERVALO ->
                listOf(5, 10, 15, 20, 30, 45, 60).map { it.toString() to textoIntervalo(it) }
            TipoOpcion.SILENCIO_DESDE, TipoOpcion.SILENCIO_HASTA ->
                horasDelDia().map { minutosDe(it).toString() to textoHora(it) }
            TipoOpcion.SONIDO -> Sonidos.opciones()
            TipoOpcion.MOTOR -> listOf("" to "El del sistema") + Lector.motores(contexto)
            TipoOpcion.VOZ -> {
                val lista = Lector.voces(contexto, ajustes.motor)
                avisoVoces = when {
                    !lista.tieneVoces ->
                        "Este motor no ofrece voces para elegir."
                    lista.pareceDelSistema ->
                        "Aviso: el teléfono está usando las voces del sistema aunque elegiste otro motor. " +
                            "Lo más probable es que a ese motor le falten las voces descargadas, y se bajan en los ajustes del teléfono."
                    else -> ""
                }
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
                alCambiar(ajustes.copy(intervalo = valor.toIntOrNull() ?: 15))
                alVolver()
            }
            TipoOpcion.SILENCIO_DESDE -> {
                alCambiar(ajustes.copy(silencioDesde = horaDe(valor)))
                alVolver()
            }
            TipoOpcion.SILENCIO_HASTA -> {
                alCambiar(ajustes.copy(silencioHasta = horaDe(valor)))
                alVolver()
            }
            TipoOpcion.SONIDO -> {
                // Se queda en esta pantalla para poder probar los sonidos uno
                // tras otro. El archivo propio se elige con las dos filas que
                // hay aquí abajo, sin salir de esta pantalla.
                alCambiar(ajustes.copy(sonido = valor))
            }
            TipoOpcion.MOTOR -> {
                alCambiar(ajustes.copy(motor = valor, voz = ""))
                alVolver()
            }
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
                    if (tipo == TipoOpcion.SONIDO) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Opcion(
                                texto = opcion.second,
                                seleccionada = opcion.first == seleccionada,
                                modificador = Modifier.weight(1f),
                                alTocar = { elegir(opcion.first) }
                            )
                            TextButton(
                                onClick = {
                                    Sonidos.reproducir(contexto, opcion.first, ajustes.sonidoArchivo)
                                },
                                modifier = Modifier.semantics {
                                    contentDescription = "Reproducir " + opcion.second
                                }
                            ) {
                                Text("Reproducir")
                            }
                        }
                    } else {
                        Opcion(
                            texto = opcion.second,
                            seleccionada = opcion.first == seleccionada,
                            alTocar = { elegir(opcion.first) }
                        )
                    }
                }
            }
        }

        if (tipo == TipoOpcion.SONIDO) {
            Fila("Elegir archivo del teléfono") {
                runCatching { selector.launch(arrayOf("audio/*")) }
            }
            Fila("Elegir un sonido del sistema") {
                runCatching { sonidoDelSistema.launch(intencionSonidoDelSistema()) }
            }
            Text(
                text = "Archivo elegido: " + nombreArchivo(ajustes.sonidoArchivo),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 12.dp)
            )
            Text(
                text = "Los sonidos propios se reproducen hasta 3 segundos.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        Spacer(Modifier.height(24.dp))
        Fila("Volver", alTocar = alVolver)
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

fun siNo(valor: Boolean): String = if (valor) "Activado" else "Desactivado"

fun textoIntervalo(minutos: Int): String =
    if (minutos == 60) "cada hora" else "cada $minutos minutos"

fun textoHora(hora: LocalTime): String = String.format("%02d:%02d", hora.hour, hora.minute)

fun minutosDe(hora: LocalTime): Int = hora.hour * 60 + hora.minute

fun horaDe(minutos: String): LocalTime {
    val total = minutos.toIntOrNull() ?: 0
    return LocalTime.of((total / 60).coerceIn(0, 23), (total % 60).coerceIn(0, 59))
}

fun horasDelDia(): List<LocalTime> {
    val lista = mutableListOf<LocalTime>()
    for (minuto in 0 until 24 * 60 step 30) {
        lista.add(LocalTime.of(minuto / 60, minuto % 60))
    }
    return lista
}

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
