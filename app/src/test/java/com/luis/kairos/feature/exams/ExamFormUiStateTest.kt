package com.luis.kairos.feature.exams

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamFormUiStateTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val networks = Subject(1, "Redes", "Re", SubjectColor.BLUE)
    private val calculus = Subject(2, "Cálculo", "Ca", SubjectColor.VIOLET)
    private val both = listOf(networks, calculus)

    @Test
    fun `uno nuevo pide materia y dia`() {
        val state = examFormUiState(null, null, both, today)
        assertTrue(state.isNew)
        assertFalse(state.changed)
        assertNull(state.subject)
        assertNull(state.exam)
        assertNull(examFormUiState(ExamForm(subjectId = 1), null, both, today).exam)
        assertNull(examFormUiState(ExamForm(date = today), null, both, today).exam)
    }

    @Test
    fun `con una sola materia ya viene elegida y no cuenta como cambio`() {
        val state = examFormUiState(null, null, listOf(networks), today)
        assertEquals(networks, state.subject)
        assertFalse(state.changed)
        // Se registró la primera materia con el formulario ya empezado.
        assertEquals(networks, examFormUiState(ExamForm(date = today), null, listOf(networks), today).exam?.subject)
    }

    @Test
    fun `desde una materia ya viene elegida`() {
        val state = examFormUiState(null, null, both, today, subjectId = 2)
        assertEquals(calculus, state.subject)
        assertFalse(state.changed)
    }

    @Test
    fun `se guarda sin hora y con sus dos avisos`() {
        val state = examFormUiState(ExamForm(subjectId = 2, date = today), null, both, today)
        assertEquals(Exam(0, calculus, today, start = null, remindWeek = true, remindDay = true), state.exam)
        assertTrue(state.changed)
    }

    @Test
    fun `no acepta un dia pasado ni a mas de un ano`() {
        listOf(today.minusDays(1), today.plusYears(1).plusDays(1)).forEach {
            assertNull(examFormUiState(ExamForm(subjectId = 1, date = it), null, both, today).exam)
        }
    }

    @Test
    fun `al editar conserva el id y lo que no se toca`() {
        val original = Exam(7, networks, today.plusDays(6), LocalTime.of(9, 0), remindWeek = false)
        val untouched = examFormUiState(null, original, both, today)
        assertFalse(untouched.isNew)
        assertFalse(untouched.changed)
        assertEquals(original, untouched.exam)
        val edited = examFormUiState(untouched.form.copy(date = today.plusDays(7)), original, both, today)
        assertEquals(original.copy(date = today.plusDays(7)), edited.exam)
        assertTrue(edited.changed)
    }

    @Test
    fun `si la materia se borra hay que elegir otra`() {
        val state = examFormUiState(ExamForm(subjectId = 9, date = today), null, both, today)
        assertNull(state.subject)
        assertNull(state.exam)
    }

    @Test
    fun `lo elegido se guarda y se lee si se cierra el proceso`() {
        val form = ExamForm(2, today, LocalTime.of(11, 30), remindWeek = false)
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(form) }.toByteArray()
        assertEquals(form, ObjectInputStream(ByteArrayInputStream(bytes)).readObject())
    }
}
