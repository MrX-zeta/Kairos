package com.luis.kairos.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        SubjectEntity::class,
        ClassTimeEntity::class,
        ExamEntity::class,
        PlannedSessionEntity::class,
        SessionLogEntity::class,
        SearchRecentEntity::class,
        ExamSuggestionEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class KairosDatabase : RoomDatabase() {
    abstract fun subjects(): SubjectDao
    abstract fun exams(): ExamDao
    abstract fun plannedSessions(): PlannedSessionDao
    abstract fun sessionLog(): SessionLogDao
    abstract fun searchRecents(): SearchRecentDao
    abstract fun suggestions(): ExamSuggestionDao

    companion object {
        const val FILE_NAME = "kairos.db"
    }
}

/** Agrega los exámenes detectados en Classroom. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `exam_suggestions` (
                `announcement_id` TEXT NOT NULL,
                `subject_id` INTEGER NOT NULL,
                `detected_date` INTEGER,
                `excerpt` TEXT,
                `status` TEXT NOT NULL,
                `published_date` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                PRIMARY KEY(`announcement_id`),
                FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_exam_suggestions_subject_id` ON `exam_suggestions` (`subject_id`)")
    }
}
