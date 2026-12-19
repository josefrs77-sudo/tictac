package com.joseflores.reloj

/**
 * La hora dicha en palabras, como la diría una persona en español de México:
 * "tres y cuarto de la tarde", "doce en punto de la noche".
 *
 * Es lógica pura, sin Android, para poder probarla en el ordenador.
 */
object HoraEnPalabras {

    private val UNIDADES = arrayOf(
        "cero", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
        "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete",
        "dieciocho", "diecinueve", "veinte", "veintiuno", "veintidós", "veintitrés",
        "veinticuatro", "veinticinco", "veintiséis", "veintisiete", "veintiocho", "veintinueve"
    )

    private val DECENAS = arrayOf("", "", "", "treinta", "cuarenta", "cincuenta")

    /** Número del 0 al 59 en palabras. */
    fun numero(n: Int): String {
        require(n in 0..59) { "fuera de rango: $n" }
        if (n < 30) return UNIDADES[n]
        val decena = n / 10
        val unidad = n % 10
        return if (unidad == 0) DECENAS[decena] else DECENAS[decena] + " y " + UNIDADES[unidad]
    }

    /** La hora en formato de doce: 0 y 12 son doce, 13 es una, 21 es nueve. */
    fun hora12(hora24: Int): Int {
        val h = hora24 % 12
        return if (h == 0) 12 else h
    }

    /** El momento del día que acompaña a la hora. */
    fun momento(hora24: Int): String = when (hora24) {
        in 0..5 -> "de la madrugada"
        in 6..11 -> "de la mañana"
        in 12..19 -> "de la tarde"
        else -> "de la noche"
    }

    /** "tres y cuarto de la tarde", sin prefijo. */
    fun tiempo(hora24: Int, minuto: Int): String {
        require(hora24 in 0..23) { "hora fuera de rango: $hora24" }
        require(minuto in 0..59) { "minuto fuera de rango: $minuto" }
        // A la una se le dice "la una", no "el uno".
        val hora = if (hora12(hora24) == 1) "una" else numero(hora12(hora24))
        val minutos = when (minuto) {
            0 -> "en punto"
            15 -> "y cuarto"
            30 -> "y media"
            else -> "y " + numero(minuto)
        }
        return "$hora $minutos ${momento(hora24)}"
    }

    /**
     * El anuncio completo, con el prefijo que eligió el usuario.
     *
     * El prefijo lo escribe él; la app solo corrige el caso de la una, que es el
     * único donde "Son las" suena mal: "Es la una y cuarto". Si el prefijo no es
     * "Son las", se respeta tal cual.
     */
    fun anuncio(hora24: Int, minuto: Int, prefijo: String): String {
        val cuerpo = tiempo(hora24, minuto)
        val limpio = prefijo.trim()
        if (limpio.isEmpty()) return cuerpo.replaceFirstChar { it.uppercase() }
        val base = if (hora12(hora24) == 1 && limpio.equals("Son las", ignoreCase = true)) {
            "Es la"
        } else {
            limpio
        }
        return "$base $cuerpo"
    }
}
