package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.errors
import com.luis.kairos.core.timer.SESSIONS_PER_CYCLE
import java.io.Serializable
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Lo que se elige. Es `Serializable` para sobrevivir a que Android cierre el proceso. */
data class SessionForm(
    val subjectId: Long? = null,
    /** Nulo es hoy, aunque el formulario siga abierto a medianoche. */
    val date: LocalDate? = null,
    val start: LocalTime? = null,
    val count: Int = SESSIONS_PER_CYCLE,
    val notify: Boolean = true,
) : Serializable

data class SessionFormUiState(
    val form: SessionForm,
    val subjects: List<Subject>,
    val today: LocalDate,
    val focusMinutes: Int,
    /** Cuándo acaba la última sesión, con sus descansos. */
    val end: LocalTime?,
    val inPast: Boolean,
    val isNew: Boolean,
    val changed: Boolean,
    /** La sesión como se guardaría, o nulo si falta algo. */
    val session: PlannedSession?,
    /** Ya se intentó guardar: antes de eso, un campo vacío no es un error. */
    val showErrors: Boolean = false,
    /** La pantalla lo atiende al avisar y cerrarse. */
    val result: SessionFormResult? = null,
) {
    val subject: Subject? get() = subjects.find { it.id == form.subjectId }
    val date: LocalDate get() = form.date ?: today
}

enum class SessionFormResult { SAVED, DELETED }

/** [edited] es nulo si no se ha tocado nada; [original], si la sesión es nueva. */
internal fun sessionFormUiState(
    edited: SessionForm?,
    original: PlannedSession?,
    subjects: List<Subject>,
    settings: Settings,
    now: LocalDateTime,
): SessionFormUiState {
    val untouched = original?.run { SessionForm(subject.id, date, start, count, notify) }
        // Con una sola materia no hay nada que elegir.
        ?: SessionForm(subjectId = subjects.singleOrNull()?.id)
    val form = (edited ?: untouched).let { if (it.subjectId == null) it.copy(subjectId = untouched.subjectId) else it }
    val today = now.toLocalDate()
    val subject = subjects.find { it.id == form.subjectId }
    val errors = form.start?.let { start ->
        // La materia no cuenta para la hora: «ya pasó» se dice aunque falte elegirla.
        subjects.firstOrNull()?.let { PlannedSession(0, it, form.date ?: today, start, form.count).errors(now) }
    }.orEmpty()
    return SessionFormUiState(
        form = form,
        subjects = subjects,
        today = today,
        focusMinutes = settings.focusMinutes,
        end = form.start?.plusMinutes(settings.studyMinutes(form.count).toLong()),
        inPast = InputError.SESSION_IN_THE_PAST in errors,
        isNew = original == null,
        changed = form != untouched,
        session = if (subject != null && form.start != null && errors.isEmpty()) {
            PlannedSession(original?.id ?: 0, subject, form.date ?: today, form.start, form.count, form.notify)
        } else {
            null
        },
    )
}

/** Las concentraciones y los descansos entre ellas; el largo va después de cada cuarta. */
internal fun Settings.studyMinutes(sessions: Int): Int = sessions * focusMinutes +
    (1 until sessions).sumOf { if (it % SESSIONS_PER_CYCLE == 0) longBreakMinutes else shortBreakMinutes }
