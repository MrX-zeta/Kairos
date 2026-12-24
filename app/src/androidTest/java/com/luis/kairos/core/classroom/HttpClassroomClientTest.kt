package com.luis.kairos.core.classroom

import com.luis.kairos.core.google.GoogleHttp
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.notebook.HttpNotebookClient
import com.luis.kairos.core.notebook.Notebook
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** En el teléfono: `org.json` no existe en las pruebas unitarias. */
class HttpClassroomClientTest {
    private val sent = mutableListOf<FakeConnection>()
    private val answers = ArrayDeque<Pair<Int, () -> InputStream>>()
    private val http = GoogleHttp { url ->
        val (code, body) = answers.removeFirst()
        FakeConnection(url, code, body).also { sent += it }
    }
    private val client = HttpClassroomClient(http)

    private fun answer(body: String, code: Int = 200) = answers.add(code to { body.byteInputStream() })

    @Test
    fun juntaTodasLasPaginasDeCursosActivos() = runBlocking {
        answer("""{"courses":[{"id":"9","name":"7A-Ética"},{"name":"sin id"},"roto"],"nextPageToken":"a b&c"}""")
        answer("""{"courses":[{"id":"8"},{"id":"9","name":"otra vez"}]}""")
        assertEquals(GoogleResult.Success(listOf(Course("9", "7A-Ética"), Course("8", ""))), client.courses("secreto"))

        val (first, second) = sent.map { it.url.toString() }
        assertEquals(true, first.startsWith("https://classroom.googleapis.com/v1/courses?courseStates=ACTIVE"))
        assertEquals(true, second.endsWith("&pageToken=a+b%26c"))
        assertFalse(first.contains("secreto"))
        assertEquals("Bearer secreto", sent.first().headers["Authorization"])
        assertFalse(sent.first().instanceFollowRedirects)
    }

    @Test
    fun leeLosAnunciosConCamposOpcionales() = runBlocking {
        answer(
            """{"announcements":[
                {"id":"1","text":"Examen el lunes","creationTime":"2026-11-05T14:33:37.551Z"},
                {"id":"2","creationTime":"2026-11-05T14:33:37Z"},
                {"id":"3","text":"sin fecha"},
                {"id":"4","text":"fecha rota","creationTime":"ayer"}]}""",
        )
        val expected = Announcement("1", "Examen el lunes", Instant.parse("2026-11-05T14:33:37.551Z"))
        assertEquals(GoogleResult.Success(listOf(expected)), client.announcements("t", "../7"))
        assertEquals("/v1/courses/..%2F7/announcements", sent.single().url.path)
        assertEquals(true, sent.single().url.query.startsWith("pageSize=20&"))

        answer("{}")
        assertEquals(GoogleResult.Success(emptyList<Announcement>()), client.announcements("t", "7"))
    }

    @Test
    fun cadaErrorTieneSuResultado() = runBlocking {
        val codes = mapOf(
            401 to GoogleResult.Unauthorized,
            403 to GoogleResult.Forbidden(),
            429 to GoogleResult.Unavailable(429),
            500 to GoogleResult.Unavailable(500),
            302 to GoogleResult.Unavailable(302),
        )
        codes.forEach { (code, result) ->
            answer("", code)
            assertEquals("$code", result, client.courses("t"))
        }
        answer("<html>")
        assertEquals(GoogleResult.Unavailable(200), client.courses("t"))
        answer("""{"courses":"${"x".repeat(2 * 1024 * 1024)}"}""")
        assertEquals(GoogleResult.Unavailable(200), client.courses("t"))
        answers.add(200 to { throw IOException() })
        assertEquals(GoogleResult.Offline, client.courses("t"))
    }

    @Test
    fun leeSoloLosCuadernosPropios() = runBlocking {
        answer("""{"notebooks":[{"name":"notebooks/1","displayName":"Redes · Parcial 1"},{"displayName":"sin id"}]}""")
        val expected = listOf(Notebook("notebooks/1", "Redes · Parcial 1"))
        assertEquals(GoogleResult.Success(expected), HttpNotebookClient(http).notebooks("secreto"))
        assertEquals(
            "https://notebook.googleapis.com/v1/notebooks?pageSize=100&filter=notebook.is_owner+%3D+true",
            sent.single().url.toString(),
        )
        assertEquals("GET", sent.single().requestMethod)
    }

    @Test
    fun laCausaDelErrorEsUnaConstanteDeGoogleYNadaMas() = runBlocking {
        val error = { details: String -> """{"error":{"code":403,"message":"de alguien@ejemplo","status":"PERMISSION_DENIED"$details}}""" }
        val reasons = mapOf(
            error(""","details":[{"@type":"x"},{"reason":"WORKSPACE_ACCOUNT_NOT_SUPPORTED"}]""") to "WORKSPACE_ACCOUNT_NOT_SUPPORTED",
            error(""","details":[{"reason":"alguien@ejemplo"}]""") to "PERMISSION_DENIED",
            "<html>" to "",
        )
        reasons.forEach { (body, reason) ->
            answer(body, 403)
            assertEquals(GoogleResult.Forbidden(reason), client.courses("t"))
        }
    }

    @Test
    fun alRevocarElTokenVaEnElCuerpo() = runBlocking {
        answer("{}")
        assertEquals(GoogleResult.Success(Unit), client.revoke("a/b"))
        val request = sent.single()
        assertEquals("https://oauth2.googleapis.com/revoke", request.url.toString())
        assertEquals("POST", request.requestMethod)
        assertEquals("token=a%2Fb", request.body.toString())
    }

    private class FakeConnection(url: URL, private val code: Int, private val answer: () -> InputStream) : HttpURLConnection(url) {
        val headers = mutableMapOf<String, String>()
        val body = ByteArrayOutputStream()

        override fun setRequestProperty(key: String, value: String) {
            headers[key] = value
        }

        override fun getResponseCode() = code
        override fun getInputStream() = answer()
        override fun getErrorStream() = answer()
        override fun getOutputStream() = body
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }
}
