package com.luis.kairos.core.reminders

import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.FakeExamDao
import com.luis.kairos.core.data.FakePreferences
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.SUBJECT_ROW
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.database.PlannedSessionDao
import com.luis.kairos.core.database.PlannedSessionEntity
import com.luis.kairos.core.database.PlannedSessionWithSubject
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
import kotlinx.coroutines.joinAll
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
    private val settings = MutableStateFlow(Settings())
    private val store = ReminderStore(FakePreferences())
    private val expiry = MutableStateFlow<Instant?>(null)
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

        // Primera instalación: lo de antes no se manda.
        clock.set("2026-12-25T18:05")
        scheduler.sync()
        assertNull(effects.alarmAt)
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @Test
    fun `apagado a las 18 y encendido a las 20 avisa una sola vez`() = runTest {
        val id = saveExam(date("2026-12-26"))
        scheduler.sync()
        turnOnAt("2026-12-25T20:00")
        assertEquals(listOf(id to 1), effects.shownExams())
        assertNull(effects.alarmAt)
        turnOnAt("2026-12-25T21:00")
        assertEquals(1, effects.shown.size)
    }

    @Test
    fun `encendido al día siguiente ya no avisa`() = runTest {
        saveExam(date("2026-12-26"))
        scheduler.sync()
        turnOnAt("2026-12-26T00:01")
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `un examen creado o movido después de las 18 para mañana no avisa`() = runTest {
        val moved = saveExam(date("2027-01-20"))
        backgroundScope.launch { scheduler.watch() }
        runCurrent()
        clock.set("2026-12-23T19:00")
        saveExam(date("2026-12-24"))
        saveExam(date("2026-12-24"), id = moved)
        runCurrent()
        turnOnAt("2026-12-23T20:00")
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @Test
    fun `sync y alarma casi a la vez dan un solo aviso`() = runTest {
        saveExam(date("2026-12-24"))
        scheduler.sync()
        val rung = checkNotNull(effects.alarmAt)
        clock.now = rung.plusMillis(200)
        listOf(launch { scheduler.sync() }, launch { scheduler.ring(rung) }, launch { scheduler.sync() }).joinAll()
        assertEquals(1, effects.shown.size)
        // Al revés, con la alarma unos milisegundos antes de su hora.
        clock.set("2026-12-24T09:00")
        saveExam(date("2026-12-25"))
        scheduler.sync()
        val next = checkNotNull(effects.alarmAt)
        clock.now = next.minusMillis(5)
        scheduler.ring(next)
        scheduler.sync()
        assertNull(effects.alarmAt)
        clock.now = next.plusMillis(5)
        scheduler.sync()
        assertEquals(2, effects.shown.size)
    }

    @Test
    fun `con el reloj atrasado y luego corregido no se repite ni se pierde`() = runTest {
        val first = saveExam(date("2026-12-24"))
        val second = saveExam(date("2026-12-25"))
        scheduler.sync()
        ringAlarm()
        assertEquals(listOf(first to 1), effects.shownExams())
        clock.set("2026-12-22T10:00")
        scheduler.sync()
        assertEquals("2026-12-24T18:00", effects.alarm())
        clock.set("2026-12-23T19:00")
        scheduler.sync()
        assertEquals(1, effects.shown.size)
        turnOnAt("2026-12-24T20:00")
        assertEquals(listOf(first to 1, second to 1), effects.shownExams())
    }

    @Test
    fun `un reloj adelantado por error no se come los avisos`() = runTest {
        val id = saveExam(date("2026-12-24"))
        scheduler.sync()
        clock.set("2027-03-01T10:00")
        scheduler.sync()
        assertNull(effects.alarmAt)
        clock.set("2026-12-23T10:00")
        scheduler.sync()
        ringAlarm()
        assertEquals(listOf(id to 1), effects.shownExams())
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `cada interruptor silencia solo su aviso y recalcula la alarma`() = runTest {
        saveExam(date("2027-01-20"))
        backgroundScope.launch { scheduler.watch() }
        runCurrent()
        settings.value = Settings(examWeekNotice = false)
        runCurrent()
        assertEquals("2027-01-19T18:00", effects.alarm())
        settings.value = Settings(examDayNotice = false)
        runCurrent()
        assertEquals("2027-01-13T18:00", effects.alarm())
        settings.value = Settings(examWeekNotice = false, examDayNotice = false)
        runCurrent()
        assertNull(effects.alarmAt)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `apagar, dejar pasar la hora y encender no manda el que pasó`() = runTest {
        saveExam(date("2026-12-24"))
        backgroundScope.launch { scheduler.watch() }
        runCurrent()
        settings.value = Settings(examDayNotice = false)
        runCurrent()
        clock.set("2026-12-23T18:30")
        settings.value = Settings()
        runCurrent()
        turnOnAt("2026-12-23T19:00")
        assertEquals(emptyList<Reminder>(), effects.shown)
    }

    @Test
    fun `una sesión programada avisa hasta 60 minutos tarde, aunque ya sea otro día`() = runTest {
        saveSession("2026-12-23T23:30", notify = true)
        saveSession("2026-12-24T12:00", notify = true)
        scheduler.sync()
        turnOnAt("2026-12-24T00:30")
        assertEquals(1, effects.shown.size)
        turnOnAt("2026-12-24T13:01")
        assertEquals(1, effects.shown.size)
    }

    @Test
    fun `el mismo dia avisa a las 18 y no queda alarma`() = runTest {
        saveExam(date("2026-12-30"), day = false)
        clock.set("2026-12-23T17:59")
        scheduler.sync()
        assertEquals("2026-12-23T18:00", effects.alarm())
        clock.set("2026-12-23T18:00")
        scheduler.sync()
        assertEquals(1, effects.shown.size)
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
    fun `el aviso sabe si su sesion sale de un repaso`() {
        val session = PlannedSession(1, Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE), date("2026-12-24"), LocalTime.of(16, 30), 1)
        val reminders = remindersFor(emptyList(), listOf(session, session.copy(id = 2)), Settings(), clock.zone, LocalTime.of(18, 0), studySessions = setOf(2L))
        assertEquals(listOf(1L to false, 2L to true), reminders.map { (it as Reminder.OfSession).session.id to it.study })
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

    @Test
    fun `el permiso de classroom avisa un dia antes de vencer y reconectar lo mueve`() = runTest {
        expiry.value = instant("2026-12-30T15:00")
        scheduler.sync()
        assertEquals("2026-12-29T15:00", effects.alarm())

        // Reconectar antes: el de antes ya no suena.
        expiry.value = instant("2027-01-04T10:00")
        scheduler.sync()
        assertEquals("2027-01-03T10:00", effects.alarm())
        ringAlarm()
        assertEquals(listOf(Reminder.OfAccount(instant("2027-01-03T10:00"), GoogleUse.CLASSROOM, instant("2027-01-04T10:00"))), effects.shown)

        expiry.value = null
        scheduler.sync()
        assertNull(effects.alarmAt)
    }

    @Test
    fun `con el teléfono apagado el aviso del permiso solo sale si aún no vence`() = runTest {
        expiry.value = instant("2026-12-30T15:00")
        scheduler.sync()
        turnOnAt("2026-12-30T14:00")
        assertEquals(1, effects.shown.size)

        expiry.value = instant("2027-01-06T15:00")
        scheduler.sync()
        turnOnAt("2027-01-06T16:00")
        assertEquals(1, effects.shown.size)
    }

    private fun newScheduler() =
        ReminderScheduler(exams, sessions, settings, store, clock, effects, accountExpiry = expiry.map { at -> listOfNotNull(at?.let { GoogleUse.CLASSROOM to it }).toMap() })

    private fun instant(local: String) = LocalDateTime.parse(local).atZone(clock.zone).toInstant()

    /** La alarma sigue en Android; lo que había en memoria, no. */
    private fun restartProcess() {
        scheduler = newScheduler()
    }

    private suspend fun turnOnAt(local: String) {
        clock.set(local)
        restartProcess()
        scheduler.sync()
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
    }
}
