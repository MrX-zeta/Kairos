package com.luis.kairos.feature.stats

import com.luis.kairos.core.data.DayStats
import com.luis.kairos.core.data.MonthStats
import com.luis.kairos.core.designsystem.KairosMotion
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsUiStateTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val december = YearMonth.of(2026, 12)

    private fun state(
        month: YearMonth = december,
        days: Map<LocalDate, DayStats> = emptyMap(),
        first: YearMonth? = null,
        selected: LocalDate? = null,
    ) = statsUiState(month, MonthStats(days, 0, 0, 0, 0, 0, emptyList()), first, today, selected)

    /** «30 nov», «14»: el mes solo donde se escribe. */
    private fun StatsUiState.labels() = weeks.map { if (it.showMonth) "${it.monday.dayOfMonth}/${it.monday.monthValue}" else "${it.monday.dayOfMonth}" }

    @Test
    fun `las semanas van de lunes a domingo y dicen su mes al empezar y al cambiar`() {
        val weeks = state().weeks
        assertEquals(listOf("30/11", "7/12", "14", "21", "28"), state().labels())
        assertTrue(weeks.all { it.days.size == 7 })
        // Diciembre empieza en martes y acaba en jueves.
        assertNull(weeks.first().days.first())
        assertEquals(LocalDate.of(2026, 12, 1), weeks.first().days[1]?.date)
        assertNull(weeks.last().days.last())
    }

    @Test
    fun `todos los dias del mes salen una vez, tambien los del fin de semana`() {
        (0L..60).map { december.minusMonths(it) }.forEach { month ->
            val weeks = state(month).weeks
            assertEquals((1..month.lengthOfMonth()).map(month::atDay), weeks.flatMap { it.days }.mapNotNull { it?.date })
            assertTrue("$month", weeks.all { week -> week.days.any { it != null } })
        }
        // Noviembre de 2026 empieza en domingo y lleva seis columnas; agosto, en sábado.
        assertEquals(listOf("26/10", "2/11", "9", "16", "23", "30"), state(YearMonth.of(2026, 11)).labels())
        assertEquals(listOf(null, null, null, null, null, null, LocalDate.of(2026, 11, 1)), state(YearMonth.of(2026, 11)).weeks.first().days.map { it?.date })
        assertEquals(listOf("27/7", "3/8", "10", "17", "24", "31"), state(YearMonth.of(2026, 8)).labels())
    }

    @Test
    fun `lo estudiado en sabado tiene su celda`() {
        val saturday = LocalDate.of(2026, 12, 19)
        val state = state(days = mapOf(saturday to DayStats(3, 60_000)), selected = saturday)
        assertEquals(HeatDay(saturday, DayStats(3, 60_000)), state.weeks[2].days[5])
        assertEquals(saturday, state.selected)
    }

    @Test
    fun `el color sube con las sesiones`() {
        val levels = listOf(null, 0, 1, 2, 3, 4, 5, 6, 20).map { count -> HeatDay(today, count?.let { DayStats(it, 60_000) }).level }
        assertEquals(listOf(0, 0, 1, 1, 2, 2, 3, 4, 4), levels)
    }

    @Test
    fun `se navega desde el primer registro hasta hoy`() {
        assertEquals(december..december, state().months)
        assertEquals(YearMonth.of(2026, 9)..december, state(first = YearMonth.of(2026, 9)).months)
        // Un registro con el reloj adelantado no abre meses futuros.
        assertEquals(december..december, state(first = YearMonth.of(2027, 2)).months)
    }

    @Test
    fun `solo se elige un dia del mes que se ve y que ya llego`() {
        assertEquals(today, state(selected = today).selected)
        assertNull(state(selected = today.plusDays(1)).selected)
        assertNull(state(YearMonth.of(2026, 11), selected = today).selected)
    }

    @Test
    fun `el mapa se enciende en diagonal y termina a tiempo`() {
        val end = KairosMotion.HEAT_ENTER.toFloat()
        val orders = listOf(0f, 0.5f, 1f)
        assertEquals(listOf(0f, 0f, 0f), orders.map { heatLight(it, 0f) })
        assertEquals(listOf(1f, 1f, 1f), orders.map { heatLight(it, end) })
        val halfway = orders.map { heatLight(it, end / 2) }
        assertEquals(halfway.sortedDescending().distinct(), halfway)
    }
}
