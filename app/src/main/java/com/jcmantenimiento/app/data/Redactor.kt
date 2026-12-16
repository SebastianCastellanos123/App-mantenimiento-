package com.jcmantenimiento.app.data

import java.text.Normalizer

/**
 * Pasa lo que el papá dice ("hoy instalé un bombillo en el salón 5") a como lo escribe en
 * sus cotizaciones ("Suministro e instalación de bombillo en el salón 5"). Sin IA: un
 * diccionario de verbos sacado de sus 606 trabajos cotizados, más la búsqueda en su lista
 * de precios para proponerle sus propias descripciones con el precio que ya cobró.
 */
object Redactor {

    data class Propuesta(val descripcion: String, val cantidad: Double)

    /** Formas en que lo dice -> cómo empieza el ítem en sus cotizaciones. */
    private val verbos: List<Pair<List<String>, String>> = listOf(
        listOf("instale", "instalamos", "instalando", "instalar", "instalado", "puse", "pusimos", "poniendo", "coloque", "colocamos", "colocando", "monte", "montamos")
            to "Suministro e instalación de",
        listOf("cambie", "cambiamos", "cambiando", "cambiar", "reemplace", "reemplazamos", "remplace") to "Cambio de",
        listOf("repare", "reparamos", "reparando", "reparar") to "Reparar",
        listOf("arregle", "arreglamos", "arreglando", "arreglar") to "Arreglo de",
        listOf("solde", "soldamos", "soldando", "soldar") to "Soldar",
        listOf("pinte", "pintamos", "pintando", "pintar") to "Aplicar pintura a 2 manos en",
        listOf("destape", "destapamos", "destapando", "destapar") to "Destapar",
        listOf("limpie", "limpiamos", "limpiando", "limpiar", "lave", "lavamos") to "Limpieza de",
        listOf("resane", "resanamos", "resanando", "resanar") to "Resanar",
        listOf("desmonte", "desmontamos", "desmontando", "desmontar", "quite", "quitamos", "retire", "retiramos") to "Desmontar",
        listOf("impermeabilice", "impermeabilizamos", "impermeabilizando", "impermeabilizar") to "Impermeabilizar",
        listOf("revise", "revisamos", "revisando", "revisar") to "Mantenimiento preventivo y correctivo de",
        listOf("elabore", "elaboramos", "fabrique", "fabricamos", "hice", "hicimos") to "Elaboración de",
        listOf("suministre", "suministramos", "lleve", "llevamos", "compre", "compramos", "entregue") to "Suministro de",
        listOf("lije", "lijamos", "lijando", "lijar") to "Lijar",
        listOf("reforce", "reforzamos", "reforzar") to "Reforzar",
        listOf("adecue", "adecuamos", "adecuar") to "Adecuación de",
        listOf("demarque", "demarcamos", "demarcar") to "Demarcación con pintura de",
        listOf("asegure", "aseguramos", "asegurar") to "Asegurar",
        listOf("nivele", "nivelamos", "nivelar") to "Nivelar",
    )
    private val formaAVerbo: Map<String, String> = verbos.flatMap { (formas, frase) -> formas.map { it to frase } }.toMap()

    /** "mantenimiento a/de ..." también es frecuente dicho tal cual. */
    private val relleno = setOf("hoy", "ya", "yo", "se", "le", "les", "me", "nos", "tambien", "luego", "despues", "entonces",
        "y", "pues", "bueno", "acabo", "acabamos", "de", "estoy", "estamos", "termine", "terminamos")
    private val articulos = setOf("un", "una", "unos", "unas", "el", "la", "los", "las", "lo")
    private val numeros = mapOf("un" to 1, "una" to 1, "uno" to 1, "dos" to 2, "tres" to 3, "cuatro" to 4, "cinco" to 5,
        "seis" to 6, "siete" to 7, "ocho" to 8, "nueve" to 9, "diez" to 10, "doce" to 12, "quince" to 15, "veinte" to 20)

