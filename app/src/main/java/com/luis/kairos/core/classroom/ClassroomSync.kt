package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleStatus
import java.time.Clock
import java.time.Duration
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val WINDOW = Duration.ofDays(30)

/**
 * Busca exámenes en los anuncios de los cursos enlazados. [onFound] avisa con todos los pendientes si hay alguno
 * nuevo, salvo que se haya pedido a mano con la app a la vista: ahí lo dice la pantalla.
 */
class ClassroomSync(
    private val connection: ClassroomConnection,
    /** Qué materia recibe lo de cada curso, por el id del curso. */
    private val links: Flow<Map<String, Long>>,
    private val suggestions: ExamSuggestionRepository,
    private val clock: Clock,
    private val visible: () -> Boolean,
    private val onFound: (List<ExamSuggestion>) -> Unit,
) {
    // La revisión de cada 6 horas puede coincidir con la que se pide a mano.
    private val mutex = Mutex()

    /** Cuántos exámenes nuevos encontró. */
    suspend fun sync(byHand: Boolean = false): GoogleResult<Int> = mutex.withLock {
        if (!connection.state.first().detectExams) return GoogleResult.Success(0)
        var found = 0
        var failure: GoogleResult.Failure? = null
        for ((courseId, subjectId) in links.first()) {
            when (val result = connection.announcements(courseId)) {
                is GoogleResult.Success -> found += result.value.count { propose(it, courseId, subjectId) }
                // Solo ese curso: los demás se siguen leyendo.
                is GoogleResult.Forbidden -> Unit
                is GoogleResult.Failure -> {
                    failure = result
                    break
                }
            }
        }
        if (connection.state.first().status == GoogleStatus.DISCONNECTED) {
            // Se desconectó a la mitad: no queda nada de lo leído.
            suggestions.deletePending()
            return GoogleResult.Unauthorized
        }
        if (found > 0 && !(byHand && visible())) onFound(suggestions.pending.first())
        if (failure != null) return failure
        connection.onChecked()
        GoogleResult.Success(found)
    }

    private suspend fun propose(announcement: Announcement, courseId: String, subjectId: Long): Boolean {
        val now = clock.instant()
        // También acota una fecha de publicación sin sentido.
        if (announcement.publishedAt !in now - WINDOW..now + Duration.ofDays(1)) return false
        val published = announcement.publishedAt.atZone(clock.zone).toLocalDate()
        val exam = detectExam(announcement.text, published)
        // El id de un anuncio solo es único dentro de su curso.
        return suggestions.record("$courseId/${announcement.id}", subjectId, published, exam?.date, exam?.excerpt.orEmpty())
    }
}
