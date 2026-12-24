package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.folded
import com.luis.kairos.core.data.tidy
import java.text.Normalizer
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/** Un examen que anuncia un texto. [excerpt] es la oración que lo dice, recortada. */
data class DetectedExam(val date: LocalDate, val excerpt: String)

const val MAX_EXCERPT_LENGTH = 200

/** Lo más que admite Classroom en un anuncio. */
private const val MAX_ANNOUNCEMENT_LENGTH = 30_000

private const val START = """(?<![\p{L}\p{N}])"""
private const val END = """(?![\p{L}\p{N}])"""

private val WEEKDAYS = listOf("lunes", "martes", "miercoles", "jueves", "viernes", "sabado", "domingo")
private val MONTHS = listOf(
    "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
)

/** Un salto de línea también termina la oración, salvo tras «Fecha del examen:». El punto de «a.m.», no. */
private val SENTENCE_END = Regex("""[!?…]|(?<![:,])\n|(?<!$START[a-z])\.(?=[\s.\]]|$)""")

// Todas buscan en el texto en minúsculas y sin acentos.
private val EXAM = Regex("$START(?:examen|examenes|evaluacion|evaluaciones)$END")
private val DAY_AND_MONTH = Regex("$START(\\d{1,2})\\s+(?:de\\s+)?(${MONTHS.joinToString("|")})(?:\\s+(?:de\\s+|del\\s+)?(\\d{4}))?$END")
private val DAY_SLASH_MONTH = Regex("""(?<![\p{L}\p{N}/])(\d{1,2})/(\d{1,2})(?:/(\d{4}))?(?![\p{L}\p{N}/])""")
private val DAY_AFTER_TOMORROW = Regex("${START}pasado\\s+ma[nñ]ana$END")

// «Por la mañana» no es un día.
private val TOMORROW = Regex("(?<!pasado )(?<!la )(?<!esta )${START}ma[nñ]ana$END")
private val WEEKDAY = Regex(
    "$START(${WEEKDAYS.joinToString("|")})" +
        "(\\s+de\\s+la\\s+(?:(?:proxima|siguiente)\\s+semana|semana\\s+(?:proxima|siguiente|que\\s+viene)))?(?:\\s+(\\d{1,2}))?$END",
)

/** Lo que puede ir entre «jueves» y «29/10» sin que sean dos fechas. */
private val FILLER = Regex("""$START(?:el|del|dia)$END|[^\p{L}\p{N}]""")

private const val MAX_FILLER_LENGTH = 20

/** Más lejos, una fecha sin año suele ser de una que ya pasó. */
private const val MAX_DAYS_WITHOUT_YEAR = 120L

private class Mention(val range: IntRange, val date: LocalDate?)

/**
 * El examen que anuncia [text], publicado el día local [published]. La palabra y la fecha van en la misma
 * oración y gana la fecha más cercana a la palabra. Sin una fecha futura, de aquí a un año, no hay examen.
 */
fun detectExam(text: String, published: LocalDate): DetectedExam? {
    val clean = Normalizer.normalize(text.take(MAX_ANNOUNCEMENT_LENGTH), Normalizer.Form.NFC).replace(Regex("\\s*\n\\s*"), "\n")
    // Letra por letra: las posiciones son las mismas en los dos.
    val plain = clean.folded()
    var start = 0
    for (end in SENTENCE_END.findAll(plain).map { it.range.last + 1 } + plain.length) {
        val sentence = plain.substring(start, end)
        val words = EXAM.findAll(sentence).map { it.range }.toList()
        val mention = if (words.isEmpty()) null else {
            mentions(sentence, published)
                .filter { it.date != null && it.date > published && it.date <= published.plusYears(1) }
                .minByOrNull { date -> words.minOf { distance(it, date.range) } }
        }
        if (mention?.date != null) {
            val first = minOf(mention.range.first, words.minOf { it.first })
            return DetectedExam(mention.date, excerpt(clean.substring(start, end), first))
        }
        start = end
    }
    return null
}

private fun distance(one: IntRange, other: IntRange) = maxOf(one.first - other.last, other.first - one.last)

/** Las fechas de una oración. Una imposible queda sin fecha, para que «lunes 31 de noviembre» no sea un lunes. */
private fun mentions(sentence: String, published: LocalDate): List<Mention> {
    val numbers = DAY_AND_MONTH.findAll(sentence).map { match ->
        val (day, month, year) = match.destructured
        Mention(match.range, dateOf(day.toInt(), MONTHS.indexOf(month) + 1, year.toIntOrNull(), published))
    } + DAY_SLASH_MONTH.findAll(sentence).map { match ->
        val (day, month, year) = match.destructured
        Mention(match.range, dateOf(day.toInt(), month.toInt(), year.toIntOrNull(), published))
    }
    val words = DAY_AFTER_TOMORROW.findAll(sentence).map { Mention(it.range, published.plusDays(2)) } +
        TOMORROW.findAll(sentence).map { Mention(it.range, published.plusDays(1)) } +
        WEEKDAY.findAll(sentence).map { match ->
            val (name, nextWeek, number) = match.destructured
            val day = DayOfWeek.of(WEEKDAYS.indexOf(name) + 1)
            Mention(match.range, weekday(day, nextWeek.isNotEmpty(), number.toIntOrNull(), published))
        }
    val dated = numbers.toList()
    // «Jueves 29/10»: manda el número.
    return dated + words.filter { word -> dated.none { sentence.areTogether(word.range, it.range) } }
}

private fun String.areTogether(one: IntRange, other: IntRange): Boolean {
    val (first, second) = if (one.first <= other.first) one to other else other to one
    if (first.last >= second.first) return true
    return second.first - first.last <= MAX_FILLER_LENGTH && substring(first.last + 1, second.first).replace(FILLER, "").isEmpty()
}

/** Sin [year], la próxima vez que ocurra, si falta poco. */
private fun dateOf(day: Int, month: Int, year: Int?, published: LocalDate): LocalDate? {
    if (month !in 1..12) return null
    fun inYear(year: Int) = YearMonth.of(year, month).let { if (it.isValidDay(day)) it.atDay(day) else null }
    if (year != null) return inYear(year)
    return listOfNotNull(inYear(published.year), inYear(published.year + 1))
        .firstOrNull { it in published..published.plusDays(MAX_DAYS_WITHOUT_YEAR) }
}

/** «El lunes» es el siguiente después de publicado. Con [number], «lunes 16» es ese día si de verdad cae en lunes; si no, era una hora. */
private fun weekday(day: DayOfWeek, nextWeek: Boolean, number: Int?, published: LocalDate): LocalDate {
    if (nextWeek) return published.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(day))
    val numbered = number?.let { (1L..31).map(published::plusDays).firstOrNull { it.dayOfMonth == number } }
    return numbered?.takeIf { it.dayOfWeek == day } ?: published.with(TemporalAdjusters.next(day))
}

/** Si la oración no cabe, empieza donde está lo primero que importa. */
private fun excerpt(sentence: String, first: Int): String {
    val whole = sentence.tidy()
    if (whole.length <= MAX_EXCERPT_LENGTH) return whole
    val cut = sentence.substring(first).tidy()
    if (cut.length <= MAX_EXCERPT_LENGTH) return cut
    // Un emoji son dos letras: no se parte.
    return cut.take(MAX_EXCERPT_LENGTH - 1).dropLastWhile(Char::isHighSurrogate) + "…"
}
