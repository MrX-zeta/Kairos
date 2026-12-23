package com.luis.kairos.core.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ValidationTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val subject = Subject(name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE)

    @Test
    fun `el nombre va de 1 a 80 caracteres`() {
        assertEquals(setOf(InputError.NAME_EMPTY), subject.copy(name = "  ").tidy().errors())
        assertEquals(emptySet<InputError>(), subject.copy(name = "a".repeat(80)).errors())
        assertEquals(setOf(InputError.NAME_TOO_LONG), subject.copy(name = "a".repeat(81)).errors())
    }

    @Test
    fun `se quitan los espacios sobrantes y un profesor vacío es nulo`() {
        val tidy = subject.copy(name = "  Bases \n de   datos ", teacher = "  ").tidy()
        assertEquals("Bases de datos", tidy.name)
        assertEquals(null, tidy.teacher)
    }

    @Test
    fun `el profesor llega hasta 80 caracteres`() {
        assertEquals(emptySet<InputError>(), subject.copy(teacher = "a".repeat(80)).errors())
        assertEquals(setOf(InputError.TEACHER_TOO_LONG), subject.copy(teacher = "a".repeat(81)).errors())
    }

    @Test
    fun `el símbolo es de una o dos letras`() {
        listOf("R", "Re", "数").forEach { assertEquals(emptySet<InputError>(), subject.copy(symbol = it).errors()) }
        listOf("", "Red", "R2", "R ").forEach {
            assertEquals(setOf(InputError.SYMBOL_INVALID), subject.copy(symbol = it).errors())
        }
    }

    @Test
    fun `la clase termina después de empezar`() {
        fun withEnd(end: LocalTime) = subject.copy(classTimes = listOf(ClassTime(DayOfWeek.MONDAY, LocalTime.of(9, 0), end)))
        assertEquals(setOf(InputError.CLASS_TIME_ORDER), withEnd(LocalTime.of(9, 0)).errors())
        assertEquals(emptySet<InputError>(), withEnd(LocalTime.of(9, 1)).errors())
    }

    @Test
    fun `el examen es de hoy a un año`() {
        fun on(date: LocalDate) = Exam(subject = subject, date = date).errors(today)
        assertEquals(emptySet<InputError>(), on(today))
        assertEquals(emptySet<InputError>(), on(today.plusYears(1)))
        assertEquals(setOf(InputError.EXAM_DATE_OUT_OF_RANGE), on(today.minusDays(1)))
        assertEquals(setOf(InputError.EXAM_DATE_OUT_OF_RANGE), on(today.plusYears(1).plusDays(1)))
    }

    @Test
    fun `se programan de 1 a 12 sesiones y nunca en el pasado`() {
        val now = today.atTime(18, 0)
        fun of(count: Int, start: LocalTime = LocalTime.of(18, 0)) =
            PlannedSession(subject = subject, date = today, start = start, count = count).errors(now)
        assertEquals(emptySet<InputError>(), of(1))
        assertEquals(emptySet<InputError>(), of(12))
        assertEquals(setOf(InputError.SESSION_COUNT_OUT_OF_RANGE), of(0))
        assertEquals(setOf(InputError.SESSION_COUNT_OUT_OF_RANGE), of(13))
        assertEquals(setOf(InputError.SESSION_IN_THE_PAST), of(4, LocalTime.of(17, 59)))
    }
}
