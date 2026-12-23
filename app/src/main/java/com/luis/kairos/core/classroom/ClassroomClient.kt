package com.luis.kairos.core.classroom

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.DateTimeException
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

data class Course(val id: String, val name: String)

data class Announcement(val id: String, val text: String, val publishedAt: Instant)

sealed interface ClassroomResult<out T> {
    data class Success<T>(val value: T) : ClassroomResult<T>

    sealed interface Failure : ClassroomResult<Nothing>

    /** Google ya no acepta ese token. */
    data object Unauthorized : Failure

    /** Sin permiso para ese curso o, si es para todos, porque la escuela lo bloquea. */
    data object Forbidden : Failure

    /** No hubo respuesta: casi siempre, sin internet. */
    data object Offline : Failure

    /** Google respondió otra cosa. Se intenta en la siguiente revisión. */
    data object Unavailable : Failure
}

/** Lo que Kairos lee de Classroom. */
interface ClassroomClient {
    /** Los cursos activos, del más nuevo al más viejo. */
    suspend fun courses(token: String): ClassroomResult<List<Course>>

    /** Los últimos anuncios del tablón. */
    suspend fun announcements(token: String, courseId: String): ClassroomResult<List<Announcement>>

    /** Quita el permiso de Kairos en la cuenta. */
    suspend fun revoke(token: String): ClassroomResult<Unit>
}

private const val API = "https://classroom.googleapis.com/v1/"
private const val REVOKE = "https://oauth2.googleapis.com/revoke"
private const val TIMEOUT_MS = 15_000
private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

/** Nadie tiene tantos cursos: corta una respuesta que nunca termine de paginar. */
private const val MAX_PAGES = 20

/** Nada de esto se escribe en Logcat: ni el token ni lo que responde Google. */
class HttpClassroomClient(
    private val open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection },
) : ClassroomClient {
    override suspend fun courses(token: String): ClassroomResult<List<Course>> {
        val courses = mutableListOf<Course>()
        var page = ""
        repeat(MAX_PAGES) {
            val query = "courses?courseStates=ACTIVE&pageSize=100&fields=nextPageToken,courses(id,name)"
            val response = get(if (page.isEmpty()) query else "$query&pageToken=${page.encoded()}", token) { json ->
                json.optString("nextPageToken") to json.items("courses") {
                    Course(it.optString("id"), it.optString("name")).takeIf { course -> course.id.isNotEmpty() }
                }
            }
            val (next, found) = when (response) {
                is ClassroomResult.Success -> response.value
                is ClassroomResult.Failure -> return response
            }
            courses += found
            if (next.isEmpty()) return ClassroomResult.Success(courses.distinctBy(Course::id))
            page = next
        }
        return ClassroomResult.Success(courses.distinctBy(Course::id))
    }

    override suspend fun announcements(token: String, courseId: String): ClassroomResult<List<Announcement>> =
        get("courses/${courseId.encoded()}/announcements?pageSize=20&fields=announcements(id,text,creationTime)", token) { json ->
            json.items("announcements") {
                val id = it.optString("id")
                // Uno sin texto, solo con archivos, no puede anunciar un examen.
                val text = it.optString("text")
                val publishedAt = it.optString("creationTime").toInstant()
                if (id.isEmpty() || text.isEmpty() || publishedAt == null) null else Announcement(id, text, publishedAt)
            }
        }

    // En el cuerpo y no en la dirección, que puede quedar en registros ajenos.
    override suspend fun revoke(token: String): ClassroomResult<Unit> = request(URL(REVOKE), { connection ->
        connection.requestMethod = "POST"
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        connection.outputStream.use { it.write("token=${token.encoded()}".toByteArray()) }
    }) { }

    private suspend fun <T> get(path: String, token: String, read: (JSONObject) -> T): ClassroomResult<T> =
        request(URL(API + path), { it.setRequestProperty("Authorization", "Bearer $token") }) { read(JSONObject(it)) }

    private suspend fun <T> request(
        url: URL,
        prepare: (HttpURLConnection) -> Unit,
        read: (String) -> T,
    ): ClassroomResult<T> = withContext(Dispatchers.IO) {
        val connection = open(url)
        // Los límites de abajo son por cada lectura; este, para todo.
        val limit = launch {
            delay(TIMEOUT_MS.toLong())
            connection.disconnect()
        }
        try {
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            // El token no sale hacia otra dirección.
            connection.instanceFollowRedirects = false
            prepare(connection)
            when (connection.responseCode) {
                200 -> connection.inputStream.use { it.readLimited() }
                    ?.let { ClassroomResult.Success(read(it)) }
                    ?: ClassroomResult.Unavailable
                401 -> ClassroomResult.Unauthorized
                403 -> ClassroomResult.Forbidden
                else -> ClassroomResult.Unavailable
            }
        } catch (_: IOException) {
            ClassroomResult.Offline
        } catch (_: JSONException) {
            ClassroomResult.Unavailable
        } finally {
            limit.cancel()
            connection.disconnect()
        }
    }
}

private fun String.encoded(): String = URLEncoder.encode(this, "UTF-8")

private fun String.toInstant(): Instant? = try {
    Instant.parse(this)
} catch (_: DateTimeException) {
    null
}

/** Nulo si pasa del límite. */
private fun InputStream.readLimited(): String? {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (true) {
        val count = read(buffer)
        if (count < 0) return bytes.toString("UTF-8")
        if (bytes.size() + count > MAX_RESPONSE_BYTES) return null
        bytes.write(buffer, 0, count)
    }
}

/** Todo es opcional: sin la lista, vacía; un elemento con otra forma se salta. */
private fun <T : Any> JSONObject.items(name: String, read: (JSONObject) -> T?): List<T> {
    val array = optJSONArray(name) ?: JSONArray()
    return (0 until array.length()).mapNotNull { index -> array.optJSONObject(index)?.let(read) }
}
