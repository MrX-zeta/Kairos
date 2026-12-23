package com.luis.kairos.core.data

import com.luis.kairos.core.database.SubjectEntity
import com.luis.kairos.core.database.SubjectWithStudy
import com.luis.kairos.core.database.SubjectWithTimes
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class SubjectOverviewTest {
    private val today = LocalDate.of(2026, 12, 23)

    @Test
    fun `la prioridad depende de los dias que faltan`() {
        val expected = mapOf(
            0 to ExamPriority.HIGH,
            7 to ExamPriority.HIGH,
            8 to ExamPriority.MEDIUM,
            21 to ExamPriority.MEDIUM,
            22 to ExamPriority.NORMAL,
            -1 to ExamPriority.NORMAL,
            null to ExamPriority.NORMAL,
        )
        assertEquals(expected, expected.mapValues { (days, _) -> examPriority(days) })
    }

    @Test
    fun `primero los examenes cercanos por dias y luego el resto por nombre`() {
        val rows = listOf(
            row("Álgebra", examIn = null),
            row("Cálculo", examIn = 15),
            row("Datos", examIn = 22),
            row("Física", examIn = 0),
            row("Inglés", examIn = null),
            row("Redes", examIn = 6),
            row("Web", examIn = 6),
        )
        assertEquals(
            listOf("Física" to 0, "Redes" to 6, "Web" to 6, "Cálculo" to 15)
                .plus(listOf("Álgebra" to null, "Datos" to 22, "Inglés" to null)),
            rows.toOverviews(today).map { it.subject.name to it.examInDays },
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `el dia cambia solo a medianoche con la app abierta`() = runTest {
        val start = today.atTime(23, 58).toInstant(ZoneOffset.UTC)
        val clock = object : Clock() {
            override fun instant(): Instant = start.plusMillis(currentTime)
            override fun getZone(): ZoneId = ZoneOffset.UTC
            override fun withZone(zone: ZoneId): Clock = error("no se usa")
        }
        val days = mutableListOf<LocalDate>()
        backgroundScope.launch { clock.today().toList(days) }
        advanceTimeBy(119_000)
        assertEquals(listOf(today), days)
        advanceTimeBy(60_000)
        assertEquals(listOf(today, today.plusDays(1)), days)
    }

    private fun row(name: String, examIn: Long?) = SubjectWithStudy(
        SubjectWithTimes(
            SubjectEntity(name = name, symbol = "Aa", color = SubjectColor.BLUE, teacher = null, createdAt = 0),
            times = emptyList(),
        ),
        sessions = 0,
        focusMs = 0,
        nextExam = examIn?.let { today.toEpochDay() + it },
    )
}
