package com.luis.kairos.core.data

import com.luis.kairos.core.data.Phase.FOCUS
import com.luis.kairos.core.data.Phase.LONG_BREAK
import com.luis.kairos.core.data.Phase.SHORT_BREAK
import com.luis.kairos.core.database.SessionLogDao
import com.luis.kairos.core.database.SessionLogEntity
import com.luis.kairos.core.database.SessionLogWithSubject
import com.luis.kairos.core.database.SubjectEntity
import com.luis.kairos.core.database.SubjectWithTimes
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MonthStatsTest {
    private val december = YearMonth.of(2026, 12)

    /** Miércoles. */
    private val today = LocalDate.of(2026, 12, 23)

    @Test
    fun `suma los totales y separa los dias`() {
        val stats = stats(
            row(21, FOCUS, 25), row(21, SHORT_BREAK, 5), row(21, FOCUS, 25), row(21, LONG_BREAK, 15),
            row(22, FOCUS, 50),
        )
        assertEquals(
            mapOf(
                december.atDay(21) to DayStats(sessions = 2, focusMs = 50 * MIN),
                december.atDay(22) to DayStats(sessions = 1, focusMs = 50 * MIN),
            ),
            stats.days,
        )
        assertEquals(100 * MIN, stats.focusMs)
        assertEquals(20 * MIN, stats.restMs)
        assertEquals(3, stats.sessions)
        assertEquals(2, stats.activeDays)
    }

    @Test
    fun `una concentracion saltada suma tiempo pero ni sesion ni dia activo`() {
        val stats = stats(row(21, FOCUS, 10, completed = false), row(21, SHORT_BREAK, 2, completed = false))
        assertEquals(mapOf(december.atDay(21) to DayStats(sessions = 0, focusMs = 10 * MIN)), stats.days)
        assertEquals(10 * MIN, stats.focusMs)
        assertEquals(2 * MIN, stats.restMs)
        assertEquals(0, stats.sessions)
        assertEquals(0, stats.activeDays)
    }

    @Test
    fun `una fase saltada al empezar no deja dia ni materia`() {
        val stats = stats(row(21, FOCUS, 0, completed = false))
        assertEquals(emptyMap<LocalDate, DayStats>(), stats.days)
        assertEquals(emptyList<SubjectFocus>(), stats.bySubject)
    }

    @Test
    fun `un mes vacio queda en ceros con sus dias contados`() {
        assertEquals(MonthStats(emptyMap(), 0, 0, 0, activeDays = 0, countedDays = 17, bySubject = emptyList()), stats())
    }

    @Test
    fun `el fin de semana cuenta solo si tuvo sesion`() {
        // Todos los días de lunes a viernes hasta hoy, más un sábado: 18 de 18 y nunca 18 de 17.
        val weekdays = (1..23).filter { december.atDay(it).dayOfWeek.value <= 5 }.map { row(it, FOCUS, 25) }
        val saturday = row(12, FOCUS, 25)
        val skippedSunday = row(13, FOCUS, 10, completed = false)
        val stats = stats(*weekdays.toTypedArray(), saturday, skippedSunday)
        assertEquals(18, stats.activeDays)
        assertEquals(18, stats.countedDays)
    }

    @Test
    fun `el mes pasado cuenta entero y el futuro no cuenta`() {
        fun counted(year: Int, month: Int) = monthStats(YearMonth.of(year, month), emptyList(), today).countedDays
        assertEquals(17, counted(2026, 12))
        assertEquals(21, counted(2026, 11))
        assertEquals(20, counted(2026, 2))
        // Bisiesto: el 29 fue jueves.
        assertEquals(21, counted(2024, 2))
        assertEquals(0, counted(2027, 1))
    }

    @Test
    fun `las materias van de mayor a menor con las borradas juntas`() {
        val stats = stats(
            row(1, FOCUS, 25, NETWORKS), row(2, FOCUS, 40), row(3, FOCUS, 20),
            row(4, FOCUS, 25, CALCULUS), row(5, FOCUS, 50, CALCULUS), row(5, SHORT_BREAK, 90, NETWORKS),
        )
        assertEquals(
            listOf("Cálculo" to 75 * MIN, null to 60 * MIN, "Redes" to 25 * MIN),
            stats.bySubject.map { it.subject?.name to it.focusMs },
        )
    }

    @Test
    fun `lo que cruza la medianoche cuenta en el dia y el mes en que empezo`() = runTest {
        val dao = FakeSessionLogDao()
        val log = SessionLogRepository(dao, clockAt(LocalDateTime.of(2027, 1, 2, 9, 0)))
        assertNull(log.firstMonth.first())

        log.record(record(LocalDateTime.of(2026, 12, 30, 23, 50)))
        log.record(record(LocalDateTime.of(2026, 12, 31, 23, 50)))
        log.record(record(LocalDateTime.of(2027, 1, 1, 0, 0)))

        val days = log.month(december).first().days
        assertEquals(setOf(december.atDay(30), december.atDay(31)), days.keys)
        assertEquals(setOf(LocalDate.of(2027, 1, 1)), log.month(december.plusMonths(1)).first().days.keys)
        assertEquals(december, log.firstMonth.first())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `el mes abierto sigue los registros y el cambio de dia`() = runTest {
        val start = today.atTime(23, 58).atZone(ZONE).toInstant()
        val clock = clock { start.plusMillis(currentTime) }
        val log = SessionLogRepository(FakeSessionLogDao(), clock)
        val seen = mutableListOf<MonthStats>()
        backgroundScope.launch { log.month(december).toList(seen) }
        advanceTimeBy(1_000)
        log.record(record(today.atTime(18, 0)))
        advanceTimeBy(1_000)
        assertEquals(listOf(0 to 17, 1 to 17), seen.map { it.sessions to it.countedDays })
        advanceTimeBy(180_000)
        assertEquals(1 to 18, seen.last().let { it.sessions to it.countedDays })
    }

    private fun stats(vararg rows: SessionLogWithSubject) = monthStats(december, rows.toList(), today)

    private fun row(
        day: Int,
        phase: Phase,
        minutes: Int,
        subject: SubjectWithTimes? = null,
        completed: Boolean = true,
    ) = SessionLogWithSubject(
        SessionLogEntity(
            subjectId = subject?.subject?.id,
            phase = phase,
            startedAt = 0,
            endedAt = 0,
            localDate = december.atDay(day).toEpochDay(),
            plannedMs = 25 * MIN,
            activeMs = minutes * MIN,
            completed = completed,
        ),
        subject,
    )

    private fun record(start: LocalDateTime) = start.atZone(ZONE).toInstant().let {
        SessionRecord(
            subjectId = null, phase = FOCUS, startedAt = it, endedAt = it.plusMillis(25 * MIN),
            plannedMs = 25 * MIN, activeMs = 25 * MIN, completed = true,
        )
    }

    private fun clockAt(time: LocalDateTime) = Clock.fixed(time.atZone(ZONE).toInstant(), ZONE)

    private fun clock(now: () -> Instant) = object : Clock() {
        override fun instant() = now()
        override fun getZone() = ZONE
        override fun withZone(zone: ZoneId): Clock = error("no se usa")
    }

    private class FakeSessionLogDao : SessionLogDao {
        private val rows = MutableStateFlow(emptyList<SessionLogEntity>())

        override fun observeBetween(from: Long, to: Long): Flow<List<SessionLogWithSubject>> = rows.map { rows ->
            rows.filter { it.localDate in from..to }.map { SessionLogWithSubject(it, null) }
        }

        override fun observeFirstDate() = rows.map { rows -> rows.minOfOrNull { it.localDate } }

        override suspend fun insert(session: SessionLogEntity): Long {
            rows.update { it + session }
            return rows.value.size.toLong()
        }

        override suspend fun subjectExists(id: Long) = true
    }

    private companion object {
        const val MIN = 60_000L
        val ZONE: ZoneId = ZoneId.of("America/Mexico_City")
        val NETWORKS = subject(5, "Redes")
        val CALCULUS = subject(6, "Cálculo")

        fun subject(id: Long, name: String) = SubjectWithTimes(
            SubjectEntity(id, name, symbol = "Aa", color = SubjectColor.BLUE, teacher = null, createdAt = 0),
            times = emptyList(),
        )
    }
}
