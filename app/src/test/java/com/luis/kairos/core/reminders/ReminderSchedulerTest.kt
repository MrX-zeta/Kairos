package com.luis.kairos.core.reminders

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.database.ExamDao
import com.luis.kairos.core.database.ExamEntity
import com.luis.kairos.core.database.ExamWithSubject
import com.luis.kairos.core.database.PlannedSessionDao
import com.luis.kairos.core.database.PlannedSessionEntity
import com.luis.kairos.core.database.PlannedSessionWithSubject
import com.luis.kairos.core.database.SubjectEntity
import com.luis.kairos.core.database.SubjectWithTimes
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderSchedulerTest {
    private val clock = FakeClock()
    private val exams = ExamRepository(FakeExamDao(), clock)
    private val sessions = PlannedSessionRepository(FakePlannedSessionDao(), clock)
    private val effects = FakeEffects()
    private var scheduler = newScheduler()

    @Test
    fun `un examen avisa siete dias y un dia antes a las seis de la tarde`() = runTest {
        saveExam(date("2027-01-20"))
        assertEquals(listOf("2027-01-13T18:00" to 7, "2027-01-19T18:00" to 1), upcomingExams())
        scheduler.sync()
        assertEquals("2027-01-13T18:00", effects.alarm())
    }

    @Test
    fun `solo se programa el aviso que se pidio`() = runTest {
        saveExam(date("2027-01-20"), day = false)
        saveExam(date("2027-02-20"), week = false)
        saveExam(date("2027-03-20"), week = false, day = false)
        assertEquals(listOf("2027-01-13T18:00" to 7, "2027-02-19T18:00" to 1), upcomingExams())
    }

    @Test
    fun `un aviso cuya hora ya paso no se manda`() = runTest {
        saveExam(date("2026-12-26"))
        assertEquals(listOf("2026-12-25T18:00" to 1), upcomingExams())

        saveExam(date("2026-12-23"))
        assertEquals(1, upcomingExams().size)

        // El teléfono estuvo apagado a esa hora y encendió después.
        clock.set("2026-12-25T18:05")
        restartProcess()
        scheduler.sync()
        assertNull(effects.alarmAt)
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @Test
    fun `el mismo dia todavia avisa a las 17 59 y ya no a las 18`() = runTest {
        saveExam(date("2026-12-30"), day = false)
        clock.set("2026-12-23T17:59")
        scheduler.sync()
        assertEquals("2026-12-23T18:00", effects.alarm())
        clock.set("2026-12-23T18:00")
        scheduler.sync()
        assertNull(effects.alarmAt)
    }

    @Test
    fun `al cambiar de zona avisa a las seis de la tarde de alla`() = runTest {
        saveExam(date("2027-01-20"), day = false)
        scheduler.sync()
        assertEquals(Instant.parse("2027-01-14T00:00:00Z"), effects.alarmAt)
        clock.zoneId = ZoneId.of("Europe/Madrid")
        scheduler.sync()
        assertEquals(Instant.parse("2027-01-13T17:00:00Z"), effects.alarmAt)
    }

    @Test
    fun `el horario de verano no mueve la hora del aviso`() = runTest {
        // En Nueva York el reloj se adelanta el 14 de marzo, entre un aviso y el otro.
        clock.zoneId = ZoneId.of("America/New_York")
        saveExam(date("2027-03-17"))
        assertEquals(
            listOf(Instant.parse("2027-03-10T23:00:00Z"), Instant.parse("2027-03-16T22:00:00Z")),
            scheduler.upcoming().map { it.at },
        )
    }

    @Test
    fun `archivar o borrar un examen quita su alarma aunque el proceso haya muerto`() = runTest {
        val archived = saveExam(date("2027-01-20"))
        val deleted = saveExam(date("2027-01-22"))
        scheduler.sync()
        exams.setArchived(archived, true)
        restartProcess()
        scheduler.sync()
        assertEquals("2027-01-15T18:00", effects.alarm())
        exams.delete(deleted)
        restartProcess()
        scheduler.sync()
        assertNull(effects.alarmAt)
    }

    @Test
    fun `al sonar avisa de todo lo de esa hora y programa lo siguiente`() = runTest {
        val first = saveExam(date("2027-01-20"), start = LocalTime.of(9, 0))
        // Un examen sin hora avisa igual.
        val second = saveExam(date("2027-01-20"), start = null, day = false)
        scheduler.sync()
        ringAlarm()
        assertEquals(listOf(first to 7, second to 7), effects.shownExams())
        assertEquals("2027-01-19T18:00", effects.alarm())
        ringAlarm()
        assertEquals(first to 1, effects.shownExams().last())
        assertNull(effects.alarmAt)
    }

    @Test
    fun `al sonar no avisa de un examen que cambio de fecha`() = runTest {
        val id = saveExam(date("2027-01-20"))
        scheduler.sync()
        val rung = checkNotNull(effects.alarmAt)
        saveExam(date("2027-01-27"), id = id)
        clock.now = rung
        scheduler.ring(rung)
        assertEquals(emptyList<Reminder>(), effects.shown)
        assertEquals("2027-01-20T18:00", effects.alarm())
    }

    @Test
    fun `una alarma que llega otro dia no avisa`() = runTest {
        saveExam(date("2027-01-20"), day = false)
        scheduler.sync()
        val rung = checkNotNull(effects.alarmAt)
        clock.now = rung + Duration.ofHours(7)
        scheduler.ring(rung)
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @Test
    fun `una alarma adelantada por el reloj no se repite`() = runTest {
        saveExam(date("2027-01-20"), day = false)
        scheduler.sync()
        val rung = checkNotNull(effects.alarmAt)
        clock.now = rung.minusMillis(5)
        scheduler.ring(rung)
        assertEquals(1, effects.shown.size)
        assertNull(effects.alarmAt)
    }

    @Test
    fun `una sesion programada avisa a su hora solo si se pidio`() = runTest {
        saveSession("2026-12-23T16:30", notify = false)
        val id = saveSession("2026-12-24T16:30", notify = true)
        scheduler.sync()
        assertEquals("2026-12-24T16:30", effects.alarm())
        ringAlarm()
        assertEquals(listOf(id), effects.shown.map { (it as Reminder.OfSession).session.id })
        assertNull(effects.alarmAt)
    }

    @Test
    fun `recalcular dos veces da lo mismo`() = runTest {
        saveExam(date("2027-01-20"))
        saveSession("2026-12-24T16:30", notify = true)
        scheduler.sync()
        val alarm = effects.alarmAt
        val upcoming = scheduler.upcoming()
        scheduler.sync()
        assertEquals(alarm, effects.alarmAt)
        assertEquals(upcoming, scheduler.upcoming())
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `un cambio en los datos recalcula solo`() = runTest {
        backgroundScope.launch { scheduler.watch() }
        runCurrent()
        assertNull(effects.alarmAt)
        val id = saveExam(date("2027-01-20"))
        runCurrent()
        assertEquals("2027-01-13T18:00", effects.alarm())
        exams.setArchived(id, true)
        runCurrent()
        assertNull(effects.alarmAt)
    }

    private fun newScheduler() = ReminderScheduler(exams, sessions, clock, effects)

    /** La alarma sigue en Android; lo que había en memoria, no. */
    private fun restartProcess() {
        scheduler = newScheduler()
    }

    private suspend fun ringAlarm() {
        val at = checkNotNull(effects.alarmAt) { "no hay alarma" }
        clock.now = at.plusMillis(300)
        scheduler.ring(at)
    }

    private suspend fun upcomingExams() =
        scheduler.upcoming().map { local(it.at) to (it as Reminder.OfExam).daysBefore }

    private suspend fun saveExam(
        date: LocalDate,
        week: Boolean = true,
        day: Boolean = true,
        start: LocalTime? = null,
        id: Long = 0,
    ) = saved(exams.save(Exam(id, SUBJECT, date, start, week, day)))

    private suspend fun saveSession(start: String, notify: Boolean): Long {
        val at = LocalDateTime.parse(start)
        return saved(
            sessions.save(
                PlannedSession(
                    subject = SUBJECT, date = at.toLocalDate(), start = at.toLocalTime(), count = 4, notify = notify,
                ),
            ),
        )
    }

    private fun saved(result: SaveResult) = (result as SaveResult.Saved).id

    private fun date(text: String) = LocalDate.parse(text)

    private fun local(at: Instant) = at.atZone(clock.zone).toLocalDateTime().toString()

    private fun FakeEffects.alarm() = alarmAt?.let(::local)

    private fun FakeEffects.shownExams() = shown.map { (it as Reminder.OfExam).exam.id to it.daysBefore }

    private class FakeClock : Clock() {
        var zoneId: ZoneId = ZoneId.of("America/Mexico_City")
        lateinit var now: Instant

        init {
            set("2026-12-23T09:30")
        }

        fun set(local: String) {
            now = LocalDateTime.parse(local).atZone(zoneId).toInstant()
        }

        override fun instant() = now
        override fun getZone() = zoneId
        override fun withZone(zone: ZoneId): Clock = error("no se usa")
    }

    private class FakeEffects : ReminderEffects {
        var alarmAt: Instant? = null
        val shown = mutableListOf<Reminder>()

        override fun schedule(at: Instant?) {
            alarmAt = at
        }

        override fun show(reminder: Reminder) {
            shown += reminder
        }
    }

    private class FakeExamDao : ExamDao {
        private val rows = MutableStateFlow(emptyList<ExamEntity>())

        override fun observeActive() = rows.map { rows ->
            rows.filter { it.archivedAt == null }.map { ExamWithSubject(it, SUBJECT_ROW) }
        }

        override suspend fun find(id: Long) = rows.value.find { it.id == id }

        override suspend fun upsert(exam: ExamEntity): Long {
            val id = if (exam.id == 0L) rows.value.size + 1L else exam.id
            rows.update { rows -> rows.filter { it.id != id } + exam.copy(id = id) }
            return if (exam.id == 0L) id else -1
        }

        override suspend fun setArchivedAt(id: Long, archivedAt: Long?) =
            rows.update { rows -> rows.map { if (it.id == id) it.copy(archivedAt = archivedAt) else it } }

        override suspend fun delete(id: Long) = rows.update { rows -> rows.filter { it.id != id } }
    }

    private class FakePlannedSessionDao : PlannedSessionDao {
        private val rows = MutableStateFlow(emptyList<PlannedSessionEntity>())

        override fun observeFrom(fromDate: Long) = rows.map { rows ->
            rows.filter { it.date >= fromDate }.map { PlannedSessionWithSubject(it, SUBJECT_ROW) }
        }

        override suspend fun upsert(session: PlannedSessionEntity): Long {
            val id = rows.value.size + 1L
            rows.update { it + session.copy(id = id) }
            return id
        }

        override suspend fun delete(id: Long) = rows.update { rows -> rows.filter { it.id != id } }
    }

    private companion object {
        val SUBJECT = Subject(id = 5, name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE)
        val SUBJECT_ROW = SubjectWithTimes(
            SubjectEntity(
                id = 5, name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE, teacher = null, createdAt = 0,
            ),
            times = emptyList(),
        )
    }
}
