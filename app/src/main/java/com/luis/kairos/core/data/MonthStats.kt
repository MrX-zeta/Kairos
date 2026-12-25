package com.luis.kairos.core.data

import com.luis.kairos.core.database.SessionLogWithSubject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

data class DayStats(
    /** Concentraciones completas. */
    val sessions: Int,
    /** Tiempo de concentración, aunque la fase se haya saltado. */
    val focusMs: Long,
)

/** `subject` es nula en «Sin materia». */
data class SubjectFocus(val subject: Subject?, val focusMs: Long)

data class MonthStats(
    /** Solo los días con concentración. */
    val days: Map<LocalDate, DayStats>,
    val focusMs: Long,
    val restMs: Long,
    val sessions: Int,
    /** Días con al menos una sesión completa. */
    val activeDays: Int,
    /** De lunes a viernes hasta hoy, más los de fin de semana activos: `activeDays` nunca lo pasa. */
    val countedDays: Int,
    /** De mayor a menor. */
    val bySubject: List<SubjectFocus>,
)

/** `rows` son las fases que empezaron en ese mes. */
internal fun monthStats(month: YearMonth, rows: List<SessionLogWithSubject>, today: LocalDate): MonthStats {
    // Saltar una fase recién empezada deja una fila de 0 ms: no es un día ni una materia con estudio.
    val (focus, rest) = rows.filter { it.log.activeMs > 0 }.partition { it.log.phase == Phase.FOCUS }
    val days = focus.groupBy { LocalDate.ofEpochDay(it.log.localDate) }.mapValues { (_, rows) ->
        DayStats(sessions = rows.count { it.log.completed }, focusMs = rows.sumOf { it.log.activeMs })
    }
    val active = days.filterValues { it.sessions > 0 }.keys
    val counted = (1..month.lengthOfMonth()).map(month::atDay).count {
        it in active || it <= today && it.dayOfWeek < DayOfWeek.SATURDAY
    }
    return MonthStats(
        days = days,
        focusMs = focus.sumOf { it.log.activeMs },
        restMs = rest.sumOf { it.log.activeMs },
        sessions = days.values.sumOf { it.sessions },
        activeDays = active.size,
        countedDays = counted,
        bySubject = focus.groupBy { it.log.subjectId }.values
            .map { rows -> SubjectFocus(rows.first().subject?.toModel(), rows.sumOf { it.log.activeMs }) }
            .sortedByDescending { it.focusMs },
    )
}
