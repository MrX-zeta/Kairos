package com.luis.kairos.feature.stats

import com.luis.kairos.core.data.DayStats
import com.luis.kairos.core.data.MonthStats
import com.luis.kairos.core.designsystem.weeks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class StatsUiState(
    val month: YearMonth,
    /** Desde el primer registro hasta hoy. */
    val months: ClosedRange<YearMonth>,
    val stats: MonthStats,
    val weeks: List<HeatWeek>,
    val today: LocalDate,
    val selected: LocalDate?,
)

/** Una columna del mapa. [days] va de lunes a viernes, con nulo en los días de otro mes. */
data class HeatWeek(val monday: LocalDate, val showMonth: Boolean, val days: List<HeatDay?>)

/** [stats] es nulo si ese día no se estudió. */
data class HeatDay(val date: LocalDate, val stats: DayStats?) {
    /** De 0 a 4, como en la leyenda. */
    val level: Int
        get() = when (stats?.sessions ?: 0) {
            0 -> 0
            1, 2 -> 1
            3, 4 -> 2
            5 -> 3
            else -> 4
        }
}

internal fun statsUiState(
    month: YearMonth,
    stats: MonthStats,
    firstMonth: YearMonth?,
    today: LocalDate,
    selected: LocalDate?,
): StatsUiState {
    val current = YearMonth.from(today)
    return StatsUiState(
        month = month,
        months = minOf(firstMonth ?: current, current)..current,
        stats = stats,
        weeks = heatWeeks(month, stats.days),
        today = today,
        selected = selected?.takeIf { YearMonth.from(it) == month && it <= today },
    )
}

private fun heatWeeks(month: YearMonth, days: Map<LocalDate, DayStats>): List<HeatWeek> {
    val weeks = month.weeks()
        .map { week -> week.take(DayOfWeek.FRIDAY.value).map { date -> date?.let { HeatDay(it, days[it]) } } }
        // Un mes que empieza en sábado o domingo no gana una columna vacía.
        .filter { week -> week.any { it != null } }
    val mondays = weeks.map { it.firstNotNullOf { day -> day?.date }.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
    return weeks.mapIndexed { index, week ->
        // El mes se escribe al empezar y al cambiar: «30 nov», «7 dic», «14».
        HeatWeek(mondays[index], index == 0 || mondays[index].month != mondays[index - 1].month, week)
    }
}
