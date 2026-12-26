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
    fun `una clase dura hasta 5 horas y un día admite dos que no se cruzan`() {
        fun errorsOf(vararg hours: Pair<String, String>, day: DayOfWeek = DayOfWeek.MONDAY) = subject.copy(
            classTimes = hours.mapIndexed { index, (start, end) ->
                ClassTime(if (index == 0) DayOfWeek.MONDAY else day, LocalTime.parse(start), LocalTime.parse(end))
            },
        ).errors()
        assertEquals(emptySet<InputError>(), errorsOf("08:00" to "13:00"))
        assertEquals(setOf(InputError.CLASS_TOO_LONG), errorsOf("08:00" to "13:01"))
        assertEquals(setOf(InputError.CLASS_TOO_LONG), errorsOf("08:00" to "20:00"))
        assertEquals(emptySet<InputError>(), errorsOf("10:00" to "11:00", "16:00" to "17:00"))
        assertEquals(emptySet<InputError>(), errorsOf("11:00" to "12:00", "10:00" to "11:00"))
        assertEquals(setOf(InputError.CLASS_OVERLAP), errorsOf("11:00" to "13:00", "10:00" to "12:00"))
        assertEquals(emptySet<InputError>(), errorsOf("11:00" to "13:00", "10:00" to "12:00", day = DayOfWeek.FRIDAY))
        assertEquals(setOf(InputError.TOO_MANY_CLASSES), errorsOf("07:00" to "08:00", "09:00" to "10:00", "11:00" to "12:00"))
    }

    @Test
    fun `un nombre es el mismo con otros acentos, mayúsculas y espacios`() {
        val saved = listOf(subject.copy(id = 1, name = "Cálculo  Integral"), subject.copy(id = 2, name = "Redes"))
        assertEquals(true, subject.copy(name = "calculo integral").isNameTaken(saved))
        assertEquals(true, subject.copy(name = "CÁLCULOINTEGRAL ").isNameTaken(saved))
        assertEquals(false, subject.copy(name = "Cálculo").isNameTaken(saved))
        assertEquals(false, subject.copy(id = 1, name = "calculo integral").isNameTaken(saved))
        assertEquals(true, subject.copy(id = 2, name = "calculo integral").isNameTaken(saved))
        // Las repetidas de antes se pueden seguir editando.
        assertEquals(false, subject.copy(id = 2, name = "Redes").isNameTaken(saved + subject.copy(id = 3)))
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

    @Test
    fun `dos materias no se cruzan, y tocarse no es cruzarse`() {
        fun at(id: Long, day: DayOfWeek, start: Int, end: Int) =
            Subject(id, "Materia $id", "Ma", SubjectColor.BLUE, classTimes = listOf(ClassTime(day, LocalTime.of(start, 0), LocalTime.of(end, 0))))
        val saved = listOf(at(1, DayOfWeek.MONDAY, 9, 11), at(2, DayOfWeek.TUESDAY, 9, 11), at(3, DayOfWeek.MONDAY, 10, 12))
        assertEquals(setOf(InputError.SUBJECT_OVERLAP), at(0, DayOfWeek.MONDAY, 10, 11).errors(saved))
        assertEquals(listOf(1L, 3L), at(0, DayOfWeek.MONDAY, 10, 11).clashes(saved).keys.map { it.id })
        assertEquals(emptySet<InputError>(), at(0, DayOfWeek.MONDAY, 7, 9).errors(saved))
        assertEquals(emptySet<InputError>(), at(0, DayOfWeek.MONDAY, 12, 14).errors(saved))
        assertEquals(emptySet<InputError>(), at(0, DayOfWeek.WEDNESDAY, 9, 11).errors(saved))
        // Las 1 y 3 ya se cruzaban: se edita lo demás, pero no sus horas.
        assertEquals(emptySet<InputError>(), saved[0].copy(name = "Otra").errors(saved))
        assertEquals(setOf(InputError.SUBJECT_OVERLAP), at(1, DayOfWeek.MONDAY, 9, 12).errors(saved))
        assertEquals(emptySet<InputError>(), at(1, DayOfWeek.MONDAY, 8, 10).errors(saved))
    }
}
