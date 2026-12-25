package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.NoteCount
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UpcomingExam
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class AllNotesUiStateTest {
    /** Jueves. */
    private val today = LocalDate.of(2027, 1, 14)

    private fun subject(id: Long, vararg times: ClassTime) = Subject(id, "$id", "$id", SubjectColor.BLUE, classTimes = times.toList())

    @Test
    fun `cada materia va en su orden con sus apuntes, su temario y su examen`() {
        val exams = listOf(5, 12).map { UpcomingExam(Exam(subject = subject(2), date = today.plusDays(it.toLong())), it) }
        val state = allNotesUiState(listOf(subject(2), subject(1), subject(3)), exams, listOf(NoteCount(1, 4, false), NoteCount(2, 1, true)), today.atTime(9, 0))
        assertEquals(
            listOf(listOf(2L, 1, true, 5), listOf(1L, 4, false, null), listOf(3L, 0, false, null)),
            state.subjects.map { listOf(it.subject.id, it.count, it.hasSyllabus, it.examInDays) },
        )
        assertEquals(null, state.last)
    }

    @Test
    fun `la ultima clase cambia al empezar otra y es la de ahora hasta que termina`() {
        val first = ClassTime(DayOfWeek.THURSDAY, LocalTime.of(8, 0), LocalTime.of(10, 0))
        val second = ClassTime(DayOfWeek.THURSDAY, LocalTime.of(10, 0), LocalTime.of(12, 0))
        val subjects = listOf(subject(1, second), subject(2, first))
        fun at(hour: Int, minute: Int) = today.atTime(hour, minute).let { now ->
            allNotesUiState(subjects, emptyList(), emptyList(), now).last?.let { listOf(it.subject.id, it.date, it.isAt(now)) }
        }
        assertEquals(listOf(1L, today.minusWeeks(1), false), at(7, 59))
        assertEquals(listOf(2L, today, true), at(8, 0))
        assertEquals(listOf(2L, today, true), at(9, 59))
        assertEquals(listOf(1L, today, true), at(10, 0))
        assertEquals(listOf(1L, today, false), at(12, 0))
    }
}
