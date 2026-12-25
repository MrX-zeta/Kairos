package com.luis.kairos.core.data

import com.luis.kairos.core.database.PlannedSessionDao
import com.luis.kairos.core.database.PlannedSessionEntity
import com.luis.kairos.core.database.PlannedSessionWithSubject
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlannedSessionRepository(private val dao: PlannedSessionDao, private val clock: Clock) {
    fun observeFrom(date: LocalDate): Flow<List<PlannedSession>> =
        dao.observeFrom(date.toEpochDay()).map { rows -> rows.map(PlannedSessionWithSubject::toModel) }

    suspend fun save(session: PlannedSession): SaveResult {
        val errors = session.errors(LocalDateTime.now(clock))
        if (errors.isNotEmpty()) return SaveResult.Invalid(errors)
        val inserted = dao.upsert(
            PlannedSessionEntity(
                id = session.id,
                subjectId = session.subject.id,
                date = session.date.toEpochDay(),
                startMinute = session.start.toMinuteOfDay(),
                sessionCount = session.count,
                notify = session.notify,
            ),
        )
        return SaveResult.Saved(if (inserted == -1L) session.id else inserted)
    }

    suspend fun delete(id: Long) = dao.delete(id)
}

internal fun PlannedSessionWithSubject.toModel() = PlannedSession(
    id = session.id,
    subject = subject.toModel(),
    date = LocalDate.ofEpochDay(session.date),
    start = session.startMinute.toLocalTime(),
    count = session.sessionCount,
    notify = session.notify,
)
