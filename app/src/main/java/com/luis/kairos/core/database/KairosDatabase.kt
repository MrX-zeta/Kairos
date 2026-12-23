package com.luis.kairos.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        SubjectEntity::class,
        ClassTimeEntity::class,
        ExamEntity::class,
        PlannedSessionEntity::class,
        SessionLogEntity::class,
        SearchRecentEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class KairosDatabase : RoomDatabase() {
    abstract fun subjects(): SubjectDao
    abstract fun exams(): ExamDao
    abstract fun plannedSessions(): PlannedSessionDao
    abstract fun sessionLog(): SessionLogDao
    abstract fun searchRecents(): SearchRecentDao

    companion object {
        const val FILE_NAME = "kairos.db"
    }
}
