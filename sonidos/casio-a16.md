# El bip corto estilo Casio: la receta exacta

El 20 de diciembre José aprobó por audio este bip corto, estilo Casio. Su
archivo es `casio-a16-elegido.wav`, en esta misma carpeta. Va como segunda
opción de bip, junto al bip suave: la lista de sonidos llevará los dos para que
él elija.

## Cómo es

- 44 100 Hz, un canal, 16 bits.
- Duración: 165 ms, un solo pulso.
- Tono de 3600 Hz con un tercer armónico leve: amplitudes relativas 1 y 0.06,
  los dos en fase cero. No lleva segundo armónico.
- Envolvente: subida lineal de 3 ms, plano hasta los 140 ms, y bajada lineal de
  25 ms hasta cero.
- Pico normalizado a 0.72 del fondo de escala, o sea -2.9 dBFS.

En muestras, con 44 100 Hz: 7276 muestras en total.

## Cómo se comprobó

Se reconstruyó el archivo con esa receta y se comparó muestra por muestra con el
que aprobó José: el error de energía es del 0.03 % y la diferencia máxima es de
54 unidades de 32 768, unos -55 dBFS. Está en el ruido de redondeo; el sonido es
el mismo.

## Igual que el bip suave

Es un tono sintetizado, no una grabación, así que se puede generar en el momento
como los demás sonidos de Tictac y la nota del NOTICE sigue siendo cierta. El
archivo queda aquí como referencia para comparar.
