package com.luis.kairos.core.timer

import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings

/** Concentraciones por ciclo, antes del descanso largo. */
const val SESSIONS_PER_CYCLE = 4

/** DataStore guarda su nombre: no se renombran. */
enum class TimerStatus { IDLE, RUNNING, PAUSED }

/**
 * El cronómetro completo, tal como se guarda en `kairos_timer`. Las horas `*AtMs` son de
 * `elapsedRealtime`; con `wallOffsetMs` se pasan a hora de pared y sobreviven a un reinicio.
 */
data class TimerState(
    val phase: Phase = Phase.FOCUS,
    val status: TimerStatus = TimerStatus.IDLE,
    val durationMs: Long = Settings().phaseMs(Phase.FOCUS),
    /** De 1 a 4. En un descanso corto ya es la sesión que sigue; en el largo, la 4. */
    val session: Int = 1,
    val subjectId: Long? = null,
    val startedAtMs: Long = 0,
    /** Solo vale en marcha. */
    val endsAtMs: Long = 0,
    /** Solo vale en pausa. */
    val pausedLeftMs: Long = 0,
    val bootCount: Int = 0,
    val wallOffsetMs: Long = 0,
) {
    /** Lo que falta, según `SystemClock.elapsedRealtime()`. */
    fun remainingMs(elapsedMs: Long): Long = when (status) {
        TimerStatus.IDLE -> durationMs
        TimerStatus.RUNNING -> (endsAtMs - elapsedMs).coerceIn(0, durationMs)
        TimerStatus.PAUSED -> pausedLeftMs
    }
}

fun Settings.phaseMs(phase: Phase): Long = 60_000L * when (phase) {
    Phase.FOCUS -> focusMinutes
    Phase.SHORT_BREAK -> shortBreakMinutes
    Phase.LONG_BREAK -> longBreakMinutes
}
