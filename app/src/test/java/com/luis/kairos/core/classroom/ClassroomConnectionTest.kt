package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.FakeExamSuggestionDao
import com.luis.kairos.core.data.FakePreferences
import com.luis.kairos.core.google.AuthResult
import com.luis.kairos.core.google.FakeGoogleAuth
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val SCHOOL = "escuela"

class ClassroomConnectionTest {
    private val auth = FakeGoogleAuth()
    private val client = FakeClassroomClient()
    private val store = GoogleStore(FakePreferences())
    private val dao = FakeExamSuggestionDao()
    private val now = Instant.parse("2026-12-23T15:30:00Z")
    private val clock = Clock.fixed(now, ZoneOffset.UTC)
    private var lost = 0
    private var shared = false
    private val connection =
        ClassroomConnection(auth, client, store, ExamSuggestionRepository(dao, clock), clock, { shared }) { lost++ }
    private val redes = listOf(Course("1", "Redes"))

    @Test
    fun `al conectar guarda cuando entro`() = runTest {
        auth.answer = AuthResult.Cancelled
        assertEquals(AuthResult.Cancelled, connection.finish(null, SCHOOL))
        assertEquals(GoogleState(), connection.state.first())

        auth.answer = AuthResult.Granted("t")
        connection.finish(null, SCHOOL)
        assertEquals(GoogleState(GoogleStatus.CONNECTED, SCHOOL, authorizedAt = now), connection.state.first())
        assertEquals(emptyList<String>(), client.revoked)
    }

    @Test
    fun `si la escuela no lo permite queda bloqueado`() = runTest {
        client.courses = { GoogleResult.Forbidden() }
        connection.connect(SCHOOL)
        assertEquals(GoogleStatus.BLOCKED, status())
    }

    @Test
    fun `reconectar quita el permiso antes de pedirlo otra vez`() = runTest {
        connect()
        auth.answers += listOf(AuthResult.Granted("viejo"), AuthResult.Incomplete)
        assertEquals(AuthResult.Incomplete, connection.connect(SCHOOL))
        assertEquals(listOf("viejo"), client.revoked)
        assertEquals(listOf("viejo"), auth.forgotten)
        // Ya no hay permiso, pero lo quitó la app: no se avisa.
        assertEquals(GoogleStatus.RECONNECT, status())
        assertEquals(0, lost)
    }

    @Test
    fun `sin internet no cambia nada`() = runTest {
        connect()
        val before = connection.state.first()
        client.revoke = GoogleResult.Offline
        assertEquals(AuthResult.Offline, connection.connect(SCHOOL))
        auth.answer = AuthResult.Offline
        assertEquals(AuthResult.Offline, connection.connect(SCHOOL))
        assertEquals(GoogleResult.Offline, connection.courses())
        assertEquals(before, connection.state.first())
        assertEquals(emptyList<String>(), auth.forgotten)
    }

    @Test
    fun `desconectar borra lo pendiente y dice si falto quitar el acceso`() = runTest {
        connect()
        connection.setDetectExams(false)
        assertTrue(connection.disconnect())
        assertEquals(1, client.revoked.size)
        assertEquals(GoogleState(detectExams = false), connection.state.first())
        assertEquals(1, dao.cleared)

        connect()
        auth.answer = AuthResult.Offline
        assertFalse(connection.disconnect())
        assertEquals(GoogleStatus.DISCONNECTED, status())
    }

    @Test
    fun `con un token caducado lo limpia y reintenta una sola vez`() = runTest {
        connect()
        client.courses = { token -> if (token == "t1") GoogleResult.Unauthorized else GoogleResult.Success(redes) }
        assertEquals(GoogleResult.Success(redes), connection.courses())
        assertEquals(listOf("t1"), auth.forgotten)
        assertEquals(0, lost)
    }

    @Test
    fun `si el permiso ya no sirve avisa una sola vez y deja de leer`() = runTest {
        connect()
        client.courses = { GoogleResult.Unauthorized }
        repeat(2) { assertEquals(GoogleResult.Unauthorized, connection.courses()) }
        assertEquals(listOf("t1", "t2"), auth.forgotten)
        assertEquals(GoogleStatus.RECONNECT, status())
        assertEquals(1, lost)
    }

    @Test
    fun `sin conectar no pide nada`() = runTest {
        client.courses = { error("no debía llamar") }
        client.announcements = { error("no debía llamar") }
        assertEquals(GoogleResult.Unauthorized, connection.courses())
        assertEquals(GoogleResult.Unauthorized, connection.announcements("1"))
        assertEquals(0, lost)
    }

    @Test
    fun `cada lectura pide el permiso de su cuenta y una conexión vieja sigue sin ella`() = runTest {
        connect()
        connection.courses()
        assertEquals(listOf<String?>(SCHOOL), auth.asked)
        store.update { it.copy(account = null) }
        connection.courses()
        assertEquals(listOf(SCHOOL, null), auth.asked)
        assertEquals(GoogleStatus.CONNECTED, status())
    }

    @Test
    fun `si la otra conexión usa la misma cuenta nunca le quita el permiso`() = runTest {
        connect()
        shared = true
        val before = Instant.parse("2026-12-20T15:30:00Z")
        store.update { it.copy(authorizedAt = before) }
        connection.connect(SCHOOL)
        // Google no volvió a preguntar: la fecha de vencimiento no se mueve.
        assertEquals(before, connection.state.first().authorizedAt)
        assertTrue(connection.disconnect())
        assertEquals(GoogleStatus.DISCONNECTED, status())
        assertEquals(emptyList<String>(), client.revoked)
    }

    private suspend fun connect() {
        auth.answer = null
        store.update { GoogleState(GoogleStatus.CONNECTED, SCHOOL, authorizedAt = now, detectExams = it.detectExams) }
    }

    private suspend fun status() = connection.state.first().status
}
