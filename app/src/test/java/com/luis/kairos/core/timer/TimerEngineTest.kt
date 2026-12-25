package com.luis.kairos.core.timer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Phase.FOCUS
import com.luis.kairos.core.data.Phase.LONG_BREAK
import com.luis.kairos.core.data.Phase.SHORT_BREAK
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.database.SessionLogDao
import com.luis.kairos.core.database.SessionLogEntity
import com.luis.kairos.core.database.SessionLogWithSubject
import com.luis.kairos.core.timer.TimerStatus.IDLE
import com.luis.kairos.core.timer.TimerStatus.PAUSED
import com.luis.kairos.core.timer.TimerStatus.RUNNING
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimerEngineTest {
    @Test
    fun `empezar programa el fin y solo cuenta el reloj`() = onPhone {
        engine.start()
        assertState(FOCUS, RUNNING, session = 1, left = 25 * MIN)
        assertEquals(clock.elapsed + 25 * MIN, effects.alarmAt)

        clock.advance(10 * MIN)
        assertState(FOCUS, RUNNING, session = 1, left = 15 * MIN)
    }

    @Test
    fun `pausar conserva el tiempo restante`() = onPhone {
        engine.start()
        clock.advance(10 * MIN)
        engine.pause()
        assertNull(effects.alarmAt)
        clock.advance(HOUR)
        engine.sync()
        assertState(FOCUS, PAUSED, session = 1, left = 15 * MIN)
        assertEquals(emptyList<SessionLogEntity>(), dao.rows)
    }

    @Test
    fun `reanudar sigue donde iba y la pausa no cuenta como tiempo activo`() = onPhone {
        val startedAt = clock.wall
        engine.start()
        clock.advance(10 * MIN)
        engine.pause()
        clock.advance(7 * MIN)
        engine.resume()
        assertState(FOCUS, RUNNING, session = 1, left = 15 * MIN)

        ringAlarm()
        assertRow(dao.rows.single(), FOCUS, startedAt, startedAt + 32 * MIN, activeMs = 25 * MIN, completed = true)
    }

    @Test
    fun `saltar la concentracion arranca el descanso sin avanzar el ciclo`() = onPhone {
        val startedAt = clock.wall
        engine.start()
        clock.advance(10 * MIN)
        engine.skip()
        assertState(SHORT_BREAK, RUNNING, session = 1, left = 5 * MIN)
        assertRow(dao.rows.single(), FOCUS, startedAt, clock.wall, activeMs = 10 * MIN, completed = false)
        // Saltar es una orden de la persona: no hace falta avisarle.
        assertEquals(emptyList<Phase>(), effects.ended)

        ringAlarm()
        assertState(FOCUS, RUNNING, session = 1, left = 25 * MIN)
    }

    @Test
    fun `saltar en pausa registra solo el tiempo activo`() = onPhone {
        val startedAt = clock.wall
        engine.start()
        clock.advance(10 * MIN)
        engine.pause()
        clock.advance(20 * MIN)
        engine.skip()
        assertState(SHORT_BREAK, RUNNING, session = 1, left = 5 * MIN)
        assertRow(dao.rows.single(), FOCUS, startedAt, startedAt + 30 * MIN, activeMs = 10 * MIN, completed = false)
    }

    @Test
    fun `terminar en pausa guarda solo el tiempo activo y vuelve a la sesion 1, aunque se toque dos veces`() = onPhone {
        engine.selectSubject(NETWORKS)
        engine.start()
        ringAlarm()
        ringAlarm()
        val startedAt = clock.wall
        clock.advance(10 * MIN)
        engine.pause()
        clock.advance(20 * MIN)
        List(2) { scope.launch { engine.end() } }.forEach { it.join() }

        assertState(FOCUS, IDLE, session = 1, left = 25 * MIN)
        assertNull(effects.alarmAt)
        assertEquals(3, dao.rows.size)
        assertRow(dao.rows.last(), FOCUS, startedAt, startedAt + 30 * MIN, activeMs = 10 * MIN, completed = false)
        assertEquals(NETWORKS, engine.state.value.subjectId)
        killProcess()
        engine.sync()
        assertState(FOCUS, IDLE, session = 1, left = 25 * MIN)
    }

    @Test
    fun `terminar en la pausa del descanso lo guarda incompleto`() = onPhone {
        engine.start()
        ringAlarm()
        val startedAt = clock.wall
        clock.advance(2 * MIN)
        engine.pause()
        engine.end()
        assertState(FOCUS, IDLE, session = 1, left = 25 * MIN)
        assertEquals(2, dao.rows.size)
        assertRow(dao.rows.last(), SHORT_BREAK, startedAt, clock.wall, activeMs = 2 * MIN, completed = false)
    }

    @Test
    fun `sin pausa no se puede terminar`() = onPhone {
        engine.end()
        engine.start()
        clock.advance(MIN)
        engine.end()
        assertState(FOCUS, RUNNING, session = 1, left = 24 * MIN)
        assertEquals(emptyList<SessionLogEntity>(), dao.rows)
    }

    @Test
    fun `saltar el descanso arranca la siguiente concentracion`() = onPhone {
        engine.start()
        ringAlarm()
        clock.advance(MIN)
        engine.skip()
        assertState(FOCUS, RUNNING, session = 2, left = 25 * MIN)
        assertEquals(listOf(true, false), dao.rows.map { it.completed })
    }

    @Test
    fun `cuatro sesiones llevan al descanso largo y el ciclo termina detenido`() = onPhone {
        val startedAt = clock.wall
        engine.start()
        // Nadie toca la app: solo suena la alarma, siempre un poco tarde.
        repeat(8) { ringAlarm(late = 300) }

        assertState(FOCUS, IDLE, session = 1, left = 25 * MIN)
        assertNull(effects.alarmAt)
        val phases = listOf(FOCUS, SHORT_BREAK, FOCUS, SHORT_BREAK, FOCUS, SHORT_BREAK, FOCUS, LONG_BREAK)
        assertEquals(phases, dao.rows.map { it.phase })
        assertEquals(phases, effects.ended)
        assertEquals(listOf(true), dao.rows.map { it.completed }.distinct())
        // Cada fase empieza donde acabó la anterior, sin acumular los retrasos.
        dao.rows.zipWithNext { a, b -> assertEquals(a.endedAt, b.startedAt) }
        assertEquals(startedAt + (4 * 25 + 3 * 5 + 15) * MIN, dao.rows.last().endedAt)
    }

    @Test
    fun `la materia de un aviso queda lista sin arrancar ni cambiar lo que ya se estudia`() = onPhone {
        engine.suggestSubject(NETWORKS)
        assertEquals(NETWORKS, engine.state.value.subjectId)
        assertState(FOCUS, IDLE, session = 1, left = 25 * MIN)

        engine.start()
        engine.suggestSubject(NETWORKS + 1)
        assertEquals(NETWORKS, engine.state.value.subjectId)
        engine.pause()
        engine.suggestSubject(NETWORKS + 1)
        assertEquals(NETWORKS, engine.state.value.subjectId)

        engine.skip()
        engine.suggestSubject(NETWORKS + 1)
        assertEquals(NETWORKS + 1, engine.state.value.subjectId)
    }

    @Test
    fun `empezar a repasar arranca la concentracion y no toca lo que ya corre`() = onPhone {
        engine.startFocus(NETWORKS)
        assertState(FOCUS, RUNNING, session = 1, left = 25 * MIN)
        clock.advance(5 * MIN)
        engine.startFocus(NETWORKS + 1)
        assertState(FOCUS, RUNNING, session = 1, left = 20 * MIN)
        engine.pause()
        engine.startFocus(NETWORKS + 1)
        assertState(FOCUS, PAUSED, session = 1, left = 20 * MIN)
        assertEquals(NETWORKS, engine.state.value.subjectId)
    }

    @Test
    fun `si esperaba un descanso, empezar a repasar va directo a concentrarse`() = onPhone {
        settings.update { it.copy(autoStartBreaks = false) }
        engine.start()
        ringAlarm()
        assertState(SHORT_BREAK, IDLE, session = 2, left = 5 * MIN)
        engine.startFocus(NETWORKS)
        assertState(FOCUS, RUNNING, session = 2, left = 25 * MIN)
        assertEquals(NETWORKS, engine.state.value.subjectId)
    }

    @Test
    fun `si el proceso muere la fase sigue igual`() = onPhone {
        engine.selectSubject(NETWORKS)
        engine.start()
        clock.advance(10 * MIN)
        killProcess()
        clock.advance(5 * MIN)
        engine.sync()
        assertState(FOCUS, RUNNING, session = 1, left = 10 * MIN)
        assertEquals(clock.elapsed + 10 * MIN, effects.alarmAt)
        assertEquals(NETWORKS, engine.state.value.subjectId)
    }

    @Test
    fun `una fase que termino con la app cerrada se cierra a su hora real y no da por estudiada la siguiente`() =
        onPhone {
            val startedAt = clock.wall
            engine.start()
            killProcess()
            clock.advance(2 * HOUR)
            engine.sync()
            assertRow(dao.rows.single(), FOCUS, startedAt, startedAt + 25 * MIN, activeMs = 25 * MIN, completed = true)
            assertState(SHORT_BREAK, IDLE, session = 2, left = 5 * MIN)
            assertNull(effects.alarmAt)
        }

    @Test
    fun `hasta un minuto tarde la siguiente fase sigue sola`() = onPhone {
        engine.start()
        ringAlarm(late = MIN)
        assertState(SHORT_BREAK, RUNNING, session = 2, left = 4 * MIN)
        ringAlarm(late = MIN + 1)
        assertState(FOCUS, IDLE, session = 2, left = 25 * MIN)
    }

    @Test
    fun `cambiar la hora del telefono no altera el tiempo`() = onPhone {
        engine.start()
        clock.advance(10 * MIN)
        clock.wall -= 3 * HOUR
        engine.sync()
        assertState(FOCUS, RUNNING, session = 1, left = 15 * MIN)

        // La hora corregida queda guardada: si después se reinicia, la fase no se alarga.
        clock.reboot(offMs = 5 * MIN)
        killProcess()
        engine.sync()
        assertState(FOCUS, RUNNING, session = 1, left = 10 * MIN)
        ringAlarm()
        assertRow(
            dao.rows.single(), FOCUS, clock.wall - 25 * MIN, clock.wall, activeMs = 25 * MIN, completed = true,
        )
    }

    @Test
    fun `tras reiniciar el telefono manda la hora de pared`() = onPhone {
        engine.start()
        clock.advance(10 * MIN)
        clock.reboot(offMs = 4 * MIN)
        killProcess()
        engine.sync()
        assertState(FOCUS, RUNNING, session = 1, left = 11 * MIN)
        assertEquals(clock.elapsed + 11 * MIN, effects.alarmAt)
    }

    @Test
    fun `si termino con el telefono apagado se registra a su hora`() = onPhone {
        val startedAt = clock.wall
        engine.start()
        clock.advance(10 * MIN)
        clock.reboot(offMs = HOUR)
        killProcess()
        engine.sync()
        assertRow(dao.rows.single(), FOCUS, startedAt, startedAt + 25 * MIN, activeMs = 25 * MIN, completed = true)
        assertState(SHORT_BREAK, IDLE, session = 2, left = 5 * MIN)
    }

    @Test
    fun `si el telefono arranca con el reloj atrasado la fase no dura de mas`() = onPhone {
        engine.start()
        clock.advance(10 * MIN)
        clock.reboot(offMs = -24 * HOUR)
        killProcess()
        engine.sync()
        assertState(FOCUS, RUNNING, session = 1, left = 25 * MIN)
    }

    @Test
    fun `una pausa sobrevive a un reinicio`() = onPhone {
        engine.start()
        clock.advance(10 * MIN)
        engine.pause()
        clock.reboot(offMs = 3 * HOUR)
        killProcess()
        engine.sync()
        assertState(FOCUS, PAUSED, session = 1, left = 15 * MIN)
        assertEquals(emptyList<SessionLogEntity>(), dao.rows)
    }

    @Test
    fun `una alarma repetida no duplica el registro`() = onPhone {
        engine.start()
        ringAlarm()
        repeat(3) { engine.sync() }
        assertEquals(1, dao.rows.size)
        assertEquals(listOf(FOCUS), effects.ended)
    }

    @Test
    fun `morir despues de registrar y antes de guardar no duplica la fase`() = onPhone {
        engine.start()
        val unsaved = engine.state.value
        ringAlarm()
        store.write(unsaved)
        killProcess()
        // Los relojes nunca se leen en el mismo instante: la diferencia baila unos milisegundos.
        clock.wall += 3
        engine.sync()
        assertEquals(1, dao.rows.size)
        assertState(SHORT_BREAK, RUNNING, session = 2, left = 5 * MIN)
    }

    @Test
    fun `repetir una orden no cambia nada`() = onPhone {
        engine.resume()
        engine.pause()
        assertState(FOCUS, IDLE, session = 1, left = 25 * MIN)
        engine.start()
        clock.advance(MIN)
        engine.start()
        engine.resume()
        assertState(FOCUS, RUNNING, session = 1, left = 24 * MIN)
        engine.pause()
        clock.advance(MIN)
        engine.pause()
        engine.start()
        assertState(FOCUS, PAUSED, session = 1, left = 24 * MIN)
        engine.resume()
        clock.advance(MIN)
        engine.resume()
        assertState(FOCUS, RUNNING, session = 1, left = 23 * MIN)
    }

    @Test
    fun `dos toques seguidos en saltar solo saltan una fase`() = onPhone {
        engine.start()
        clock.advance(MIN)
        List(2) { scope.launch { engine.skip() } }.forEach { it.join() }
        engine.skip(from = FOCUS)
        assertState(SHORT_BREAK, RUNNING, session = 1, left = 5 * MIN)
        assertEquals(1, dao.rows.size)
    }

    @Test
    fun `dos ordenes a la vez se atienden una despues de otra`() = onPhone {
        engine.start()
        ringAlarm()
        clock.advance(5 * MIN)
        // Se toca Pausa justo cuando suena la alarma: la fase se cierra una vez y la pausa no se pierde.
        listOf(scope.launch { engine.pause() }, scope.launch { engine.sync() }).forEach { it.join() }
        assertState(FOCUS, PAUSED, session = 2, left = 25 * MIN)
        assertEquals(listOf(FOCUS, SHORT_BREAK), effects.ended)
    }

    @Test
    fun `con el inicio automatico apagado el descanso espera`() = onPhone {
        settings.update { it.copy(autoStartBreaks = false) }
        engine.start()
        ringAlarm()
        assertState(SHORT_BREAK, IDLE, session = 2, left = 5 * MIN)
        assertNull(effects.alarmAt)
        assertEquals(listOf(FOCUS), effects.ended)

        // El ajuste solo habla de descansos: al terminar uno, la concentración sí empieza sola.
        clock.advance(HOUR)
        engine.start()
        ringAlarm()
        assertState(FOCUS, RUNNING, session = 2, left = 25 * MIN)
    }

    @Test
    fun `borrar la materia en curso no detiene la fase y se registra sin materia`() = onPhone {
        engine.selectSubject(NETWORKS)
        engine.start()
        ringAlarm()
        engine.skip()
        dao.subjects -= NETWORKS
        ringAlarm()
        assertEquals(listOf(NETWORKS, NETWORKS, null), dao.rows.map { it.subjectId })
        assertState(SHORT_BREAK, RUNNING, session = 3, left = 5 * MIN)
    }

    @Test
    fun `un cambio de duracion vale de inmediato en reposo y desde la fase siguiente en marcha`() = onPhone {
        settings.update { it.copy(focusMinutes = 50) }
        engine.sync()
        assertState(FOCUS, IDLE, session = 1, left = 50 * MIN)

        engine.start()
        settings.update { it.copy(focusMinutes = 10, shortBreakMinutes = 15) }
        engine.sync()
        assertState(FOCUS, RUNNING, session = 1, left = 50 * MIN)
        ringAlarm()
        assertEquals(50 * MIN, dao.rows.single().plannedMs)
        assertState(SHORT_BREAK, RUNNING, session = 2, left = 15 * MIN)
    }

    private fun onPhone(test: suspend Phone.() -> Unit) = runTest { Phone(this).test() }

    internal class Phone(val scope: TestScope) {
        val clock = FakeClock()
        val dao = FakeDao()
        val effects = FakeEffects()
        val settings = SettingsRepository(MemoryStore())
        val store = TimerStore(MemoryStore())
        var engine = newEngine()

        /** Solo queda lo guardado en disco. */
        fun killProcess() {
            engine = newEngine()
            effects.alarmAt = null
        }

        /** Android despierta la app a la hora pedida. */
        suspend fun ringAlarm(late: Long = 0) {
            clock.advance(checkNotNull(effects.alarmAt) { "no hay alarma" } + late - clock.elapsed)
            engine.sync()
        }

        fun assertState(phase: Phase, status: TimerStatus, session: Int, left: Long) {
            val state = engine.state.value
            assertEquals(
                listOf(phase, status, session, left),
                listOf(state.phase, state.status, state.session, state.remainingMs(clock.elapsed)),
            )
        }

        private fun newEngine() =
            TimerEngine(store, settings, SessionLogRepository(dao, Clock.systemUTC()), clock, effects)
    }

    private fun assertRow(
        row: SessionLogEntity, phase: Phase, startedAt: Long, endedAt: Long, activeMs: Long, completed: Boolean,
    ) {
        assertEquals(
            listOf(phase, startedAt, endedAt, activeMs, completed),
            listOf(row.phase, row.startedAt, row.endedAt, row.activeMs, row.completed),
        )
    }

    /** El de verdad no puede reescribir su archivo en las pruebas de Windows. */
    private class MemoryStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
            // Como el disco: mientras se guarda puede llegar otra orden.
            yield()
            return transform(data.value).also { data.value = it }
        }
    }

    internal class FakeClock : TimerClock {
        var elapsed = 7 * HOUR
        var wall = 1_798_000_000_000
        private var boot = 3

        fun advance(ms: Long) {
            elapsed += ms
            wall += ms
        }

        fun reboot(offMs: Long) {
            wall += offMs
            elapsed = 20_000
            boot++
        }

        override fun elapsedMs() = elapsed
        override fun wallMs() = wall
        override fun bootCount() = boot
    }

    internal class FakeEffects : TimerEffects {
        var alarmAt: Long? = null
        val ended = mutableListOf<Phase>()

        override suspend fun apply(state: TimerState) {
            alarmAt = state.endsAtMs.takeIf { state.status == RUNNING }
        }

        override suspend fun onPhaseEnded(ended: SessionRecord, next: TimerState) {
            this.ended += ended.phase
        }
    }

    /** Con las dos reglas de la tabla: fase única y materia que exista. */
    internal class FakeDao : SessionLogDao {
        val rows = mutableListOf<SessionLogEntity>()
        var subjects = setOf(NETWORKS)

        override fun observeBetween(from: Long, to: Long): Flow<List<SessionLogWithSubject>> = emptyFlow()

        override fun observeFirstDate(): Flow<Long?> = emptyFlow()

        override suspend fun subjectExists(id: Long) = id in subjects

        override suspend fun insert(session: SessionLogEntity): Long {
            check(session.subjectId == null || session.subjectId in subjects) { "FOREIGN KEY" }
            if (rows.any { it.startedAt == session.startedAt && it.phase == session.phase }) return -1
            rows += session
            return rows.size.toLong()
        }
    }

    private companion object {
        const val MIN = 60_000L
        const val HOUR = 60 * MIN
        const val NETWORKS = 5L
    }
}
