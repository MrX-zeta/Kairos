package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.RefusedFile
import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** Lo que ya se sabe o se cambió a mano; lo nulo se propone. */
data class NewNotesForm(val subjectId: Long? = null, val date: LocalDate? = null, val kind: NoteKind = NoteKind.CLASS) : Serializable

data class NewNotesUiState(
    val files: List<NewNote>,
    val refused: List<RefusedFile>,
    /** Todavía se están copiando. */
    val working: Boolean,
    val subjects: List<Subject>,
    val subject: Subject?,
    val date: LocalDate,
    val today: LocalDate,
    val kind: NoteKind,
    /** Ya se intentó guardar sin materia. */
    val showErrors: Boolean = false,
    /** La materia donde se guardaron. La pantalla lo atiende al cerrarse. */
    val savedTo: Long? = null,
) {
    val ready: Boolean get() = files.isNotEmpty() && subject != null && !working
}

/** La materia y la fecha que se proponen salen de la última clase: de todas o, si ya hay materia, de la suya. */
internal fun newNotesUiState(form: NewNotesForm, subjects: List<Subject>, now: LocalDateTime): NewNotesUiState {
    val subject = subjects.find { it.id == form.subjectId } ?: subjects.lastClass(now)?.first ?: subjects.singleOrNull()
    val today = now.toLocalDate()
    return NewNotesUiState(
        files = emptyList(),
        refused = emptyList(),
        working = false,
        subjects = subjects,
        subject = subject,
        date = form.date ?: listOfNotNull(subject).lastClass(now)?.second ?: today,
        today = today,
        kind = form.kind,
    )
}

/** La materia y el día de la clase en curso o, si no hay, de la última. */
internal fun List<Subject>.lastClass(now: LocalDateTime): Pair<Subject, LocalDate>? =
    flatMap { subject -> subject.classTimes.map { subject to it.start.lastBefore(it.day, now) } }
        .maxByOrNull { it.second }
        ?.let { (subject, start) -> subject to start.toLocalDate() }

private fun LocalTime.lastBefore(day: DayOfWeek, now: LocalDateTime): LocalDateTime =
    now.with(TemporalAdjusters.previousOrSame(day)).with(this).let { if (it > now) it.minusWeeks(1) else it }
