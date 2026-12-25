package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.ClassTime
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

/** Cómo se abre «Preparar repaso»: tomando fotos, con archivos elegidos o, sin agregar nada, en el paso 2. */
enum class StudyStart { CAMERA, FILES, PREPARE }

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
    /** La de su última clase o, sin horario, hoy. */
    val proposed: LocalDate,
    val today: LocalDate,
    val kind: NoteKind,
    val step: Int = 0,
    /** Ya se intentó guardar sin materia. */
    val showErrors: Boolean = false,
    /** Los archivos ya son apuntes de la materia. */
    val saved: Boolean = false,
    /** Se eligió «Solo guardar». La pantalla lo atiende al cerrarse. */
    val finished: Boolean = false,
) {
    val unsaved: Boolean get() = !saved && (files.isNotEmpty() || working)

    /** Se puede ir al paso 2 aunque no se agregue nada. */
    val ready: Boolean get() = subject != null && !working
}

/** La materia y la fecha que se proponen salen de la última clase: de todas o, si ya hay materia, de la suya. */
internal fun newNotesUiState(form: NewNotesForm, subjects: List<Subject>, now: LocalDateTime): NewNotesUiState {
    val subject = subjects.find { it.id == form.subjectId } ?: subjects.lastClass(now)?.subject ?: subjects.singleOrNull()
    val today = now.toLocalDate()
    val proposed = listOfNotNull(subject).lastClass(now)?.date ?: today
    return NewNotesUiState(
        files = emptyList(),
        refused = emptyList(),
        working = false,
        subjects = subjects,
        subject = subject,
        date = form.date ?: proposed,
        proposed = proposed,
        today = today,
        kind = form.kind,
    )
}

internal data class LastClass(val subject: Subject, val date: LocalDate, val time: ClassTime) {
    fun isAt(now: LocalDateTime): Boolean = now < date.atTime(time.end)
}

/** La clase en curso o, si no hay, la última. */
internal fun List<Subject>.lastClass(now: LocalDateTime): LastClass? =
    flatMap { subject -> subject.classTimes.map { LastClass(subject, it.start.lastBefore(it.day, now), it) } }
        .maxByOrNull { it.date.atTime(it.time.start) }

private fun LocalTime.lastBefore(day: DayOfWeek, now: LocalDateTime): LocalDate =
    now.toLocalDate().with(TemporalAdjusters.previousOrSame(day)).let { if (it.atTime(this) > now) it.minusWeeks(1) else it }
