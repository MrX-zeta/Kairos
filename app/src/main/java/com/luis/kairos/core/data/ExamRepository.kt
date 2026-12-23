package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamDao
import com.luis.kairos.core.database.ExamEntity
import com.luis.kairos.core.database.ExamWithSubject
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class UpcomingExam(val exam: Exam, /** 0 es hoy. */ val daysLeft: Int) {
    val priority: ExamPriority get() = examPriority(daysLeft)
}

class ExamRepository(private val dao: ExamDao, private val clock: Clock) {
    /** Sin archivar, del más cercano al más lejano. Incluye los que ya pasaron. */
    val exams: Flow<List<Exam>> = dao.observeActive().map { rows -> rows.map(ExamWithSubject::toModel) }

    /** De hoy en adelante, por fecha y hora; sin hora, al final de su día. El de hoy sigue todo el día. */
    fun upcoming(): Flow<List<UpcomingExam>> = combine(exams, clock.today()) { exams, today ->
        exams.filter { it.date >= today }
            .sortedWith(compareBy({ it.date }, { it.start ?: LocalTime.MAX }))
            .map { UpcomingExam(it, ChronoUnit.DAYS.between(today, it.date).toInt()) }
    }

    suspend fun save(exam: Exam): SaveResult {
        val errors = exam.errors(LocalDate.now(clock))
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors)
        val previous = dao.find(exam.id)
        val inserted = dao.upsert(
            ExamEntity(
                id = exam.id,
                subjectId = exam.subject.id,
                date = exam.date.toEpochDay(),
                startMinute = exam.start?.toMinuteOfDay(),
                remindWeek = exam.remindWeek,
                remindDay = exam.remindDay,
                archivedAt = previous?.archivedAt,
                createdAt = previous?.createdAt ?: clock.millis(),
            ),
        )
        return SaveResult.Saved(if (inserted == -1L) exam.id else inserted)
    }

    suspend fun setArchived(id: Long, archived: Boolean) =
        dao.setArchivedAt(id, if (archived) clock.millis() else null)

    suspend fun delete(id: Long) = dao.delete(id)
}

internal fun ExamWithSubject.toModel() = Exam(
    id = exam.id,
    subject = subject.toModel(),
    date = LocalDate.ofEpochDay(exam.date),
    start = exam.startMinute?.toLocalTime(),
    remindWeek = exam.remindWeek,
    remindDay = exam.remindDay,
)
