package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamSuggestionDao
import com.luis.kairos.core.database.ExamSuggestionEntity
import com.luis.kairos.core.database.SuggestionStatus
import com.luis.kairos.core.database.SuggestionWithSubject
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

/** Un examen que Kairos encontró en un anuncio de Classroom. */
data class ExamSuggestion(
    val announcementId: String,
    val subject: Subject,
    val date: LocalDate,
    /** La oración del anuncio que lo dice. */
    val excerpt: String,
    val published: LocalDate,
)

/** Los exámenes que Kairos encontró en Classroom. Ninguno se agrega sin confirmarlo. */
class ExamSuggestionRepository(private val dao: ExamSuggestionDao, private val clock: Clock) {
    /** Por fecha. Dos anuncios del mismo examen son una sola. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val pending: Flow<List<ExamSuggestion>> = clock.today()
        .flatMapLatest { today -> dao.observePending(today.toEpochDay()) }
        .map { rows -> rows.mapNotNull { it.toModel() }.distinctBy { it.subject.id to it.date } }

    /** Nulo si ya se decidió o no existe. */
    suspend fun find(announcementId: String): ExamSuggestion? = dao.findPending(announcementId)?.toModel()

    /**
     * Guarda lo que dice hoy un anuncio; sin [date] o con una que no sirve, retira lo que hubiera propuesto antes.
     * Verdadero si es un examen que no se había propuesto.
     */
    suspend fun record(announcementId: String, subjectId: Long, published: LocalDate, date: LocalDate?, excerpt: String): Boolean {
        val previous = dao.find(announcementId)
        if (previous != null && previous.status != SuggestionStatus.PENDING) return false
        val today = LocalDate.now(clock)
        if (date == null || date !in today..today.plusYears(1)) {
            if (previous != null) dao.delete(announcementId)
            return false
        }
        val day = date.toEpochDay()
        // Ya tiene examen, o se decidió con otro anuncio que decía lo mismo.
        val settled = dao.isSettled(subjectId, day)
        val isNew = previous == null && !settled && !dao.isPending(subjectId, day)
        dao.upsert(
            ExamSuggestionEntity(
                announcementId = announcementId,
                subjectId = subjectId,
                detectedDate = day,
                excerpt = excerpt.takeUnless { settled },
                status = if (settled) SuggestionStatus.DISMISSED else SuggestionStatus.PENDING,
                publishedDate = published.toEpochDay(),
                createdAt = previous?.createdAt ?: clock.millis(),
            ),
        )
        return isNew
    }

    suspend fun accept(suggestion: ExamSuggestion) = decide(suggestion, SuggestionStatus.ACCEPTED)

    suspend fun dismiss(suggestion: ExamSuggestion) = decide(suggestion, SuggestionStatus.DISMISSED)

    private suspend fun decide(suggestion: ExamSuggestion, status: SuggestionStatus) =
        dao.decide(suggestion.subject.id, suggestion.date.toEpochDay(), status)

    /** Vuelve a proponerla. */
    suspend fun restore(suggestion: ExamSuggestion) = dao.upsert(
        ExamSuggestionEntity(
            suggestion.announcementId,
            suggestion.subject.id,
            suggestion.date.toEpochDay(),
            suggestion.excerpt,
            SuggestionStatus.PENDING,
            suggestion.published.toEpochDay(),
            clock.millis(),
        ),
    )

    suspend fun deletePending() = dao.deletePending()
}

private fun SuggestionWithSubject.toModel(): ExamSuggestion? {
    return ExamSuggestion(
        suggestion.announcementId,
        subject.toModel(),
        LocalDate.ofEpochDay(suggestion.detectedDate ?: return null),
        suggestion.excerpt.orEmpty(),
        LocalDate.ofEpochDay(suggestion.publishedDate),
    )
}
