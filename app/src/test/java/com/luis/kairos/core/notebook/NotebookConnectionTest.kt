package com.luis.kairos.core.notebook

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
import org.junit.Test

class NotebookConnectionTest {
    private val auth = FakeGoogleAuth()
    private val client = FakeNotebookClient()
    private val now = Instant.parse("2026-12-23T15:30:00Z")
    private var shared = false
    private val connection = NotebookConnection(
        auth,
        client,
        GoogleStore(FakePreferences()),
        Clock.fixed(now, ZoneOffset.UTC),
        { shared },
        onLost = {},
    )

    @Test
    fun `al conectar lee los cuadernos y recuerda la cuenta`() = runTest {
        assertEquals(AuthResult.Cancelled, connection.finish(null, "personal"))
        assertEquals(GoogleState(), connection.state.first())

        auth.answer = AuthResult.Granted("t1")
        connection.finish(null, "personal")
        assertEquals(GoogleState(GoogleStatus.CONNECTED, "personal", now), connection.state.first())
        assertEquals(listOf("t1"), client.read)
    }

    @Test
    fun `una cuenta que no sirve no se conecta, lo dice y devuelve el permiso`() = runTest {
        auth.answer = AuthResult.Granted("t")
        val school = GoogleResult.Forbidden("WORKSPACE_ACCOUNT_NOT_SUPPORTED")
        client.notebooks = school
        assertEquals(AuthResult.Refused(school), connection.finish(null, "escuela"))
        assertEquals(GoogleState(), connection.state.first())
        assertEquals(listOf("t"), client.revoked)

        // Si es la de Classroom, quitarle el permiso lo desconectaría.
        shared = true
        connection.finish(null, "escuela")
        assertEquals(listOf("t"), client.revoked)
    }

    @Test
    fun `sin haber abierto Gemini Notebook o sin internet tampoco queda conectada`() = runTest {
        auth.answer = AuthResult.Granted("t")
        listOf(GoogleResult.Unavailable(404, "NOT_FOUND"), GoogleResult.Offline).forEach {
            client.notebooks = it
            assertEquals(AuthResult.Refused(it), connection.finish(null, "personal"))
            assertEquals(GoogleStatus.DISCONNECTED, connection.state.first().status)
        }
    }

    @Test
    fun `desconectar conserva lo elegido sobre el wifi`() = runTest {
        connection.setWifiOnly(true)
        auth.answer = AuthResult.Granted("t")
        connection.finish(null, "personal")
        connection.disconnect()
        assertEquals(GoogleState(wifiOnly = true), connection.state.first())
    }
}
