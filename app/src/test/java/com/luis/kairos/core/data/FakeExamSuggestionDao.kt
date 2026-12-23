package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamSuggestionDao
import com.luis.kairos.core.database.ExamSuggestionEntity
import com.luis.kairos.core.database.SuggestionStatus
import com.luis.kairos.core.database.SuggestionWithSubject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Sin exámenes ni materias: esa parte de la consulta se prueba con Room. */
class FakeExamSuggestionDao : ExamSuggestionDao {
    val rows = MutableStateFlow(emptyMap<String, ExamSuggestionEntity>())
    var cleared = 0

    override fun observePending(today: Long) = rows.map { rows ->
        rows.values.filter { it.status == SuggestionStatus.PENDING && (it.detectedDate ?: 0) >= today }
            .map { SuggestionWithSubject(it, SUBJECT_ROW.copy(subject = SUBJECT_ROW.subject.copy(id = it.subjectId))) }
    }

    override suspend fun find(announcementId: String) = rows.value[announcementId]
    override suspend fun upsert(suggestion: ExamSuggestionEntity) = rows.update { it + (suggestion.announcementId to suggestion) }
    override suspend fun decide(announcementId: String, status: SuggestionStatus) = rows.update { rows ->
        rows[announcementId]?.let { rows + (announcementId to it.copy(status = status, excerpt = null)) } ?: rows
    }

    override suspend fun delete(announcementId: String) = rows.update { it - announcementId }
    override suspend fun deletePending() {
        cleared++
        rows.update { rows -> rows.filterValues { it.status != SuggestionStatus.PENDING } }
    }
}
