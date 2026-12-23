package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamSuggestionDao
import com.luis.kairos.core.database.ExamSuggestionEntity
import com.luis.kairos.core.database.SuggestionStatus
import com.luis.kairos.core.database.SuggestionWithSubject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** La consulta de los pendientes se prueba con Room: aquí no mira los exámenes. */
class FakeExamSuggestionDao : ExamSuggestionDao {
    val rows = MutableStateFlow(emptyMap<String, ExamSuggestionEntity>())
    var cleared = 0

    /** Materia y día de los exámenes que ya existen. */
    val exams = mutableSetOf<Pair<Long, Long>>()

    override fun observePending(today: Long) = rows.map { rows ->
        rows.values.filter { it.status == SuggestionStatus.PENDING && (it.detectedDate ?: 0) >= today }
            .map { SuggestionWithSubject(it, SUBJECT_ROW.copy(subject = SUBJECT_ROW.subject.copy(id = it.subjectId))) }
    }

    override suspend fun find(announcementId: String) = rows.value[announcementId]
    override suspend fun findPending(announcementId: String) = observePending(0).first().find { it.suggestion.announcementId == announcementId }
    override suspend fun isPending(subjectId: Long, date: Long) = on(subjectId, date).any { it.status == SuggestionStatus.PENDING }
    override suspend fun isSettled(subjectId: Long, date: Long) =
        (subjectId to date) in exams || on(subjectId, date).any { it.status != SuggestionStatus.PENDING }

    private fun on(subjectId: Long, date: Long) = rows.value.values.filter { it.subjectId == subjectId && it.detectedDate == date }

    override suspend fun upsert(suggestion: ExamSuggestionEntity) = rows.update { it + (suggestion.announcementId to suggestion) }
    override suspend fun decide(subjectId: Long, date: Long, status: SuggestionStatus) =
        on(subjectId, date).filter { it.status == SuggestionStatus.PENDING }.forEach { upsert(it.copy(status = status, excerpt = null)) }

    override suspend fun delete(announcementId: String) = rows.update { it - announcementId }
    override suspend fun deletePending() {
        cleared++
        rows.update { rows -> rows.filterValues { it.status != SuggestionStatus.PENDING } }
    }
}
