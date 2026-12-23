package com.luis.kairos.core.data

import com.luis.kairos.core.database.SearchRecentDao
import com.luis.kairos.core.database.SearchRecentEntity
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchRepositoryTest {
    private val servers = subject("Administración de servidores", "Mtro. Luis Peña")
    private val computing = subject("Informática", "Mtra. Elena Ríos")
    private val networks = subject("Redes", null)

    @Test
    fun `encuentra sin acentos por nombre y por profesor`() {
        assertEquals(listOf("Informática"), search("informatica"))
        assertEquals(listOf("Informática"), search("RIOS"))
        assertEquals(listOf("Administración de servidores"), search(" luis   peña "))
    }

    @Test
    fun `la enie no es una ene`() {
        assertEquals(emptyList<String>(), search("pena"))
        assertEquals(listOf("Año nuevo"), search("AÑO", listOf(subject("Año nuevo"), subject("Piano"))))
        assertEquals(listOf("Piano"), search("ano", listOf(subject("Año nuevo"), subject("Piano"))))
    }

    @Test
    fun `primero lo que empieza una palabra y luego lo que solo lo contiene`() {
        val subjects = listOf(subject("Conservación"), servers, subject("Series"), subject("Bases", "Ana Serna"))
        assertEquals(
            listOf("Administración de servidores", "Series", "Bases", "Examen de Series", "Conservación"),
            search("ser", subjects, listOf(exam(subject("Series")))),
        )
    }

    @Test
    fun `un examen sale por su materia y no por el profesor`() {
        val exams = listOf(exam(computing), exam(networks))
        assertEquals(listOf("Informática", "Examen de Informática"), search("info", exams = exams))
        assertEquals(listOf("Informática"), search("elena", exams = exams))
    }

    @Test
    fun `un examen tambien sale por su titulo`() {
        val exams = listOf(exam(computing), exam(networks))
        assertEquals(listOf("Examen de Informática", "Examen de Redes"), search("examen", exams = exams))
        assertEquals(listOf("Examen de Informática"), search("EXAMEN de informatica", exams = exams))
    }

    @Test
    fun `sin texto no hay resultados y los comodines son texto`() {
        listOf("", "   ", "%", "_", "%red%").forEach { assertEquals(emptyList<String>(), search(it)) }
        assertEquals(listOf("Meta 100%"), search("0%", listOf(networks, subject("Meta 100%"))))
        assertEquals(listOf("a_b"), search("_", listOf(networks, subject("a_b"))))
    }

    @Test
    fun `los resultados tienen tope`() {
        assertEquals(20, search("materia", List(30) { subject("Materia $it") }).size)
    }

    @Test
    fun `la busqueda sigue los cambios de materias`() = runTest {
        val subjects = MutableStateFlow(listOf(networks))
        val search = SearchRepository(subjects, flowOf(emptyList()), FakeRecentDao(), clock) { it }
        val results = search.search("info")
        assertEquals(emptyList<SearchResult>(), results.first())
        subjects.value += computing
        assertEquals(listOf(SearchResult.OfSubject(computing)), results.first())
    }

    @Test
    fun `quedan las ultimas ocho con la mas nueva primero`() = runTest {
        val search = recents()
        (1..10).forEach { search.remember("Tema $it") }
        assertEquals((10 downTo 3).map { "Tema $it" }, search.recents.first())
    }

    @Test
    fun `una repetida sube con su forma nueva y sin ocupar otro lugar`() = runTest {
        val search = recents()
        (1..7).forEach { search.remember("Tema $it") }
        search.remember("calculo")
        search.remember("Tema 1")
        search.remember("  Cálculo ")
        search.remember("   ")
        val expected = listOf("Cálculo", "Tema 1") + (7 downTo 2).map { "Tema $it" }
        assertEquals(expected, search.recents.first())
    }

    @Test
    fun `se quita una o se borran todas`() = runTest {
        val search = recents()
        listOf("Redes", "Cálculo", "Web").forEach { search.remember(it) }
        search.forget("Cálculo")
        assertEquals(listOf("Web", "Redes"), search.recents.first())
        search.clearRecents()
        assertEquals(emptyList<String>(), search.recents.first())
    }

    private fun search(
        query: String,
        subjects: List<Subject> = listOf(servers, computing, networks),
        exams: List<UpcomingExam> = emptyList(),
    ) = searchIn(query, subjects, exams) { "Examen de $it" }.map {
        when (it) {
            is SearchResult.OfSubject -> it.subject.name
            is SearchResult.OfExam -> it.title
        }
    }

    private fun recents() = SearchRepository(flowOf(emptyList()), flowOf(emptyList()), FakeRecentDao(), clock) { it }

    private fun subject(name: String, teacher: String? = null) =
        Subject(name = name, symbol = "Aa", color = SubjectColor.BLUE, teacher = teacher)

    private fun exam(subject: Subject) = UpcomingExam(Exam(subject = subject, date = LocalDate.of(2027, 1, 18)), 26)

    /** Avanza un milisegundo en cada consulta. */
    private val clock = object : Clock() {
        private var now = 0L
        override fun instant(): Instant = Instant.ofEpochMilli(++now)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = error("no se usa")
    }

    private class FakeRecentDao : SearchRecentDao {
        private val rows = MutableStateFlow(emptyList<SearchRecentEntity>())

        override fun observeAll() = rows.map { rows -> rows.sortedByDescending { it.usedAt }.map { it.query } }

        override suspend fun upsert(recent: SearchRecentEntity) =
            rows.update { rows -> rows.filter { it.query != recent.query } + recent }

        override suspend fun delete(queries: List<String>) =
            rows.update { rows -> rows.filter { it.query !in queries } }

        override suspend fun deleteAll() = rows.update { emptyList() }
    }
}
