package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamSuggestionDao

/** Los exámenes que Kairos encontró en Classroom. Ninguno se agrega sin confirmarlo. */
class ExamSuggestionRepository(private val dao: ExamSuggestionDao) {
    suspend fun deletePending() = dao.deletePending()
}
