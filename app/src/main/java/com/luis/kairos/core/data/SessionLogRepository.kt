package com.luis.kairos.core.data

import com.luis.kairos.core.database.SessionLogDao
import com.luis.kairos.core.database.SessionLogEntity
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class SessionLogRepository(private val dao: SessionLogDao, private val clock: Clock) {
    /** El mes más antiguo con registros; `null` si aún no hay. */
    val firstMonth: Flow<YearMonth?> =
        dao.observeFirstDate().map { day -> day?.let { YearMonth.from(LocalDate.ofEpochDay(it)) } }

    /** Una fase cuenta para el día y el mes en que empezó. */
    fun month(month: YearMonth): Flow<MonthStats> = combine(
        dao.observeBetween(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay()),
        clock.today(),
    ) { rows, today -> monthStats(month, rows, today) }

    /** Registrar dos veces la misma fase no la duplica. Si su materia ya no existe, queda sin materia. */
    suspend fun record(session: SessionRecord) {
        dao.record(
            SessionLogEntity(
                subjectId = session.subjectId,
                phase = session.phase,
                startedAt = session.startedAt.toEpochMilli(),
                endedAt = session.endedAt.toEpochMilli(),
                localDate = session.startedAt.atZone(clock.zone).toLocalDate().toEpochDay(),
                plannedMs = session.plannedMs,
                activeMs = session.activeMs,
                completed = session.completed,
            ),
        )
    }
}
