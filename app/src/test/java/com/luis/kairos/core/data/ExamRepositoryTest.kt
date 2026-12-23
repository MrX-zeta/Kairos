package com.luis.kairos.core.data

import com.luis.kairos.core.database.ExamEntity
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ExamRepositoryTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val dao = FakeExamDao()
    private val exams = ExamRepository(dao, Clock.fixed(today.atTime(20, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC))

    @Test
    fun `van de hoy en adelante por fecha y hora, y sin hora al final de su dia`() = runTest {
        add(1, days = 7, hour = null)
        add(2, days = 7, hour = 11)
        add(3, days = 7, hour = 9)
        add(4, days = 0, hour = 8)
        add(5, days = 22, hour = null)
        add(6, days = -1, hour = 23)
        add(7, days = 8, hour = null)
        add(8, days = 2, hour = 9)
        exams.setArchived(8, true)

        assertEquals(
            listOf(
                // El de hoy sigue aunque su hora ya pasó.
                Triple(4L, 0, ExamPriority.HIGH),
                Triple(3L, 7, ExamPriority.HIGH),
                Triple(2L, 7, ExamPriority.HIGH),
                Triple(1L, 7, ExamPriority.HIGH),
                Triple(7L, 8, ExamPriority.MEDIUM),
                Triple(5L, 22, ExamPriority.NORMAL),
            ),
            exams.upcoming().first().map { Triple(it.exam.id, it.daysLeft, it.priority) },
        )
    }

    @Test
    fun `los anteriores van del mas reciente al mas antiguo y solo se recupera un archivado que no pasa`() = runTest {
        add(1, days = -1, hour = 9)
        add(2, days = -1, hour = null)
        add(3, days = -40, hour = 9)
        add(4, days = 3, hour = 9)
        add(5, days = 0, hour = 8)
        add(6, days = -2, hour = 9)
        add(7, days = 1, hour = 9)
        listOf(4L, 5L, 6L).forEach { exams.setArchived(it, true) }

        assertEquals(
            listOf(4L to true, 5L to true, 2L to false, 1L to false, 6L to false, 3L to false),
            exams.previous().first().map { it.exam.id to it.recoverable },
        )
        exams.setArchived(4, false)
        assertEquals(listOf(7L, 4L), exams.upcoming().first().map { it.exam.id })
    }

    // Por el DAO: el repositorio no deja guardar un examen de ayer.
    private suspend fun add(id: Long, days: Long, hour: Int?) = dao.upsert(
        ExamEntity(
            id = id, subjectId = 5, date = today.plusDays(days).toEpochDay(),
            startMinute = hour?.let { LocalTime.of(it, 0).toMinuteOfDay() },
            remindWeek = true, remindDay = true, archivedAt = null, createdAt = 0,
        ),
    )
}
