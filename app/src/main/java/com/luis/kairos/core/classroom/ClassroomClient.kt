package com.luis.kairos.core.classroom

import com.luis.kairos.core.google.GoogleHttp
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.encoded
import com.luis.kairos.core.google.items
import java.time.DateTimeException
import java.time.Instant

data class Course(val id: String, val name: String)

data class Announcement(val id: String, val text: String, val publishedAt: Instant)

/** Lo que Kairos lee de Classroom. */
interface ClassroomClient {
    /** Los cursos activos, del más nuevo al más viejo. */
    suspend fun courses(token: String): GoogleResult<List<Course>>

    /** Los últimos anuncios del tablón. */
    suspend fun announcements(token: String, courseId: String): GoogleResult<List<Announcement>>

    /** Quita el permiso de Kairos en la cuenta. */
    suspend fun revoke(token: String): GoogleResult<Unit>
}

val CLASSROOM_SCOPES = listOf("courses", "announcements").map { "https://www.googleapis.com/auth/classroom.$it.readonly" }

private const val API = "https://classroom.googleapis.com/v1/"

class HttpClassroomClient(private val http: GoogleHttp = GoogleHttp()) : ClassroomClient {
    override suspend fun courses(token: String): GoogleResult<List<Course>> {
        val url = "${API}courses?courseStates=ACTIVE&pageSize=100&fields=nextPageToken,courses(id,name)"
        val courses = http.pages(url, token) { json ->
            json.items("courses") { Course(it.optString("id"), it.optString("name")).takeIf { course -> course.id.isNotEmpty() } }
        }
        return if (courses is GoogleResult.Success) GoogleResult.Success(courses.value.distinctBy(Course::id)) else courses
    }

    override suspend fun announcements(token: String, courseId: String): GoogleResult<List<Announcement>> =
        http.get("${API}courses/${courseId.encoded()}/announcements?pageSize=20&fields=announcements(id,text,creationTime)", token) { json ->
            json.items("announcements") {
                val id = it.optString("id")
                // Uno sin texto, solo con archivos, no puede anunciar un examen.
                val text = it.optString("text")
                val publishedAt = it.optString("creationTime").toInstant()
                if (id.isEmpty() || text.isEmpty() || publishedAt == null) null else Announcement(id, text, publishedAt)
            }
        }

    override suspend fun revoke(token: String): GoogleResult<Unit> = http.revoke(token)
}

private fun String.toInstant(): Instant? = try {
    Instant.parse(this)
} catch (_: DateTimeException) {
    null
}
