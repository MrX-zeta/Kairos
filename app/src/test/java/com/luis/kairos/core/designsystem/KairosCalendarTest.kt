package com.luis.kairos.core.designsystem

import java.time.DayOfWeek
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class KairosCalendarTest {
    @Test
    fun `enero de 2027 empieza en viernes y ocupa cinco semanas`() {
        val weeks = YearMonth.of(2027, 1).weeks()
        assertEquals(listOf(null, null, null, null, 1, 2, 3), weeks.first().map { it?.dayOfMonth })
        assertEquals((25..31).toList(), weeks.last().map { it?.dayOfMonth })
        assertEquals(5, weeks.size)
    }

    @Test
    fun `cada mes tiene todos sus dias en su columna`() {
        // Dos años, con el bisiesto 2028.
        (0L..23L).map { YearMonth.of(2027, 1).plusMonths(it) }.forEach { month ->
            val weeks = month.weeks()
            assertTrue(weeks.all { it.size == 7 })
            assertEquals((1..month.lengthOfMonth()).toList(), weeks.flatten().filterNotNull().map { it.dayOfMonth })
            weeks.forEach { week ->
                week.forEachIndexed { column, day -> if (day != null) assertEquals(DayOfWeek.of(column + 1), day.dayOfWeek) }
            }
        }
    }
}
