package com.luis.kairos.core.reminders

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Settings
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Hora local de los avisos de examen. */
val EXAM_REMINDER_TIME: LocalTime = LocalTime.of(18, 0)

/** Un aviso y el momento en que toca. */
sealed interface Reminder {
    val at: Instant

    /** Lo identifica aunque cambien la zona o la hora del teléfono; con otra fecha es otro aviso. */
    val key: String

    /** Si todavía es cierto lo que dice. */
    fun isTimely(now: Instant, zone: ZoneId): Boolean

    data class OfExam(override val at: Instant, val exam: Exam, val daysBefore: Int) : Reminder {
        override val key get() = "exam:${exam.id}:${exam.date}:$daysBefore"

        // Otro día, «mañana» o «en una semana» ya sería falso.
        override fun isTimely(now: Instant, zone: ZoneId) = at.atZone(zone).toLocalDate() == now.atZone(zone).toLocalDate()
    }

    data class OfSession(override val at: Instant, val session: PlannedSession) : Reminder {
        override val key get() = "session:${session.id}:${session.date}:${session.start}"

        override fun isTimely(now: Instant, zone: ZoneId) = Duration.between(at, now) <= MAX_SESSION_DELAY
    }

    /** Un día antes de que Google deje de aceptar el permiso de Classroom. */
    data class OfClassroom(override val at: Instant, val expiresAt: Instant) : Reminder {
        override val key get() = "classroom:${expiresAt.toEpochMilli()}"

        override fun isTimely(now: Instant, zone: ZoneId) = now < expiresAt
    }
}

private val MAX_SESSION_DELAY = Duration.ofMinutes(60)

/** Los avisos encendidos, por hora, también los que ya pasaron. La hora local se traduce con la zona de hoy. */
fun remindersFor(
    exams: List<Exam>,
    sessions: List<PlannedSession>,
    settings: Settings,
    zone: ZoneId,
    examTime: LocalTime = EXAM_REMINDER_TIME,
    classroomExpiry: Instant? = null,
): List<Reminder> = buildList {
    fun LocalDate.instant(time: LocalTime) = atTime(time).atZone(zone).toInstant()
    for (exam in exams) {
        if (exam.remindWeek && settings.examWeekNotice) add(Reminder.OfExam(exam.date.minusDays(7).instant(examTime), exam, daysBefore = 7))
        if (exam.remindDay && settings.examDayNotice) add(Reminder.OfExam(exam.date.minusDays(1).instant(examTime), exam, daysBefore = 1))
    }
    if (classroomExpiry != null) add(Reminder.OfClassroom(classroomExpiry - Duration.ofDays(1), classroomExpiry))
    for (session in sessions) {
        if (session.notify) add(Reminder.OfSession(session.date.instant(session.start), session))
    }
}.sortedBy { it.at }
