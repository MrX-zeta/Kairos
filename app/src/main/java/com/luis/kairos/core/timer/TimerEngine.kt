package com.luis.kairos.core.timer

import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import java.time.Instant
import kotlin.math.abs
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Los relojes del teléfono. Si cambia `bootCount`, `elapsedMs` volvió a empezar. */
interface TimerClock {
    fun elapsedMs(): Long
    fun wallMs(): Long
    fun bootCount(): Int
}

/** Lo que el cronómetro provoca fuera de él: alarma, notificación, sonido y vibración. */
interface TimerEffects {
    /** Deja la alarma y el servicio de acuerdo con el estado. Repetirla no cambia nada. */
    suspend fun apply(state: TimerState)

    /** Una fase terminó sola; al saltarla no se llama. */
    suspend fun onPhaseEnded(ended: SessionRecord, next: TimerState)
}

/** El cronómetro. La verdad es la hora de fin guardada: nadie resta segundos. */
class TimerEngine(
    private val store: TimerStore,
    private val settings: SettingsRepository,
    private val log: SessionLogRepository,
    private val clock: TimerClock,
    private val effects: TimerEffects,
    private val phaseMs: (Settings, Phase) -> Long = Settings::phaseMs,
) {
    private val mutex = Mutex()
    private var loaded = false
    private val _state = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = _state.asStateFlow()

    suspend fun start() = change { timer, settings ->
        if (timer.status == TimerStatus.IDLE) timer.begin(settings, clock.elapsedMs()) else timer
    }

    /** Empieza a concentrarse en una materia. Lo que ya corre o está en pausa no se toca. */
    suspend fun startFocus(subjectId: Long) = change { timer, settings ->
        if (timer.status != TimerStatus.IDLE) return@change timer
        // Un descanso que esperaba no va antes.
        val focus = if (timer.phase == Phase.FOCUS) timer else timer.following(completed = false)
        focus.copy(subjectId = subjectId).begin(settings, clock.elapsedMs())
    }

    suspend fun pause() = change { timer, _ ->
        if (timer.status != TimerStatus.RUNNING) return@change timer
        timer.copy(status = TimerStatus.PAUSED, pausedLeftMs = timer.remainingMs(clock.elapsedMs()))
    }

    suspend fun resume() = change { timer, _ ->
        if (timer.status != TimerStatus.PAUSED) return@change timer
        timer.copy(status = TimerStatus.RUNNING, endsAtMs = clock.elapsedMs() + timer.pausedLeftMs)
    }

    /** `from` es la fase que veía quien lo pidió: un segundo toque, ya en la siguiente, no la salta. */
    suspend fun skip(from: Phase = state.value.phase) = change { timer, settings ->
        if (timer.phase != from) return@change timer
        val now = clock.elapsedMs()
        if (timer.status != TimerStatus.IDLE) log.record(timer.toRecord(now, completed = false))
        timer.following(completed = false).begin(settings, now)
    }

    /** Termina el ciclo en pausa: guarda el tiempo activo y queda detenido en la sesión 1. */
    suspend fun end() = change { timer, _ ->
        if (timer.status != TimerStatus.PAUSED) return@change timer
        log.record(timer.toRecord(clock.elapsedMs(), completed = false))
        timer.copy(phase = Phase.FOCUS, status = TimerStatus.IDLE, session = 1)
    }

    suspend fun selectSubject(id: Long?) = change { timer, _ -> timer.copy(subjectId = id) }

    /** Como [selectSubject], pero lo que ya se está estudiando no cambia de materia. */
    suspend fun suggestSubject(id: Long) = change { timer, _ ->
        if (timer.phase == Phase.FOCUS && timer.status != TimerStatus.IDLE) timer else timer.copy(subjectId = id)
    }

    /**
     * Pone el cronómetro al día: lee lo guardado, cierra lo que ya terminó y repite sus efectos.
     * Es lo que piden la alarma, el arranque, el cambio de hora y el cambio de ajustes.
     */
    suspend fun sync() = change { timer, _ -> timer }

    private suspend fun change(command: suspend (TimerState, Settings) -> TimerState) = mutex.withLock {
        // Si quien lo pidió se va a la mitad, no puede quedar un registro sin su cambio de fase o sin alarma.
        withContext(NonCancellable) {
            val current = settings.settings.first()
            val before = if (loaded) _state.value else store.read() ?: TimerState()
            var timer = before.onCurrentClock()
            var ended: SessionRecord? = null
            while (timer.status == TimerStatus.RUNNING && clock.elapsedMs() >= timer.endsAtMs) {
                val end = timer.endsAtMs
                ended = timer.toRecord(end, completed = true).also { log.record(it) }
                val next = timer.following(completed = true)
                val runs = clock.elapsedMs() - end <= MAX_LATE_MS && when (timer.phase) {
                    Phase.FOCUS -> current.autoStartBreaks
                    Phase.SHORT_BREAK -> true
                    Phase.LONG_BREAK -> false
                }
                // Empieza donde acabó la anterior: el retraso de la alarma no se acumula.
                timer = if (runs) next.begin(current, end) else next
            }
            timer = command(timer, current)
            if (timer.status == TimerStatus.IDLE) timer = timer.copy(durationMs = phaseMs(current, timer.phase))
            if (timer != before) store.write(timer)
            _state.value = timer
            loaded = true
            effects.apply(timer)
            ended?.let { effects.onPhaseEnded(it, timer) }
        }
    }

    /** La fase que sigue, sin empezar. Una concentración saltada no avanza el ciclo. */
    private fun TimerState.following(completed: Boolean): TimerState {
        val idle = copy(status = TimerStatus.IDLE)
        return when (phase) {
            Phase.FOCUS -> when {
                !completed -> idle.copy(phase = Phase.SHORT_BREAK)
                session == SESSIONS_PER_CYCLE -> idle.copy(phase = Phase.LONG_BREAK)
                else -> idle.copy(phase = Phase.SHORT_BREAK, session = session + 1)
            }
            Phase.SHORT_BREAK -> idle.copy(phase = Phase.FOCUS)
            Phase.LONG_BREAK -> idle.copy(phase = Phase.FOCUS, session = 1)
        }
    }

    private fun TimerState.begin(settings: Settings, atMs: Long): TimerState {
        val duration = phaseMs(settings, phase)
        return copy(
            status = TimerStatus.RUNNING,
            durationMs = duration,
            startedAtMs = atMs,
            endsAtMs = atMs + duration,
        )
    }

    private fun TimerState.toRecord(endMs: Long, completed: Boolean) = SessionRecord(
        subjectId = subjectId,
        phase = phase,
        startedAt = Instant.ofEpochMilli(startedAtMs + wallOffsetMs),
        endedAt = Instant.ofEpochMilli(endMs + wallOffsetMs),
        plannedMs = durationMs,
        activeMs = durationMs - remainingMs(endMs),
        completed = completed,
    )

    private fun TimerState.onCurrentClock(): TimerState {
        val now = clock.elapsedMs()
        val offset = clock.wallMs() - now
        val boot = clock.bootCount()
        return when {
            // Otro arranque: lo guardado se traduce por su hora de pared. Los topes cubren un reloj atrasado.
            boot != bootCount -> copy(
                startedAtMs = minOf(startedAtMs + wallOffsetMs - offset, now),
                endsAtMs = minOf(endsAtMs + wallOffsetMs - offset, now + durationMs),
                bootCount = boot,
                wallOffsetMs = offset,
            )
            // Solo un cambio de hora de verdad: con cada milisegundo, `startedAt` variaría y podría duplicarse.
            abs(offset - wallOffsetMs) > CLOCK_JITTER_MS -> copy(wallOffsetMs = offset)
            else -> this
        }
    }

    private companion object {
        /** Con más retraso, la fase siguiente no se da por estudiada. */
        const val MAX_LATE_MS = 60_000L
        const val CLOCK_JITTER_MS = 1_000L
    }
}
