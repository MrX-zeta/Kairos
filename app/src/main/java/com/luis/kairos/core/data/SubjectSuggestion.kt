package com.luis.kairos.core.data

import java.text.Normalizer
import java.util.Locale

/** `keyword` es la palabra que decidió el color, tal como se escribe; nula si no la hubo o estaba ocupado. */
data class ColorSuggestion(val color: SubjectColor, val keyword: String?)

// El orden es la prioridad: lo específico va antes que lo general.
private val KEYWORDS = listOf(
    "servidores" to SubjectColor.GREEN,
    "linux" to SubjectColor.GREEN,
    "inteligencia artificial" to SubjectColor.VIOLET,
    "ia" to SubjectColor.VIOLET,
    "redes" to SubjectColor.TURQUOISE,
    "seguridad" to SubjectColor.TURQUOISE,
    "nube" to SubjectColor.TURQUOISE,
    "sql" to SubjectColor.BLUE,
    "datos" to SubjectColor.BLUE,
    "electrónica" to SubjectColor.CORAL,
    "hardware" to SubjectColor.CORAL,
    "física" to SubjectColor.CORAL,
    "cálculo" to SubjectColor.AMBER,
    "estadística" to SubjectColor.AMBER,
    "álgebra" to SubjectColor.AMBER,
    "idiomas" to SubjectColor.PINK,
    "software" to SubjectColor.VIOLET,
    "programación" to SubjectColor.VIOLET,
    "comunicación" to SubjectColor.PINK,
    "diseño" to SubjectColor.PINK,
    "análisis" to SubjectColor.BLUE,
    "sistemas" to SubjectColor.GREEN,
    "ética" to SubjectColor.OLIVE,
    "proyectos" to SubjectColor.OLIVE,
    "gestión" to SubjectColor.OLIVE,
    "administración" to SubjectColor.OLIVE,
)

private val CONNECTORS = setOf("a", "al", "con", "de", "del", "e", "el", "en", "la", "las", "los", "para", "por", "y")

private fun String.plain(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

private fun String.words(): List<String> = split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

/** Si el color sugerido está ocupado, el siguiente libre; si los ocho lo están, el sugerido. */
fun suggestColor(name: String, taken: Set<SubjectColor>): ColorSuggestion {
    val text = name.plain().words().joinToString(" ", " ", " ")
    val match = KEYWORDS.firstOrNull { (keyword, _) -> " ${keyword.plain()} " in text }
    val wanted = match?.second ?: SubjectColor.entries.first()
    val colors = SubjectColor.entries
    val free = colors.indices.map { colors[(wanted.ordinal + it) % colors.size] }.firstOrNull { it !in taken }
    val color = free ?: wanted
    return ColorSuggestion(color, match?.first?.takeIf { color == wanted })
}

/** Dos letras, como un elemento: iniciales de las dos primeras palabras o el principio de la única. */
fun suggestSymbol(name: String): String {
    val plain = name.plain()
    if (" inteligencia artificial " in plain.words().joinToString(" ", " ", " ")) return "IA"
    val words = plain.words().filter { it.first().isLetter() && it !in CONNECTORS }
    val letters = when (words.size) {
        0 -> ""
        1 -> words[0].filter(Char::isLetter).take(2)
        else -> "${words[0][0]}${words[1][0]}"
    }
    return letters.replaceFirstChar { it.uppercase(Locale.ROOT) }
}
