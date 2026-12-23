# Tictac

Reloj parlante para Android, pensado primero para lectores de pantalla y también
usable por quien ve. Dice la hora en voz alta cuando se toca el reloj y, si se
quiere, la anuncia sola cada cierto rato.

Es una app personal. No está en ninguna tienda.

## Qué hace

- **La pantalla principal** muestra la hora en grande, sin segundos, y debajo la
  fecha completa. Al abrir no dice nada: la app se queda callada hasta que se le
  pide.
- **Tocar la hora** la dice en voz alta, con el motor de voz que tengas instalado:
  "Son las tres y cuarto de la tarde". El prefijo se puede cambiar.
- **Anuncios periódicos**: si se encienden, la app dice la hora sola cada cierto
  intervalo, con un sonido antes. Hay horas de silencio, para que no suene de
  noche.
- **El widget** de la pantalla de inicio muestra la hora en texto. Tocar el widget
  abre la app; el widget no habla, para que nadie suelte la hora sin querer.

## Cómo se instala

El APK siempre está en la última publicación:

```
https://github.com/josefrs77-sudo/tictac/releases/latest
```

El archivo se llama `app-debug.apk` o `app-release.apk`, según cómo se haya
compilado. Android va a pedir permiso para instalar aplicaciones desde el
navegador la primera vez. Es normal.

## Cómo se usa

- Para oír la hora: tocar la hora grande.
- Para los ajustes: el botón **Configuración**, abajo.
- Cada ajuste dice su valor en la misma línea y cambia al tocarlo. Los que tienen
  varias opciones abren una lista.
- Con los anuncios periódicos apagados, sus ajustes (intervalo, silencio y sonido)
  se ven apagados y no responden. Con el silencio apagado, las horas de silencio
  tampoco responden.

## Ajustes

- **Anuncios periódicos**: encendido o apagado. Viene apagado.
- **Intervalo**: cada 5, 10, 15, 20, 30, 45 o 60 minutos. Los anuncios caen en
  punto: con 15 minutos, a las :00, :15, :30 y :45.
- **Silencio**: desde y hasta qué hora no se anuncia nada. Viene de 22:00 a 07:00.
- **Sonido previo**: bip Casio, campana, cucú, un archivo propio o sin sonido,
  en ese orden. El bip Casio es el que viene puesto. Cada sonido tiene su botón
  **Reproducir** para oírlo antes de elegirlo, y el archivo propio también. El
  archivo propio se elige con dos vías, las dos en la misma pantalla: el
  administrador de archivos del teléfono o el selector de sonidos del sistema, el
  mismo que sale al poner el tono de una notificación. De un archivo largo se oyen
  solo los primeros 3 segundos; los que vienen con la app duran menos de 2.
- **Voz**: motor de voz, voz, velocidad, tono, y el prefijo del anuncio.
- **Velocidad y tono**: de 10 en 10, de 10 % a 100 %. El 50 % es la voz normal;
  hacia abajo se hace más lenta o más grave, hacia arriba más rápida o más aguda.
- **Probar voz** y **Restablecer voz**.

## Avisos del sistema

Cuando los anuncios están encendidos, la app avisa si el teléfono no está dejando
usar alarmas exactas o si la batería puede cortar los anuncios. Al tocar el aviso
se abre una ventana que explica qué permiso dar y por qué, con un botón para ir a
la pantalla del sistema. Esa pantalla es siempre la de Tictac, nunca la de otra
aplicación. En cuanto el permiso queda dado, el aviso desaparece solo.

## Accesibilidad

- Cada ajuste es un solo elemento para el lector de pantalla y dice su valor:
  "Velocidad: 50 %". No hay un segundo elemento con la explicación.
- Cada sonido se puede oír sin cambiar el que está elegido, con su botón.
- Los ajustes que no aplican se anuncian como deshabilitados.
- Ningún botón está muerto: todo lo que se puede tocar hace algo.
- El orden de lectura sigue el orden de la pantalla.

## Cómo está hecho

- Kotlin con Jetpack Compose.
- `minSdk 26` (Android 8), `compileSdk` y `targetSdk` 36.
- Los anuncios se programan con alarmas exactas del sistema y se vuelven a
  programar al reiniciar el teléfono.
- La campana se genera en el código. El bip Casio y el cucú son grabaciones de
  uso libre (Freesound CC0 y Pixabay) y viajan en el repositorio como texto
  codificado, dentro de `SonidosGrabados.kt`: al sonar se convierten en audio en
  la caché del teléfono. Así el repositorio sigue siendo solo texto y el APK
  lleva los sonidos dentro.
- La compilación la hace GitHub Actions. El APK sale como publicación del
  repositorio.

## Pruebas

- **En el ordenador** (`gradle testDebugUnitTest`): la hora en palabras y el
  cálculo del próximo anuncio, incluidas las horas de silencio.
- **En un emulador** (`gradle connectedDebugAndroidTest`): que la hora se vea y
  que los ajustes abran. Deja capturas en `capturas/`.

## Licencia

Apache 2.0. Ver [LICENSE](LICENSE) y [NOTICE](NOTICE).
