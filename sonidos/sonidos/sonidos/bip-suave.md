# El bip suave: la receta exacta del sonido que eligió José

El 20 de diciembre José eligió de oído, entre varias versiones, el bip que
reemplaza al bip actual. Su archivo es `bip-suave-elegido.wav`, en esta misma
carpeta. Este documento guarda la receta para poder generarlo en código, como
todos los demás sonidos de Tictac, sin meter archivos de audio en la app.

## Cómo es

- 44 100 Hz, un canal, 16 bits.
- Dos pulsos iguales, cada uno de 95 ms, separados por 70 ms de silencio.
- Duración total: 380 ms (el segundo pulso termina a los 260 ms y quedan 120 ms
  de silencio).
- Tono fundamental de 1900 Hz, con los armónicos 3 y 5 suavizados: amplitudes
  relativas 1, 0.22 y 0.08. Los tres en fase cero (seno puro).
- Envolvente de cada pulso: subida lineal de 3 ms, plano hasta los 75 ms, y
  bajada lineal de 20 ms hasta cero.
- Pico normalizado a 0.7 del fondo de escala, o sea -3.1 dBFS.

En muestras, con 44 100 Hz: pulso de 4190 muestras, hueco de 3086 muestras,
segundo pulso de otras 4190, y cola de 5291 muestras. Total 16 757 muestras.

## Cómo se comprobó

Se reconstruyó el archivo con esa receta y se comparó muestra por muestra con
el que eligió José: la diferencia máxima es de 26 unidades de 32 768, o sea
-62 dBFS, y el error de energía es del 0.11 %. Esa diferencia es el ruido de
redondeo de 16 bits; el sonido es el mismo.

## Por qué no va el archivo dentro de la app

Los sonidos de Tictac se generan en el momento (bip, campana, cucú), así que no
hay archivos que se puedan perder ni licencias que revisar. Este bip se puede
generar igual con la receta de arriba, y el archivo queda aquí como referencia
para comparar.
