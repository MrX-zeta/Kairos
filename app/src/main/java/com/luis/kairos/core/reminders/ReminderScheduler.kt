package com.luis.kairos.core.reminders

import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.PlannedSessionRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Lo que los avisos provocan en el teléfono. */
interface ReminderEffects {
    /** Deja una sola alarma, a esta hora; `null` quita la que hubiera. */
    fun schedule(at: Instant?)

    fun show(reminder: Reminder)
}

/**
 * Los avisos de exámenes y sesiones. En Android solo vive la alarma del próximo: al sonar programa el
 * siguiente, y uno que ya no toca no deja nada que cancelar aunque el proceso haya muerto.
 */
class ReminderScheduler(
    private val exams: ExamRepository,
    private val sessions: PlannedSessionRepository,
    private val clock: Clock,
    private val effects: ReminderEffects,
    private val examTime: () -> LocalTime = { EXAM_REMINDER_TIME },
) {
    private val mutex = Mutex()

    /** Recalcula con cada cambio de los datos. No termina. */
    suspend fun watch() = all().collect { sync() }

    suspend fun sync() = mutex.withLock { scheduleNext(after = clock.instant()) }

    /** Sonó la alarma de esa hora. Vuelve a leer los datos: pudieron cambiar desde que se programó. */
    suspend fun ring(at: Instant) = mutex.withLock {
        // Otro día, «mañana» o «en una semana» ya sería falso.
        val onTime = at.atZone(clock.zone).toLocalDate() == LocalDate.now(clock)
        if (onTime) all().first().filter { it.at == at }.forEach(effects::show)
        scheduleNext(after = maxOf(at, clock.instant()))
    }

    /** Los que faltan. Uno cuya hora ya pasó no se manda. */
    suspend fun upcoming(after: Instant = clock.instant()): List<Reminder> = all().first().filter { it.at > after }

    private suspend fun scheduleNext(after: Instant) = effects.schedule(upcoming(after).firstOrNull()?.at)

    private fun all(): Flow<List<Reminder>> =
        combine(exams.exams, sessions.observeFrom(LocalDate.now(clock))) { exams, sessions ->
            remindersFor(exams, sessions, clock.zone, examTime())
        }
}
