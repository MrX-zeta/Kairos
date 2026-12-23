package com.luis.kairos.core.data

import com.luis.kairos.core.database.SessionLogDao
import com.luis.kairos.core.database.SessionLogEntity
import java.time.Clock

class SessionLogRepository(private val dao: SessionLogDao, private val clock: Clock) {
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
