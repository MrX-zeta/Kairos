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
        NotebookEntity::class,
        NoteEntity::class,
        DraftEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class KairosDatabase : RoomDatabase() {
    abstract fun subjects(): SubjectDao
    abstract fun exams(): ExamDao
    abstract fun plannedSessions(): PlannedSessionDao
    abstract fun sessionLog(): SessionLogDao
    abstract fun searchRecents(): SearchRecentDao
    abstract fun suggestions(): ExamSuggestionDao
    abstract fun notes(): NoteDao
    abstract fun notebooks(): NotebookDao
    abstract fun drafts(): DraftDao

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

/** Agrega los apuntes, sus cuadernos y lo que se escribe para repasar. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notebooks` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subject_id` INTEGER NOT NULL,
                `exam_id` INTEGER,
                `remote_id` TEXT NOT NULL,
                `name` TEXT NOT NULL,
                `number` INTEGER NOT NULL,
                `part` INTEGER NOT NULL,
                `sources` INTEGER NOT NULL,
                `created_at` INTEGER NOT NULL,
                FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`exam_id`) REFERENCES `exams`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `notes` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subject_id` INTEGER NOT NULL,
                `kind` TEXT NOT NULL,
                `date` INTEGER NOT NULL,
                `file` TEXT NOT NULL,
                `type` TEXT NOT NULL,
                `name` TEXT,
                `upload` TEXT NOT NULL,
                `notebook_id` INTEGER,
                `title` TEXT,
                `upload_link` TEXT,
                `source_id` TEXT,
                `error` TEXT,
                `created_at` INTEGER NOT NULL,
                FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`notebook_id`) REFERENCES `notebooks`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
            )
            """.trimIndent(),
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `drafts` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `subject_id` INTEGER NOT NULL,
                `exam_id` INTEGER,
                `date` INTEGER,
                `text` TEXT NOT NULL,
                FOREIGN KEY(`subject_id`) REFERENCES `subjects`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`exam_id`) REFERENCES `exams`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notebooks_subject_id` ON `notebooks` (`subject_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notebooks_exam_id` ON `notebooks` (`exam_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_subject_id` ON `notes` (`subject_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_notes_notebook_id` ON `notes` (`notebook_id`)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_notes_file` ON `notes` (`file`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_subject_id` ON `drafts` (`subject_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_drafts_exam_id` ON `drafts` (`exam_id`)")
    }
}
