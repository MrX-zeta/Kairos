package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionsUiStateTest {
    private val wednesday = LocalDate.of(2026, 7, 22)

    private fun subject(name: String, vararg hours: Pair<String, String>, day: DayOfWeek = DayOfWeek.WEDNESDAY) = Subject(
        name = name,
        symbol = name.take(2),
        color = SubjectColor.GREEN,
        classTimes = hours.map { (start, end) -> ClassTime(day, LocalTime.parse(start), LocalTime.parse(end)) },
    )

    private fun state(vararg subjects: Subject, now: LocalDateTime = wednesday.atTime(6, 0), picked: PickedDay? = null) =
        sessionsUiState(subjects.toList(), planned = emptyList(), now, picked)

    /** «7:00 Redes» para una clase, «9:00 +60» para un hueco. */
    private fun SessionsUiState.summary() = schedule.map {
        when (it) {
            is ScheduleItem.Lesson -> "${it.start} ${it.subject.name}"
            is ScheduleItem.Free -> "${it.start} +${it.minutes}"
        }
    }

    private fun SessionsUiState.current() =
        schedule.filterIsInstance<ScheduleItem.Lesson>().filter { it.now }.map { it.subject.name }

    @Test
    fun `una sesión programada deja la lista al pasar su minuto`() {
        val networks = subject("Redes")
        val sessions = listOf(18, 19).map { PlannedSession(it.toLong(), networks, wednesday, LocalTime.of(it, 0), count = 4) }
        fun ids(now: LocalDateTime) = sessionsUiState(listOf(networks), sessions, now, picked = null).planned.map { it.id }
        assertEquals(listOf(18L, 19L), ids(wednesday.atTime(18, 0)))
        assertEquals(listOf(19L), ids(wednesday.atTime(18, 1)))
    }

    @Test
    fun `ordena las clases del día y muestra el hueco entre ellas`() {
        val state = state(subject("Cálculo", "12:00" to "14:00"), subject("Redes", "07:00" to "09:00"), subject("Datos", "09:00" to "10:30"))
        assertEquals(listOf("07:00 Redes", "09:00 Datos", "10:30 +90", "12:00 Cálculo"), state.summary())
    }

    @Test
    fun `dos clases que se enciman aparecen las dos y el hueco cuenta desde que termina la última`() {
        val state = state(subject("Redes", "07:00" to "11:00"), subject("Datos", "08:00" to "09:00"), subject("Cálculo", "12:00" to "13:00"))
        assertEquals(listOf("07:00 Redes", "08:00 Datos", "11:00 +60", "12:00 Cálculo"), state.summary())
    }

    @Test
    fun `una materia con dos horas el mismo día aparece dos veces`() {
        val state = state(subject("Redes", "07:00" to "08:00", "10:00" to "11:00"))
        assertEquals(listOf("07:00 Redes", "08:00 +120", "10:00 Redes"), state.summary())
    }

    @Test
    fun `la clase en curso empieza con su minuto y deja de serlo al terminar`() {
        val subjects = arrayOf(subject("Redes", "07:00" to "09:00"), subject("Datos", "09:00" to "11:00"))
        assertEquals(emptyList<String>(), state(*subjects, now = wednesday.atTime(6, 59)).current())
        assertEquals(listOf("Redes"), state(*subjects, now = wednesday.atTime(7, 0)).current())
        assertEquals(listOf("Datos"), state(*subjects, now = wednesday.atTime(9, 0)).current())
        assertEquals(emptyList<String>(), state(*subjects, now = wednesday.atTime(11, 0)).current())
    }

    @Test
    fun `otro día a la misma hora no tiene clase en curso`() {
        val monday = PickedDay(DayOfWeek.MONDAY, wednesday)
        val state = state(subject("Redes", "07:00" to "09:00", day = DayOfWeek.MONDAY), now = wednesday.atTime(8, 0), picked = monday)
        assertEquals(listOf("07:00 Redes"), state.summary())
        assertEquals(emptyList<String>(), state.current())
    }

    @Test
    fun `abre en hoy, y en fin de semana en lunes sin clase en curso`() {
        assertEquals(DayOfWeek.WEDNESDAY, state().day)
        val redes = subject("Redes", "07:00" to "09:00", day = DayOfWeek.MONDAY)
        listOf(3L, 4L).forEach { days ->
            val weekend = state(redes, now = wednesday.plusDays(days).atTime(8, 0))
            assertEquals(DayOfWeek.MONDAY, weekend.day)
            assertEquals(emptyList<String>(), weekend.current())
        }
    }

    @Test
    fun `el día elegido se respeta hoy y mañana vuelve a abrir en hoy`() {
        val friday = PickedDay(DayOfWeek.FRIDAY, wednesday)
        assertEquals(DayOfWeek.FRIDAY, state(picked = friday).day)
        assertEquals(DayOfWeek.THURSDAY, state(now = wednesday.plusDays(1).atTime(0, 0), picked = friday).day)
    }

    @Test
    fun `un día sin clases queda vacío`() {
        assertTrue(state(subject("Redes", "07:00" to "09:00", day = DayOfWeek.FRIDAY)).schedule.isEmpty())
    }
}
