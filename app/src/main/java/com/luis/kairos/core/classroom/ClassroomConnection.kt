package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.google.GoogleAuth
import com.luis.kairos.core.google.GoogleConnection
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
import java.time.Clock

/** La cuenta escolar. */
class ClassroomConnection(
    auth: GoogleAuth,
    private val client: ClassroomClient,
    store: GoogleStore,
    private val suggestions: ExamSuggestionRepository,
    private val clock: Clock,
    isShared: suspend (account: String?) -> Boolean = { false },
    onLost: () -> Unit,
) : GoogleConnection(auth, store, clock, isShared, onLost) {
    override suspend fun firstRead(token: String) = client.courses(token)

    override fun statusAfter(read: GoogleResult<*>) =
        if (read is GoogleResult.Forbidden) GoogleStatus.BLOCKED else GoogleStatus.CONNECTED

    override suspend fun revoke(token: String) = client.revoke(token)

    /** Las materias y los exámenes se quedan. */
    override suspend fun onDisconnected() = suggestions.deletePending()

    suspend fun setDetectExams(on: Boolean) = store.update { it.copy(detectExams = on) }

    /** Terminó una revisión completa. */
    suspend fun onChecked() = store.update { it.copy(checkedAt = clock.instant()) }

    suspend fun courses(): GoogleResult<List<Course>> = withToken(client::courses).also { result ->
        if (result is GoogleResult.Forbidden) store.update { it.copy(status = GoogleStatus.BLOCKED) }
    }

    suspend fun announcements(courseId: String): GoogleResult<List<Announcement>> =
        withToken { client.announcements(it, courseId) }
}
