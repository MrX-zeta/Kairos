package com.luis.kairos

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.reminders.Reminder
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.first

/** Siembra avisos cercanos y los lista desde `adb`. Exportado, pero solo la terminal tiene el permiso DUMP. */
class DebugRemindersReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = answer(context) {
        if (intent.getStringExtra("do") == "seed") {
            val at = LocalDateTime.now().plusSeconds(intent.getIntExtra("seconds", 60).toLong())
                .truncatedTo(ChronoUnit.SECONDS)
            (context.applicationContext as DebugKairosApp).examTime = at.toLocalTime()
            seed(at, daysBefore = intent.getIntExtra("days", 7).toLong())
        }
        // Lee el ajuste nuevo aunque los datos no hayan cambiado.
        reminders.sync()
        reminders.upcoming().joinToString("\n", prefix = "${LocalDateTime.now()} avisos:\n") {
            val at = it.at.atZone(ZoneId.systemDefault()).toLocalDateTime()
            when (it) {
                is Reminder.OfExam -> "$at examen ${it.exam.id}, ${it.daysBefore} dias antes"
                is Reminder.OfSession -> "$at sesion ${it.session.id}"
                is Reminder.OfClassroom -> "$at classroom"
            }
        }
    }

    private suspend fun AppContainer.seed(at: LocalDateTime, daysBefore: Long) {
        val sample = Subject(name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE)
        if (subjects.subjects.first().none { it.name == sample.name }) subjects.save(sample)
        val subject = subjects.subjects.first().first { it.name == sample.name }
        exams.save(Exam(subject = subject, date = at.toLocalDate().plusDays(daysBefore), start = LocalTime.of(9, 0)))
        // La sesión se guarda en minutos: avisa en el siguiente minuto entero.
        val minute = at.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)
        plannedSessions.save(
            PlannedSession(subject = subject, date = minute.toLocalDate(), start = minute.toLocalTime(), count = 4),
        )
    }
}
