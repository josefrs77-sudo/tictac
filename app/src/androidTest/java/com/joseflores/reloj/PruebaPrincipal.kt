package com.joseflores.reloj

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Lo mínimo que tiene que funcionar: que la hora se vea y que los ajustes
 * abran. Las capturas se guardan para poder mirarlas sin tener el teléfono.
 */
@RunWith(AndroidJUnit4::class)
class PruebaPrincipal {

    @get:Rule
    val regla = createAndroidComposeRule<MainActivity>()

    @Test
    fun la_hora_se_ve_y_los_ajustes_abren() {
        // El primer arranque del proceso es lento. Si se toca la pantalla antes
        // de que exista, la prueba falla por prisa y parece un defecto de la app.
        regla.waitUntil(timeoutMillis = 90_000) {
            regla.onAllNodesWithTag("hora").fetchSemanticsNodes().isNotEmpty()
        }
        regla.onNodeWithTag("hora").assertExists()
        guardarCaptura("pantalla-reloj.png")

        regla.onNodeWithTag("boton_configuracion").performClick()
        regla.waitUntil(timeoutMillis = 20_000) {
            regla.onAllNodesWithText("Anuncios periódicos", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        regla.onNodeWithText("Anuncios periódicos", substring = true).assertExists()
        regla.onNodeWithText("Intervalo:", substring = true).assertExists()
        regla.onNodeWithText("Velocidad:", substring = true).assertExists()
        guardarCaptura("pantalla-ajustes.png")
    }

    private fun guardarCaptura(nombre: String) {
        runCatching {
            val mapa = regla.onRoot().captureToImage().asAndroidBitmap()
            val carpeta = InstrumentationRegistry.getInstrumentation()
                .targetContext.getExternalFilesDir(null)
            val archivo = File(carpeta, nombre)
            archivo.outputStream().use { mapa.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
}
