package com.luis.kairos.feature.home

import com.luis.kairos.core.data.ExamPriority
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.PriorityLevel
import com.luis.kairos.core.timer.SESSIONS_PER_CYCLE
import com.luis.kairos.core.timer.TimerState

/** Lo que dibuja Inicio. Lo que falta no va aquí: sale de [timer] con la hora del momento. */
data class HomeUiState(
    val timer: TimerState,
    /** La sesión que corre; en un descanso, la última terminada, o 0 si se saltó la primera. */
    val session: Int,
    val next: Next,
    /** Nulo mientras se leen, para no invitar a registrar materias que ya existen. */
    val subjects: List<HomeSubject>?,
)

/** Lo que viene al terminar la fase. */
sealed interface Next {
    data class Break(val long: Boolean, val minutes: Int) : Next
    data class Focus(val session: Int) : Next
}

data class HomeSubject(val overview: SubjectOverview, val level: PriorityLevel, val detail: SubjectDetail)

sealed interface SubjectDetail {
    data class Studied(val hours: Double) : SubjectDetail
    data object ExamToday : SubjectDetail
    data object ExamTomorrow : SubjectDetail
    data class ExamInDays(val days: Int) : SubjectDetail
}

internal fun homeUiState(timer: TimerState, settings: Settings, overviews: List<SubjectOverview>?) = HomeUiState(
    timer = timer,
    // En un descanso corto, el motor ya apunta a la sesión que sigue.
    session = if (timer.phase == Phase.SHORT_BREAK) timer.session - 1 else timer.session,
    next = when (timer.phase) {
        Phase.FOCUS ->
            if (timer.session == SESSIONS_PER_CYCLE) Next.Break(long = true, settings.longBreakMinutes)
            else Next.Break(long = false, settings.shortBreakMinutes)
        Phase.SHORT_BREAK -> Next.Focus(timer.session)
        Phase.LONG_BREAK -> Next.Focus(1)
    },
    // El orden es estable: las demás conservan el de su prioridad.
    subjects = overviews
        ?.sortedByDescending { it.subject.id == timer.subjectId }
        ?.map { it.toHomeSubject(now = it.subject.id == timer.subjectId) },
)

private fun SubjectOverview.toHomeSubject(now: Boolean): HomeSubject {
    val level = when {
        now -> PriorityLevel.NOW
        priority == ExamPriority.HIGH -> PriorityLevel.HIGH
        priority == ExamPriority.MEDIUM -> PriorityLevel.MEDIUM
        else -> PriorityLevel.NORMAL
    }
    val days = examInDays.takeIf { level == PriorityLevel.HIGH || level == PriorityLevel.MEDIUM }
    val detail = when (days) {
        null -> SubjectDetail.Studied(focusMs / 3_600_000.0)
        0 -> SubjectDetail.ExamToday
        1 -> SubjectDetail.ExamTomorrow
        else -> SubjectDetail.ExamInDays(days)
    }
    return HomeSubject(this, level, detail)
}