    fun sinTildes(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()

    /** Una nota puede traer varios trabajos: "cambié 2 chapas y pinté la puerta". */
    fun separar(frase: String): List<String> {
        val partes = frase.split(Regex("[.;\\n]+")).flatMap { p ->
            val palabras = p.trim().split(Regex("\\s+"))
            val trozos = mutableListOf(mutableListOf<String>())
            palabras.forEachIndexed { i, w ->
                val siguiente = palabras.getOrNull(i + 1)?.let(::sinTildes)?.trim(',', '.')
                if ((sinTildes(w) == "y" || w.endsWith(",")) && siguiente != null && siguiente in formaAVerbo && trozos.last().isNotEmpty()) {
                    if (w.endsWith(",")) trozos.last().add(w.trimEnd(','))
                    trozos.add(mutableListOf())
                } else trozos.last().add(w)
            }
            trozos.map { it.joinToString(" ") }
        }
        return partes.map { it.trim() }.filter { it.length > 2 }
    }

    fun formal(frase: String): Propuesta {
        val palabras = frase.trim().trimEnd('.').split(Regex("\\s+")).toMutableList()
        // Quitar "hoy", "ya", "le", etc. antes del verbo.
        while (palabras.size > 1 && sinTildes(palabras[0]).trim(',') in relleno && sinTildes(palabras[0]).trim(',') !in formaAVerbo) palabras.removeAt(0)
        val clave = palabras.firstOrNull()?.let { sinTildes(it).trim(',') } ?: return Propuesta(frase.trim(), 1.0)
        var inicio = formaAVerbo[clave]
        if (inicio == null) {
            // Si ya empieza como él escribe ("mantenimiento...", "suministro..."), se deja igual.
            return Propuesta(frase.trim().replaceFirstChar(Char::uppercase), 1.0)
        }
        palabras.removeAt(0)
        // Pronombres pegados al verbo: "le cambié", "les puse" ya se quitaron; "cambiamos le" no aplica.
        var cantidad = 1.0
        var unidad = ""
        palabras.firstOrNull()?.let { w ->
            val n = sinTildes(w).trim(',')
            val num = n.replace(',', '.').toDoubleOrNull() ?: numeros[n]?.toDouble()
            if (num != null && palabras.size > 1) {
                cantidad = num; palabras.removeAt(0)
                // "40 metros (cuadrados) de pared" -> M2 ...; "12 metros lineales de canal" -> ML ...
                val u1 = palabras.getOrNull(0)?.let(::sinTildes).orEmpty()
                val u2 = palabras.getOrNull(1)?.let(::sinTildes).orEmpty()
                val esPintura = inicio!!.startsWith("Aplicar pintura")
                when {
                    u1 in setOf("m2", "mts2", "metros2") -> { unidad = "M2"; palabras.removeAt(0) }
                    u1 in setOf("metros", "mts", "metro") && u2 in setOf("cuadrados", "cuadrado") -> { unidad = "M2"; repeat(2) { palabras.removeAt(0) } }
                    u1 in setOf("metros", "mts", "metro") && u2 in setOf("lineales", "lineal") -> { unidad = "ML"; repeat(2) { palabras.removeAt(0) } }
                    u1 == "ml" -> { unidad = "ML"; palabras.removeAt(0) }
                    u1 in setOf("metros", "mts", "metro") -> { unidad = if (esPintura) "M2" else "ML"; palabras.removeAt(0) }
                }
                if (unidad.isNotEmpty() && palabras.firstOrNull()?.let(::sinTildes) == "de") palabras.removeAt(0)
            } else if (n in articulos && !inicio!!.endsWith(" en")) palabras.removeAt(0)
        }
        if (unidad.isNotEmpty()) inicio = "$unidad ${inicio!!.replaceFirstChar(Char::lowercase)}"
        if (inicio.endsWith(" en") && palabras.firstOrNull()?.let { sinTildes(it) } == "en") palabras.removeAt(0)
        val resto = palabras.joinToString(" ").trim().trimEnd(',')
        if (resto.isBlank()) return Propuesta(inicio, cantidad)
        return Propuesta("$inicio $resto", cantidad)
    }

    // ---------- Búsqueda en su lista de precios ----------

    private val genericas = setOf("suministro", "instalacion", "suministrar", "instalar", "cambio", "reparar", "reparacion",
        "arreglo", "arreglar", "soldar", "aplicar", "pintura", "manos", "destapar", "limpieza", "resanar", "desmontar",
        "mantenimiento", "preventivo", "correctivo", "elaboracion", "salon", "salones", "aula", "aulas", "piso", "bloque",
        "para", "con", "del", "los", "las", "una", "uno", "que", "por", "sus", "este", "esta", "colegio", "institucion",
        "area", "zona", "parte", "sede", "segundo", "primer", "tercer", "2do", "1er", "3er")

    private fun clavesDe(s: String) = sinTildes(s).split(Regex("[^a-z0-9ñ]+"))
        .filter { it.length >= 4 && it !in genericas }
        .map { if (it.length > 5 && it.endsWith("es")) it.dropLast(2) else if (it.length > 4 && it.endsWith("s")) it.dropLast(1) else it }
        .toSet()

    /** Los trabajos de su lista que más se parecen a lo que escribió, del más parecido al menos. */
    fun parecidos(texto: String, precios: List<ItemPrecio>, max: Int = 4): List<ItemPrecio> {
        val buscadas = clavesDe(texto)
        if (buscadas.isEmpty()) return emptyList()
        return precios.asSequence()
            .map { p -> p to clavesDe(p.descripcion).count { k -> buscadas.any { b -> k.startsWith(b) || b.startsWith(k) } } }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<ItemPrecio, Int>> { it.second }.thenBy { it.first.descripcion.length })
            .map { it.first }
            .filter { sinTildes(it.descripcion).trim() != sinTildes(texto).trim() }
            .take(max).toList()
    }
}
