package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyUiStateTest {
    /** Jueves. */
    private val today = LocalDate.of(2027, 1, 14)
    private val subject = Subject(1, "Redes", "Re", SubjectColor.BLUE)

    private fun note(date: LocalDate = today, kind: NoteKind = NoteKind.CLASS, state: UploadState = UploadState.READY) =
        Note(0, 1, kind, date, "", NoteType.PHOTO, null, state)

    private fun exam(days: Int, id: Long = 1) = UpcomingExam(Exam(id, subject, today.plusDays(days.toLong())), days)

    private fun state(exams: List<UpcomingExam> = emptyList(), notes: List<Note> = listOf(note()), form: StudyForm = StudyForm(), found: LocalDate? = null) =
        studyUiState(form, subject, exams, today, notes, Settings(), found)

    @Test
    fun `va sin apuntes si no hay clases ni temario, aunque haya planes`() {
        assertEquals(true, state(notes = emptyList()).noNotes)
        assertEquals(true, state(notes = listOf(note().copy(kind = NoteKind.PLAN))).noNotes)
        assertEquals(false, state(notes = listOf(note().copy(kind = NoteKind.SYLLABUS))).noNotes)
        assertEquals(false, state().noNotes)
    }

    @Test
    fun `propone la fecha del texto solo si falta registrarla`() {
        val date = today.plusDays(21)
        assertEquals(date, state(found = date).found)
        assertEquals(null, state(listOf(exam(21)), found = date).found)
        assertEquals(date.plusDays(7), state(listOf(exam(21)), found = date.plusDays(7)).found)
        // Ya es la de otro examen de la materia.
        assertEquals(null, state(listOf(exam(21), exam(28, id = 2)), found = date.plusDays(7)).found)
    }

    @Test
    fun `propone el parcial solo con el examen cerca y respeta lo elegido`() {
        assertFalse(state().wholeTerm)
        assertFalse(state(listOf(exam(8))).wholeTerm)
        assertTrue(state(listOf(exam(7))).wholeTerm)
        assertTrue(state(listOf(exam(0))).wholeTerm)
        assertFalse(state(listOf(exam(7)), form = StudyForm(wholeTerm = false)).wholeTerm)
        assertTrue(state(form = StudyForm(wholeTerm = true)).wholeTerm)
    }

    @Test
    fun `la ultima clase es la mas nueva y el temario no cuenta`() {
        val notes = listOf(note(today.minusDays(9)), note(today.minusDays(2)), note(kind = NoteKind.SYLLABUS))
        assertEquals(today.minusDays(2), state(notes = notes).lastClass)
        // Sin clases solo queda el parcial, aunque se haya elegido otra cosa.
        val none = state(notes = notes.takeLast(1), form = StudyForm(wholeTerm = false))
        assertEquals(null to true, none.lastClass to none.wholeTerm)
    }

    @Test
    fun `el plan dice si se sube, si espera internet o si fallo`() {
        val connected = GoogleState(GoogleStatus.CONNECTED)
        fun status(state: UploadState, uploading: Boolean) = planStatus(note(kind = NoteKind.PLAN, state = state), connected, uploading)
        assertEquals(PlanStatus.SENDING, status(UploadState.WAITING, true))
        assertEquals(PlanStatus.WAITING, status(UploadState.WAITING, false))
        // Google ya lo tiene: no hay que esperar a que lo lea.
        assertEquals(PlanStatus.READY, status(UploadState.PROCESSING, true))
        assertEquals(PlanStatus.READY, status(UploadState.READY, false))
        assertEquals(PlanStatus.FAILED, status(UploadState.FAILED, true))
        listOf(GoogleStatus.RECONNECT, GoogleState().status).forEach {
            assertEquals(PlanStatus.UNCONNECTED, planStatus(note(), GoogleState(it), true))
        }
    }
}
