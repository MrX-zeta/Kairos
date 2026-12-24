package com.luis.kairos.feature.exams

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.errors
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalTime

/** Lo que se elige. Es `Serializable` para sobrevivir a que Android cierre el proceso. */
data class ExamForm(
    val subjectId: Long? = null,
    val date: LocalDate? = null,
    val start: LocalTime? = null,
    val remindWeek: Boolean = true,
    val remindDay: Boolean = true,
) : Serializable

data class ExamFormUiState(
    val form: ExamForm,
    val subjects: List<Subject>,
    val today: LocalDate,
    val isNew: Boolean,
    val changed: Boolean,
    /** El examen como se guardaría, o nulo si falta la materia o un día válido. */
    val exam: Exam?,
    /** Ya se intentó guardar: antes de eso, un campo vacío no es un error. */
    val showErrors: Boolean = false,
    /** Un aviso apagado aquí no llega aunque el examen lo pida. */
    val settings: Settings = Settings(),
    /** La pantalla lo atiende al avisar y cerrarse. */
    val saved: Boolean = false,
) {
    val subject: Subject? get() = subjects.find { it.id == form.subjectId }
}

/** [edited] es nulo si no se ha tocado nada; [original], si el examen es nuevo. [suggestion] lo llena desde Classroom. */
internal fun examFormUiState(
    edited: ExamForm?,
    original: Exam?,
    subjects: List<Subject>,
    today: LocalDate,
    suggestion: ExamSuggestion? = null,
    subjectId: Long? = null,
): ExamFormUiState {
    val untouched = original?.run { ExamForm(subject.id, date, start, remindWeek, remindDay) }
        ?: suggestion?.run { ExamForm(subject.id, date) }
        // Con una sola materia no hay nada que elegir.
        ?: ExamForm(subjectId = subjectId ?: subjects.singleOrNull()?.id)
    val form = (edited ?: untouched).let { if (it.subjectId == null) it.copy(subjectId = untouched.subjectId) else it }
    val subject = subjects.find { it.id == form.subjectId }
    val exam = if (subject != null && form.date != null) {
        Exam(original?.id ?: 0, subject, form.date, form.start, form.remindWeek, form.remindDay)
    } else {
        null
    }
    return ExamFormUiState(
        form = form,
        subjects = subjects,
        today = today,
        isNew = original == null,
        changed = form != untouched,
        exam = exam?.takeIf { it.errors(today).isEmpty() },
    )
}
