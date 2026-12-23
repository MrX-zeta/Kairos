package com.luis.kairos.core.data

import com.luis.kairos.core.database.SearchRecentDao
import com.luis.kairos.core.database.SearchRecentEntity
import java.text.Normalizer
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

private const val MAX_RESULTS = 20
private const val MAX_RECENTS = 8

sealed interface SearchResult {
    data class OfSubject(val subject: Subject) : SearchResult
    /** [title] es como se lee en la lista: «Examen de Redes». */
    data class OfExam(val upcoming: UpcomingExam, val title: String) : SearchResult
}

class SearchRepository(
    private val subjects: Flow<List<Subject>>,
    private val upcoming: Flow<List<UpcomingExam>>,
    private val dao: SearchRecentDao,
    private val clock: Clock,
    private val examTitle: (subject: String) -> String,
) {
    /** Las últimas 8, la más nueva primero. */
    val recents: Flow<List<String>> = dao.observeAll()

    /** Materias por nombre y profesor, y exámenes próximos por su título. Sin texto no hay resultados. */
    // atajo: revisa todo en memoria, porque SQLite no ignora acentos; cambiar a consulta si pasan de cientos
    fun search(query: String): Flow<List<SearchResult>> =
        combine(subjects, upcoming) { subjects, exams -> searchIn(query, subjects, exams, examTitle) }

    /** Si ya estaba, aunque cambien mayúsculas, acentos o espacios, sube con la forma nueva. */
    suspend fun remember(query: String) {
        val wanted = query.toQuery()
        if (wanted.isEmpty()) return
        val saved = dao.observeAll().first()
        val kept = saved.filter { it.folded() != wanted.folded() }.take(MAX_RECENTS - 1)
        dao.replace(saved - kept.toSet(), SearchRecentEntity(wanted, clock.millis()))
    }

    suspend fun forget(query: String) = dao.delete(listOf(query))

    suspend fun clearRecents() = dao.deleteAll()
}

/** Primero lo que empieza una palabra con lo escrito y luego lo que solo lo contiene; materias antes que exámenes. */
internal fun searchIn(
    query: String,
    subjects: List<Subject>,
    exams: List<UpcomingExam>,
    examTitle: (subject: String) -> String,
): List<SearchResult> {
    val candidates = subjects.map { SearchResult.OfSubject(it) to listOfNotNull(it.name, it.teacher) } +
        exams.map {
            val title = examTitle(it.exam.subject.name)
            SearchResult.OfExam(it, title) to listOf(title)
        }
    val (starts, contains) = candidates.mapNotNull { (result, texts) ->
        val matches = texts.mapNotNull { text -> matchRange(text, query)?.let { text.startsWordAt(it.first) } }
        if (matches.isEmpty()) null else result to matches.any { it }
    }.partition { (_, startsWord) -> startsWord }
    return (starts + contains).map { it.first }.take(MAX_RESULTS)
}

/**
 * Dónde coincide, sin distinguir acentos ni mayúsculas; prefiere el principio de una palabra.
 * La usan la búsqueda y la negrita, para que siempre digan lo mismo.
 */
fun matchRange(text: String, query: String): IntRange? {
    val wanted = query.toQuery().folded()
    if (wanted.isEmpty()) return null
    val plain = text.folded()
    val matches = plain.indices.filter { plain.startsWith(wanted, it) }
    val start = matches.firstOrNull(plain::startsWordAt) ?: matches.firstOrNull() ?: return null
    return start until start + wanted.length
}

private fun String.toQuery(): String = tidy().take(MAX_TEXT_LENGTH).trim()

private fun String.startsWordAt(index: Int): Boolean = index == 0 || !this[index - 1].isLetterOrDigit()

// Letra por letra: así las posiciones del texto sin acentos son las mismas que las del original.
private fun String.folded(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
    .map(Char::lowercaseChar)
    // La «ñ» es otra letra, no una «n» con acento.
    .map { if (it == 'ñ') it else Normalizer.normalize(it.toString(), Normalizer.Form.NFD).first() }
    .joinToString("")
