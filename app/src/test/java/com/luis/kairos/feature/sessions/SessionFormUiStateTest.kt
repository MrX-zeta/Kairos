package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionFormUiStateTest {
    private val today = LocalDate.of(2026, 12, 23)
    private val networks = Subject(1, "Redes", "Re", SubjectColor.BLUE)
    private val calculus = Subject(2, "Cálculo", "Ca", SubjectColor.VIOLET)
    private val six = LocalTime.of(18, 0)

    private fun state(
        edited: SessionForm?,
        original: PlannedSession? = null,
        subjects: List<Subject> = listOf(networks, calculus),
        now: LocalDateTime = today.atTime(9, 30),
    ) = sessionFormUiState(edited, original, subjects, Settings(), now)

    @Test
    fun `una nueva es para hoy y pide materia y hora`() {
        val state = state(null)
        assertTrue(state.isNew)
        assertFalse(state.changed)
        assertEquals(today, state.date)
        assertNull(state.session)
        assertNull(state.end)
        assertNull(state(SessionForm(subjectId = 1)).session)
        assertNull(state(SessionForm(start = six)).session)
        assertEquals(PlannedSession(0, networks, today, six, count = 4), state(SessionForm(1, start = six)).session)
    }

    @Test
    fun `termina despues de la ultima sesion y sus descansos`() {
        // El caso de Figma: cuatro de 25 y tres descansos de 5.
        assertEquals(LocalTime.of(19, 55), state(SessionForm(start = six)).end)
        val minutes = mapOf(1 to 25, 2 to 55, 4 to 115, 5 to 155, 8 to 245, 9 to 285, 12 to 375)
        minutes.forEach { (sessions, expected) -> assertEquals(expected, Settings().studyMinutes(sessions)) }
        assertEquals(LocalTime.of(1, 25), state(SessionForm(start = LocalTime.of(23, 30))).end)
    }

    @Test
    fun `una hora que ya paso no se guarda, pero la de otro dia si`() {
        val past = SessionForm(subjectId = 1, start = LocalTime.of(9, 29))
        assertTrue(state(past).inPast)
        assertNull(state(past).session)
        // Se dice aunque falte elegir la materia.
        assertTrue(state(past.copy(subjectId = null)).inPast)
        assertFalse(state(past.copy(start = LocalTime.of(9, 30))).inPast)
        assertFalse(state(past.copy(date = today.plusDays(1))).inPast)
    }

    @Test
    fun `el numero de sesiones tiene tope`() {
        listOf(0, 13).forEach { assertNull(state(SessionForm(1, start = six, count = it)).session) }
        listOf(1, 12).forEach { assertEquals(it, state(SessionForm(1, start = six, count = it)).session?.count) }
    }

    @Test
    fun `con una sola materia ya viene elegida y no cuenta como cambio`() {
        val state = state(null, subjects = listOf(networks))
        assertEquals(networks, state.subject)
        assertFalse(state.changed)
    }

    @Test
    fun `al editar conserva el id y lo que no se toca`() {
        val original = PlannedSession(7, networks, today.plusDays(2), six, count = 2, notify = false)
        val untouched = state(null, original)
        assertFalse(untouched.isNew)
        assertFalse(untouched.changed)
        assertEquals(original, untouched.session)
        val edited = state(untouched.form.copy(count = 3), original)
        assertTrue(edited.changed)
        assertEquals(original.copy(count = 3), edited.session)
    }

    @Test
    fun `lo elegido sobrevive a que Android cierre el proceso`() {
        val form = SessionForm(2, today.plusDays(1), six, count = 6, notify = false)
        val bytes = ByteArrayOutputStream().also { ObjectOutputStream(it).writeObject(form) }.toByteArray()
        assertEquals(form, ObjectInputStream(ByteArrayInputStream(bytes)).readObject())
    }
}
