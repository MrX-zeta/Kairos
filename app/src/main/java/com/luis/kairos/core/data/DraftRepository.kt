package com.luis.kairos.core.data

import com.luis.kairos.core.database.DraftDao
import java.time.LocalDate

/** Lo que se escribe para Gemini. Se guarda solo, y vacío se borra. */
class DraftRepository(private val dao: DraftDao) {
    suspend fun ofClass(subjectId: Long, date: LocalDate): String = dao.find(subjectId, null, date.toEpochDay()).orEmpty()

    suspend fun saveOfClass(subjectId: Long, date: LocalDate, text: String) =
        dao.replace(subjectId, null, date.toEpochDay(), text.take(MAX_DRAFT_LENGTH))

    /** Sin nada escrito para [examId], lo que se escribió antes de saber su fecha. */
    suspend fun ofExam(subjectId: Long, examId: Long?): String =
        (examId?.let { dao.find(subjectId, it, null) } ?: dao.find(subjectId, null, null)).orEmpty()

    suspend fun saveOfExam(subjectId: Long, examId: Long?, text: String) =
        dao.replace(subjectId, examId, null, text.take(MAX_DRAFT_LENGTH))
}
