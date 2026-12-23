package com.luis.kairos.feature.home

import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.PriorityLevel
import com.luis.kairos.core.timer.TimerState
import com.luis.kairos.core.timer.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeUiStateTest {
    private val settings = Settings(shortBreakMinutes = 10, longBreakMinutes = 20)

    private fun state(phase: Phase, session: Int, status: TimerStatus = TimerStatus.RUNNING) =
        homeUiState(TimerState(phase, status, session = session), settings, emptyList())

    @Test
    fun `una concentración anuncia el descanso corto con los minutos de los ajustes`() {
        val state = state(Phase.FOCUS, session = 2)
        assertEquals(2, state.session)
        assertEquals(Next.Break(long = false, minutes = 10), state.next)
    }

    @Test
    fun `la sesión 4 anuncia el descanso largo`() {
        assertEquals(Next.Break(long = true, minutes = 20), state(Phase.FOCUS, session = 4).next)
    }

    @Test
    fun `un descanso corto dice la sesión que terminó y la que sigue`() {
        val state = state(Phase.SHORT_BREAK, session = 3)
        assertEquals(2, state.session)
        assertEquals(Next.Focus(3), state.next)
    }

    @Test
    fun `si se saltó la primera sesión, el descanso no presume ninguna terminada`() {
        assertEquals(0, state(Phase.SHORT_BREAK, session = 1).session)
    }

    @Test
    fun `el descanso largo termina la sesión 4 y vuelve a la 1`() {
        val state = state(Phase.LONG_BREAK, session = 4)
        assertEquals(4, state.session)
        assertEquals(Next.Focus(1), state.next)
    }

    @Test
    fun `en pausa o detenido se anuncia lo mismo que en marcha`() {
        Phase.entries.forEach { phase ->
            val running = state(phase, session = 2)
            listOf(TimerStatus.PAUSED, TimerStatus.IDLE).forEach { status ->
                val other = state(phase, session = 2, status)
                assertEquals(running.session to running.next, other.session to other.next)
                assertEquals(status, other.timer.status)
            }
        }
    }

    private fun overview(id: Long, examInDays: Int?) =
        SubjectOverview(Subject(id, "Materia $id", "M$id", SubjectColor.entries.first()), 12, 18_000_000, examInDays)

    private fun subjects(current: Long?, vararg overviews: SubjectOverview) =
        homeUiState(TimerState(subjectId = current), settings, overviews.toList()).subjects.orEmpty()

    @Test
    fun `la materia en curso va primero con sus horas y las demás conservan su orden`() {
        val subjects = subjects(3, overview(1, 6), overview(2, 15), overview(3, 1), overview(4, null))
        assertEquals(listOf(3L, 1L, 2L, 4L), subjects.map { it.overview.subject.id })
        assertEquals(
            listOf(PriorityLevel.NOW, PriorityLevel.HIGH, PriorityLevel.MEDIUM, PriorityLevel.NORMAL),
            subjects.map { it.level },
        )
        assertEquals(SubjectDetail.Studied(5.0), subjects.first().detail)
    }

    @Test
    fun `una materia en curso que ya no existe no cambia nada`() {
        val subjects = subjects(9, overview(1, 6), overview(2, null))
        assertEquals(listOf(1L, 2L), subjects.map { it.overview.subject.id })
        assertEquals(listOf(PriorityLevel.HIGH, PriorityLevel.NORMAL), subjects.map { it.level })
    }

    @Test
    fun `con examen cercano se ven los días y con uno lejano, las horas`() {
        val details = mapOf(
            0 to SubjectDetail.ExamToday,
            1 to SubjectDetail.ExamTomorrow,
            6 to SubjectDetail.ExamInDays(6),
            21 to SubjectDetail.ExamInDays(21),
            22 to SubjectDetail.Studied(5.0),
        )
        assertEquals(details, details.mapValues { (days, _) -> subjects(null, overview(1, days)).single().detail })
    }

    @Test
    fun `mientras se leen, las materias no pasan por vacías`() {
        assertNull(homeUiState(TimerState(), settings, overviews = null).subjects)
    }
}
