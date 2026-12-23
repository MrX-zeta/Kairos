package com.luis.kairos.core.reminders

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.PlannedSession
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Hora local de los avisos de examen. */
val EXAM_REMINDER_TIME: LocalTime = LocalTime.of(18, 0)

/** Un aviso y el momento en que toca. */
sealed interface Reminder {
    val at: Instant

    data class OfExam(override val at: Instant, val exam: Exam, val daysBefore: Int) : Reminder
    data class OfSession(override val at: Instant, val session: PlannedSession) : Reminder
}

/** Todos los avisos por hora, también los que ya pasaron. La hora local se traduce con la zona de hoy. */
fun remindersFor(
    exams: List<Exam>,
    sessions: List<PlannedSession>,
    zone: ZoneId,
    examTime: LocalTime = EXAM_REMINDER_TIME,
): List<Reminder> = buildList {
    fun LocalDate.instant(time: LocalTime) = atTime(time).atZone(zone).toInstant()
    for (exam in exams) {
        if (exam.remindWeek) add(Reminder.OfExam(exam.date.minusDays(7).instant(examTime), exam, daysBefore = 7))
        if (exam.remindDay) add(Reminder.OfExam(exam.date.minusDays(1).instant(examTime), exam, daysBefore = 1))
    }
    for (session in sessions) {
        if (session.notify) add(Reminder.OfSession(session.date.instant(session.start), session))
    }
}.sortedBy { it.at }
