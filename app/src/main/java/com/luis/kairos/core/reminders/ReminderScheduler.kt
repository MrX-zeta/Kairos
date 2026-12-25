package com.luis.kairos.core.reminders

import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.Settings
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Lo que los avisos provocan en el teléfono. */
interface ReminderEffects {
    /** Deja una sola alarma, a esta hora; `null` quita la que hubiera. */
    fun schedule(at: Instant?)

    fun show(reminder: Reminder)
}

/**
 * Los avisos de exámenes, de sesiones y de los permisos de Google. En Android solo vive la alarma del próximo: al sonar programa el
 * siguiente, y uno que ya no toca no deja nada que cancelar aunque el proceso haya muerto.
 */
class ReminderScheduler(
    private val exams: ExamRepository,
    private val sessions: PlannedSessionRepository,
    private val settings: Flow<Settings>,
    private val store: ReminderStore,
    private val clock: Clock,
    private val effects: ReminderEffects,
    private val examTime: () -> LocalTime = { EXAM_REMINDER_TIME },
    /** Cuándo vence el permiso de cada cuenta conectada. */
    private val accountExpiry: Flow<Map<GoogleUse, Instant>> = flowOf(emptyMap()),
    /** Las sesiones que salieron de un repaso. */
    private val studySessions: Flow<Set<Long>> = flowOf(emptySet()),
) {
    private val mutex = Mutex()

    /** Los avisos de la última pasada. Nulo al abrir el proceso. */
    private var known: Set<String>? = null

    /** Recalcula con cada cambio de los datos o de los ajustes. No termina. */
    suspend fun watch() = all().collect { sync() }

    suspend fun sync() = mutex.withLock { catchUp(clock.instant()) }

    /** Sonó la alarma de esa hora. Puede llegar unos milisegundos antes. */
    suspend fun ring(at: Instant) = mutex.withLock { catchUp(maxOf(at, clock.instant())) }

    /** Los que faltan en este momento. */
    suspend fun upcoming(): List<Reminder> = observeUpcoming().first()

    /** Los que faltan. Se recalcula con cada cambio de los datos o de los ajustes, no al llegar la hora de uno. */
    fun observeUpcoming(): Flow<List<Reminder>> = all().map { reminders -> reminders.filter { it.at > clock.instant() } }

    /** Manda los que tocaron desde la última pasada y programa el siguiente. */
    private suspend fun catchUp(now: Instant) {
        val reminders = all().first()
        val current = reminders.map { it.key }.toSet()
        val attended = store.read()
        // Si el reloj se atrasó, se cuenta desde ahora: lo que ya se mandó lo recuerdan las claves.
        val since = minOf(attended?.until ?: now, now)
        val sent = attended?.keys.orEmpty()
        val due = reminders.filter { it.at > since && it.at <= now && it.key !in sent && it.isTimely(now, clock.zone) }
        // Uno que apareció ya pasada su hora, por un examen nuevo o un interruptor, cuenta como atendido.
        due.filter { known?.contains(it.key) ?: true }.forEach(effects::show)
        known = current
        val keys = (sent + due.map { it.key }) intersect current
        store.write(Attended(now, keys))
        effects.schedule(reminders.firstOrNull { it.at > now && it.key !in keys }?.at)
    }

    // Desde ayer: a las 0:10 todavía toca el de una sesión de las 23:30.
    private fun all(): Flow<List<Reminder>> =
        combine(
            exams.exams,
            sessions.observeFrom(LocalDate.now(clock).minusDays(1)),
            settings,
            accountExpiry,
            studySessions,
        ) { exams, sessions, settings, expiry, study ->
            remindersFor(exams, sessions, settings, clock.zone, examTime(), expiry, study)
        }
}
