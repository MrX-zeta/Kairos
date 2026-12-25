package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.FakeExamSuggestionDao
import com.luis.kairos.core.data.FakePreferences
import com.luis.kairos.core.google.FakeGoogleAuth
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassroomSyncTest {
    private val now = Instant.parse("2026-11-05T16:00:00Z")
    private val clock = Clock.fixed(now, ZoneId.of("America/Mexico_City"))
    private val dao = FakeExamSuggestionDao()
    private val suggestions = ExamSuggestionRepository(dao, clock)
    private val client = FakeClassroomClient()
    private val store = GoogleStore(FakePreferences())
    private val connection = ClassroomConnection(FakeGoogleAuth(), client, store, suggestions, clock) {}
    private val links = MutableStateFlow(mapOf("c1" to 5L))
    private val notices = mutableListOf<List<LocalDate>>()
    private var visible = false
    private val sync = ClassroomSync(connection, links, suggestions, clock, { visible }) { found -> notices += found.map { it.date } }

    /** Los anuncios de cada curso: id, días desde que se publicó y texto. */
    private var board = mapOf("c1" to listOf(Triple("1", 0L, "El examen será el 10 de noviembre")))

    init {
        client.announcements = { course ->
            GoogleResult.Success(
                board[course].orEmpty().map { (id, ago, text) -> Announcement(id, text, now - Duration.ofDays(ago)) },
            )
        }
    }

    @Test
    fun `propone una sola vez y avisa una sola vez`() = runTest {
        connect()
        assertEquals(GoogleResult.Success(1), sync.sync())
        assertEquals(GoogleResult.Success(0), sync.sync())
        assertEquals(listOf(listOf(date("2026-11-10"))), notices)
        val suggestion = pending().single()
        assertEquals("c1/1", suggestion.announcementId)
        assertEquals(date("2026-11-05"), suggestion.published)
        assertEquals(now, connection.state.first().checkedAt)
    }

    @Test
    fun `a mano y con la app a la vista no notifica`() = runTest {
        connect()
        visible = true
        assertEquals(GoogleResult.Success(1), sync.sync(byHand = true))
        assertEquals(emptyList<List<LocalDate>>(), notices)

        board = mapOf("c1" to listOf(Triple("2", 0L, "El examen será el 11 de noviembre")))
        visible = false
        sync.sync(byHand = true)
        assertEquals(1, notices.size)

        // La automática avisa siempre: en la pantalla nadie lo dice.
        board = mapOf("c1" to listOf(Triple("3", 0L, "El examen será el 12 de noviembre")))
        visible = true
        sync.sync()
        assertEquals(2, notices.size)
    }

    @Test
    fun `solo cuentan los ultimos treinta dias`() = runTest {
        connect()
        board = mapOf(
            "c1" to listOf(
                Triple("viejo", 31L, "El examen será el 10 de noviembre"),
                Triple("dentro", 29L, "El examen será el 12 de noviembre"),
            ),
        )
        sync.sync()
        assertEquals(listOf(date("2026-11-12")), pending().map { it.date })
    }

    @Test
    fun `un anuncio pendiente que se edita se actualiza y uno decidido no vuelve`() = runTest {
        connect()
        sync.sync()
        board = mapOf("c1" to listOf(Triple("1", 0L, "El examen se mueve al 12 de noviembre")))
        assertEquals(GoogleResult.Success(0), sync.sync())
        assertEquals(date("2026-11-12"), pending().single().date)

        board = mapOf("c1" to listOf(Triple("1", 0L, "Traigan su libro")))
        sync.sync()
        assertEquals(emptyList<ExamSuggestion>(), pending())

        board = mapOf("c1" to listOf(Triple("2", 0L, "El examen será el 12 de noviembre")))
        sync.sync()
        suggestions.dismiss(pending().single())
        assertNull(dao.rows.value.getValue("c1/2").excerpt)
        board = mapOf(
            "c1" to listOf(
                Triple("2", 0L, "El examen será el 13 de noviembre"),
                Triple("3", 0L, "Recuerden: examen el 12 de noviembre"),
            ),
        )
        assertEquals(GoogleResult.Success(0), sync.sync())
        assertEquals(emptyList<ExamSuggestion>(), pending())
        assertEquals(2, notices.size)
    }

    @Test
    fun `no propone un examen que ya existe ni el mismo de dos anuncios`() = runTest {
        connect()
        dao.exams += 5L to date("2026-11-10").toEpochDay()
        board = mapOf(
            "c1" to listOf(
                Triple("1", 0L, "El examen será el 10 de noviembre"),
                Triple("2", 0L, "El examen será el 12 de noviembre"),
                Triple("3", 1L, "Examen: 12 de noviembre"),
            ),
        )
        assertEquals(GoogleResult.Success(1), sync.sync())
        assertEquals(listOf(date("2026-11-12")), pending().map { it.date })
    }

    @Test
    fun `un curso sin permiso se salta y una falla deja lo demas para despues`() = runTest {
        connect()
        links.value = linkedMapOf("x" to 4L, "c1" to 5L)
        val read = client.announcements
        client.announcements = { if (it == "x") GoogleResult.Forbidden() else read(it) }
        assertEquals(GoogleResult.Success(1), sync.sync())

        client.announcements = { GoogleResult.Unavailable(500) }
        assertEquals(GoogleResult.Unavailable(500), sync.sync())
        assertEquals(1, pending().size)
        assertEquals(GoogleStatus.CONNECTED, connection.state.first().status)
    }

    @Test
    fun `sin detectar no lee nada, y si se desconecta a la mitad no queda nada`() = runTest {
        connect()
        connection.setDetectExams(false)
        val read = client.announcements
        client.announcements = { error("no debía leer") }
        assertEquals(GoogleResult.Success(0), sync.sync())

        connection.setDetectExams(true)
        links.value = linkedMapOf("c1" to 5L, "c2" to 6L)
        client.announcements = { course ->
            if (course == "c2") runBlocking { store.update { GoogleState() } }
            read(course)
        }
        sync.sync()
        assertEquals(emptyList<ExamSuggestion>(), pending())
        assertEquals(emptyList<List<LocalDate>>(), notices)
    }

    private suspend fun connect() = store.update { it.copy(status = GoogleStatus.CONNECTED, authorizedAt = now) }
    private suspend fun pending() = suggestions.pending.first()
    private fun date(text: String) = LocalDate.parse(text)
}
