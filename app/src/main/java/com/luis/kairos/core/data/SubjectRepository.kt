package com.luis.kairos.core.data

import com.luis.kairos.core.database.ClassTimeEntity
import com.luis.kairos.core.database.SubjectDao
import com.luis.kairos.core.database.SubjectEntity
import com.luis.kairos.core.database.SubjectWithStudy
import com.luis.kairos.core.database.SubjectWithTimes
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

class SubjectRepository(private val dao: SubjectDao, private val clock: Clock) {
    val subjects: Flow<List<Subject>> = dao.observeAll().map { rows -> rows.map(SubjectWithTimes::toModel) }

    /** Para Inicio: primero los exámenes cercanos, por días; luego el resto, por nombre. */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun overviews(): Flow<List<SubjectOverview>> = clock.today().flatMapLatest { today ->
        dao.observeStudy(today.toEpochDay()).map { it.toOverviews(today) }
    }

    suspend fun save(subject: Subject): SaveResult {
        val tidy = subject.tidy()
        val errors = if (tidy.isNameTaken(subjects.first())) tidy.errors() + InputError.NAME_TAKEN else tidy.errors()
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors)
        val previous = dao.find(tidy.id)
        val id = dao.save(
            SubjectEntity(
                id = tidy.id,
                name = tidy.name,
                symbol = tidy.symbol,
                color = tidy.color,
                teacher = tidy.teacher,
                classroomCourseId = previous?.classroomCourseId,
                createdAt = previous?.createdAt ?: clock.millis(),
            ),
            tidy.classTimes.map {
                ClassTimeEntity(
                    subjectId = tidy.id,
                    dayOfWeek = it.day.value,
                    startMinute = it.start.toMinuteOfDay(),
                    endMinute = it.end.toMinuteOfDay(),
                )
            },
        )
        return SaveResult.Saved(id)
    }

    /** Se lleva su horario, exámenes y sesiones programadas. El historial queda sin materia. */
    suspend fun delete(id: Long) = dao.delete(id)
}

/** Las filas llegan por nombre, y así quedan los empates y las normales. */
internal fun List<SubjectWithStudy>.toOverviews(today: LocalDate): List<SubjectOverview> {
    val (near, rest) = map { row ->
        SubjectOverview(
            subject = row.subject.toModel(),
            sessions = row.sessions,
            focusMs = row.focusMs,
            examInDays = row.nextExam?.let { (it - today.toEpochDay()).toInt() },
        )
    }.partition { it.priority != ExamPriority.NORMAL }
    return near.sortedBy { it.examInDays } + rest
}

internal fun SubjectWithTimes.toModel() = Subject(
    id = subject.id,
    name = subject.name,
    symbol = subject.symbol,
    color = subject.color,
    teacher = subject.teacher,
    classTimes = times
        .sortedWith(compareBy({ it.dayOfWeek }, { it.startMinute }))
        .map { ClassTime(DayOfWeek.of(it.dayOfWeek), it.startMinute.toLocalTime(), it.endMinute.toLocalTime()) },
)

internal fun LocalTime.toMinuteOfDay(): Int = toSecondOfDay() / 60

internal fun Int.toLocalTime(): LocalTime = LocalTime.of(this / 60, this % 60)
