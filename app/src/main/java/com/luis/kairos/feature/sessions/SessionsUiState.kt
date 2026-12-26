package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Subject
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

data class SessionsUiState(
    /** Nulo mientras se leen, para no invitar a registrar materias que ya existen. */
    val subjects: List<Subject>?,
    val day: DayOfWeek,
    val schedule: List<ScheduleItem>,
    /** Las sesiones que faltan por empezar, de cualquier día. */
    val planned: List<PlannedSession>,
    val today: LocalDate,
)

/** Lo que va en el horario de un día, en orden. */
sealed interface ScheduleItem {
    val start: LocalTime

    data class Lesson(
        val subject: Subject,
        override val start: LocalTime,
        val end: LocalTime,
        val now: Boolean,
    ) : ScheduleItem

    data class Free(override val start: LocalTime, val minutes: Int) : ScheduleItem
}

/** El día que se tocó, cuándo y en qué visita: al día siguiente o al volver a entrar, el horario abre en hoy. */
data class PickedDay(val day: DayOfWeek, val on: LocalDate, val arrival: Int = 0)

/** [now] solo hace que se vuelva a calcular cada minuto. */
data class SessionsData(val subjects: List<Subject>?, val planned: List<PlannedSession>, val now: LocalDateTime, val picked: PickedDay?)

internal fun sessionsUiState(
    subjects: List<Subject>?,
    planned: List<PlannedSession>,
    now: LocalDateTime,
    picked: PickedDay?,
): SessionsUiState {
    val today = now.dayOfWeek
    val day = picked?.takeIf { it.on == now.toLocalDate() }?.day
        ?: today.takeIf { it <= DayOfWeek.FRIDAY }
        ?: DayOfWeek.MONDAY
    return SessionsUiState(
        subjects,
        day,
        schedule(subjects.orEmpty(), day, now.toLocalTime().takeIf { day == today }),
        planned.filter { it.date.atTime(it.start) >= now },
        now.toLocalDate(),
    )
}

/** Dos clases que se enciman van una tras otra, cada una con su hora. [now] es nula si no se ve el día de hoy. */
private fun schedule(subjects: List<Subject>, day: DayOfWeek, now: LocalTime?): List<ScheduleItem> {
    val lessons = subjects
        .flatMap { subject ->
            subject.classTimes.filter { it.day == day }.map {
                ScheduleItem.Lesson(subject, it.start, it.end, now = now != null && now >= it.start && now < it.end)
            }
        }
        .sortedWith(compareBy({ it.start }, { it.end }))
    return buildList {
        var busyUntil: LocalTime? = null
        lessons.forEach { lesson ->
            busyUntil?.let { if (it < lesson.start) add(ScheduleItem.Free(it, Duration.between(it, lesson.start).toMinutes().toInt())) }
            add(lesson)
            busyUntil = maxOf(busyUntil ?: lesson.end, lesson.end)
        }
    }
}
