package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.FakeExamSuggestionDao
import com.luis.kairos.core.data.FakePreferences
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassroomConnectionTest {
    private val auth = FakeClassroomAuth()
    private val client = FakeClassroomClient()
    private val store = ClassroomStore(FakePreferences())
    private val dao = FakeExamSuggestionDao()
    private val now = Instant.parse("2026-12-23T15:30:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private var lost = 0
    private val connection =
        ClassroomConnection(auth, client, store, ExamSuggestionRepository(dao, clock), clock) { lost++ }
    private val redes = listOf(Course("1", "Redes"))

    @Test
    fun `al conectar guarda cuando entro`() = runTest {
        auth.answer = AuthResult.Cancelled
        assertEquals(AuthResult.Cancelled, connection.finish(null))
        assertEquals(ClassroomState(), connection.state.first())

        auth.answer = AuthResult.Granted("t")
        connection.finish(null)
        assertEquals(ClassroomState(ClassroomStatus.CONNECTED, authorizedAt = now), connection.state.first())
        assertEquals(emptyList<String>(), client.revoked)
    }

    @Test
    fun `si la escuela no lo permite queda bloqueado`() = runTest {
        client.courses = { ClassroomResult.Forbidden }
        connection.connect()
        assertEquals(ClassroomStatus.BLOCKED, status())
    }

    @Test
    fun `reconectar quita el permiso antes de pedirlo otra vez`() = runTest {
        connect()
        auth.answers += listOf(AuthResult.Granted("viejo"), AuthResult.Incomplete)
        assertEquals(AuthResult.Incomplete, connection.connect())
        assertEquals(listOf("viejo"), client.revoked)
        assertEquals(listOf("viejo"), auth.forgotten)
        // Ya no hay permiso, pero lo quitó la app: no se avisa.
        assertEquals(ClassroomStatus.RECONNECT, status())
        assertEquals(0, lost)
    }

    @Test
    fun `sin internet no cambia nada`() = runTest {
        connect()
        val before = connection.state.first()
        client.revoke = ClassroomResult.Offline
        assertEquals(AuthResult.Offline, connection.connect())
        auth.answer = AuthResult.Offline
        assertEquals(AuthResult.Offline, connection.connect())
        assertEquals(ClassroomResult.Offline, connection.courses())
        assertEquals(before, connection.state.first())
        assertEquals(emptyList<String>(), auth.forgotten)
    }

    @Test
    fun `desconectar borra lo pendiente y dice si falto quitar el acceso`() = runTest {
        connect()
        connection.setDetectExams(false)
        assertTrue(connection.disconnect())
        assertEquals(1, client.revoked.size)
        assertEquals(ClassroomState(detectExams = false), connection.state.first())
        assertEquals(1, dao.cleared)

        connect()
        auth.answer = AuthResult.Offline
        assertFalse(connection.disconnect())
        assertEquals(ClassroomStatus.DISCONNECTED, status())
    }

    @Test
    fun `con un token caducado lo limpia y reintenta una sola vez`() = runTest {
        connect()
        client.courses = { token -> if (token == "t1") ClassroomResult.Unauthorized else ClassroomResult.Success(redes) }
        assertEquals(ClassroomResult.Success(redes), connection.courses())
        assertEquals(listOf("t1"), auth.forgotten)
        assertEquals(0, lost)
    }

    @Test
    fun `si el permiso ya no sirve avisa una sola vez y deja de leer`() = runTest {
        connect()
        client.courses = { ClassroomResult.Unauthorized }
        repeat(2) { assertEquals(ClassroomResult.Unauthorized, connection.courses()) }
        assertEquals(listOf("t1", "t2"), auth.forgotten)
        assertEquals(ClassroomStatus.RECONNECT, status())
        assertEquals(1, lost)
    }

    @Test
    fun `sin conectar no pide nada`() = runTest {
        client.courses = { error("no debía llamar") }
        client.announcements = { error("no debía llamar") }
        assertEquals(ClassroomResult.Unauthorized, connection.courses())
        assertEquals(ClassroomResult.Unauthorized, connection.announcements("1"))
        assertEquals(0, lost)
    }

    private suspend fun connect() {
        auth.answer = null
        store.update { ClassroomState(ClassroomStatus.CONNECTED, authorizedAt = now, detectExams = it.detectExams) }
    }

    private suspend fun status() = connection.state.first().status
}
