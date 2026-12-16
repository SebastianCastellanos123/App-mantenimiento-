package com.jcmantenimiento.app.excel

/** 5090000 -> "Cinco millones noventa mil", como se escribe en las cuentas de cobro. */
object NumeroEnLetras {
    private val unidades = listOf("", "uno", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve",
        "diez", "once", "doce", "trece", "catorce", "quince", "dieciséis", "diecisiete", "dieciocho", "diecinueve",
        "veinte", "veintiuno", "veintidós", "veintitrés", "veinticuatro", "veinticinco", "veintiséis", "veintisiete",
        "veintiocho", "veintinueve")
    private val decenas = listOf("", "", "", "treinta", "cuarenta", "cincuenta", "sesenta", "setenta", "ochenta", "noventa")
    private val centenas = listOf("", "ciento", "doscientos", "trescientos", "cuatrocientos", "quinientos",
        "seiscientos", "setecientos", "ochocientos", "novecientos")

    fun pesos(valor: Long): String {
        if (valor == 0L) return "Cero"
        return convertir(valor).trim().replace(Regex("\\s+"), " ").replaceFirstChar(Char::uppercase)
    }

    private fun convertir(n: Long): String = when {
        n >= 1_000_000_000_000 -> {
            val b = n / 1_000_000_000_000
            (if (b == 1L) "un billón" else "${apocopar(convertir(b))} billones") + " " + convertir(n % 1_000_000_000_000)
        }
        n >= 1_000_000 -> {
            val m = n / 1_000_000
            (if (m == 1L) "un millón" else "${apocopar(convertir(m))} millones") + " " + convertir(n % 1_000_000)
        }
        n >= 1000 -> {
            val k = n / 1000
            (if (k == 1L) "mil" else "${apocopar(convertir(k))} mil") + " " + convertir(n % 1000)
        }
        else -> menorDeMil(n.toInt())
    }

    private fun menorDeMil(n: Int): String {
        if (n == 0) return ""
        if (n == 100) return "cien"
        val c = n / 100; val r = n % 100
        val resto = when {
            r < 30 -> unidades[r]
            r % 10 == 0 -> decenas[r / 10]
            else -> "${decenas[r / 10]} y ${unidades[r % 10]}"
        }
        return "${centenas[c]} $resto"
    }

    /** "veintiuno mil" -> "veintiún mil", "uno millones" no ocurre (se trata aparte). */
    private fun apocopar(t: String) = t.trim()
        .replace(Regex("veintiuno$"), "veintiún")
        .replace(Regex("(\\s|^)uno$"), "$1un")
}
