package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyUiStateTest {
    /** Jueves. */
    private val today = LocalDate.of(2027, 1, 14)
    private val subject = Subject(1, "Redes", "Re", SubjectColor.BLUE, classTimes = listOf(ClassTime(DayOfWeek.TUESDAY, LocalTime.of(7, 0), LocalTime.of(9, 0))))
    private val notebook = SubjectNotebook(7, "notebooks/x", 4)
    private val connected = GoogleState(GoogleStatus.CONNECTED)

    private fun note(date: LocalDate = today, type: NoteType = NoteType.PHOTO, state: UploadState = UploadState.READY, kind: NoteKind = NoteKind.CLASS, notebookId: Long? = 7) =
        Note(0, 1, kind, date, "", type, null, state, notebookId)

    @Test
    fun `se repasa la clase mas reciente, la del horario o la de los apuntes`() {
        val now = today.atTime(18, 0)
        val tuesday = today.minusDays(2)
        assertEquals(tuesday, reviewDate(subject, emptyList(), now))
        assertEquals(tuesday, reviewDate(subject, listOf(note(today.minusDays(5))), now))
        assertEquals(today, reviewDate(subject, listOf(note(today), note(tuesday)), now))
        // El temario no es una clase, y una fecha que no ha llegado tampoco.
        assertEquals(tuesday, reviewDate(subject, listOf(note(kind = NoteKind.SYLLABUS), note(today.plusDays(1))), now))
        assertEquals(today, reviewDate(subject.copy(classTimes = emptyList()), emptyList(), now))
    }

    @Test
    fun `solo con cuenta hay algo en camino`() {
        val notes = UploadState.entries.map { note(state = it) }
        assertEquals(3, notes.onTheWay(connected))
        assertEquals(0, notes.onTheWay(GoogleState()))
    }

    private fun state(
        exams: List<UpcomingExam> = emptyList(),
        notes: List<Note> = emptyList(),
        notebook: SubjectNotebook? = this.notebook,
        found: LocalDate? = null,
    ) = prepareExamUiState(subject, exams, today, notes, notebook, connected, Settings(), 6, found)

    @Test
    fun `propone la fecha del texto solo si falta registrarla`() {
        val date = today.plusDays(21)
        val exam = UpcomingExam(Exam(1, subject, date), 21)
        assertEquals(date, state(found = date).found)
        assertEquals(null, state(listOf(exam), found = date).found)
        assertEquals(date.plusDays(7), state(listOf(exam), found = date.plusDays(7)).found)
        // Ya es la de otro examen de la materia.
        val second = UpcomingExam(Exam(2, subject, date.plusDays(7)), 28)
        assertEquals(null, state(listOf(exam, second), found = date.plusDays(7)).found)
    }

    @Test
    fun `cuenta lo que hay en el cuaderno de ahora o, sin cuaderno, en apuntes`() {
        val notes = listOf(note(), note(type = NoteType.PDF), note(notebookId = 3), note(state = UploadState.WAITING, notebookId = null))
        assertEquals(listOf(1, 1, 1), state(notes = notes).run { listOf(photos, files, pending) })
        assertEquals(listOf(3, 1), state(notes = notes, notebook = null).run { listOf(photos, files) })
    }

    @Test
    fun `no hay nada si ni en el cuaderno ni en camino`() {
        assertTrue(state().nothing)
        assertTrue(state(notes = listOf(note(state = UploadState.FAILED))).nothing)
        assertFalse(state(notes = listOf(note(state = UploadState.WAITING, notebookId = null))).nothing)
        assertFalse(state(notes = listOf(note(kind = NoteKind.SYLLABUS, type = NoteType.PDF))).nothing)
    }
}
