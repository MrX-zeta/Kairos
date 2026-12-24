package com.luis.kairos.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Transaction
    @Query("SELECT * FROM subjects ORDER BY name COLLATE LOCALIZED")
    fun observeAll(): Flow<List<SubjectWithTimes>>

    @Transaction
    @Query(
        """
        SELECT subjects.*,
            (SELECT COUNT(*) FROM session_log
                WHERE subject_id = subjects.id AND phase = 'FOCUS' AND completed) AS sessions,
            (SELECT COALESCE(SUM(active_ms), 0) FROM session_log
                WHERE subject_id = subjects.id AND phase = 'FOCUS') AS focus_ms,
            (SELECT MIN(date) FROM exams
                WHERE subject_id = subjects.id AND archived_at IS NULL AND date >= :today) AS next_exam
        FROM subjects ORDER BY name COLLATE LOCALIZED
        """,
    )
    fun observeStudy(today: Long): Flow<List<SubjectWithStudy>>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun find(id: Long): SubjectEntity?

    // Upsert y no REPLACE: reemplazar borraría la fila y, en cascada, sus exámenes.
    @Upsert
    suspend fun upsert(subject: SubjectEntity): Long

    @Query("DELETE FROM class_times WHERE subject_id = :subjectId")
    suspend fun deleteTimes(subjectId: Long)

    @Insert
    suspend fun insertTimes(times: List<ClassTimeEntity>)

    @Query("DELETE FROM subjects WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE subjects SET classroom_course_id = NULL WHERE classroom_course_id = :courseId")
    suspend fun unlink(courseId: String)

    @Query("UPDATE subjects SET classroom_course_id = :courseId WHERE id = :id")
    suspend fun link(id: Long, courseId: String)

    /** Primero se sueltan todos: un curso solo puede estar en una materia. */
    @Transaction
    suspend fun importCourses(shown: List<String>, links: Map<String, Long>, new: List<SubjectEntity>) {
        (shown + links.keys).forEach { unlink(it) }
        links.forEach { (courseId, id) -> link(id, courseId) }
        new.forEach { upsert(it) }
    }

    /** Guarda la materia y cambia todo su horario de una vez. */
    @Transaction
    suspend fun save(subject: SubjectEntity, times: List<ClassTimeEntity>): Long {
        val inserted = upsert(subject)
        val id = if (inserted == -1L) subject.id else inserted
        deleteTimes(id)
        insertTimes(times.map { it.copy(subjectId = id) })
        return id
    }
}

@Dao
interface ExamDao {
    @Transaction
    @Query("SELECT * FROM exams WHERE archived_at IS NULL ORDER BY date, start_minute")
    fun observeActive(): Flow<List<ExamWithSubject>>

    /** Los archivados y los de antes de [today], en días desde 1970. */
    @Transaction
    @Query("SELECT * FROM exams WHERE archived_at IS NOT NULL OR date < :today")
    fun observePrevious(today: Long): Flow<List<ExamWithSubject>>

    @Query("SELECT * FROM exams WHERE id = :id")
    suspend fun find(id: Long): ExamEntity?

    @Upsert
    suspend fun upsert(exam: ExamEntity): Long

    @Query("UPDATE exams SET archived_at = :archivedAt WHERE id = :id")
    suspend fun setArchivedAt(id: Long, archivedAt: Long?)

    @Query("DELETE FROM exams WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface ExamSuggestionDao {
    /** Desde [today] y sin las que ya tienen examen, aunque se haya escrito a mano. */
    @Transaction
    @Query(
        """
        SELECT * FROM exam_suggestions AS s WHERE status = 'PENDING' AND detected_date >= :today
            AND NOT EXISTS (SELECT 1 FROM exams WHERE subject_id = s.subject_id AND date = s.detected_date)
        ORDER BY detected_date, announcement_id
        """,
    )
    fun observePending(today: Long): Flow<List<SuggestionWithSubject>>

    @Query("SELECT * FROM exam_suggestions WHERE announcement_id = :announcementId")
    suspend fun find(announcementId: String): ExamSuggestionEntity?

    @Transaction
    @Query("SELECT * FROM exam_suggestions WHERE announcement_id = :announcementId AND status = 'PENDING'")
    suspend fun findPending(announcementId: String): SuggestionWithSubject?

    @Query("SELECT EXISTS (SELECT 1 FROM exam_suggestions WHERE subject_id = :subjectId AND detected_date = :date AND status = 'PENDING')")
    suspend fun isPending(subjectId: Long, date: Long): Boolean

    /** Si esa materia ya tiene examen ese día, o ya se decidió sobre él. */
    @Query(
        """
        SELECT EXISTS (SELECT 1 FROM exams WHERE subject_id = :subjectId AND date = :date)
            OR EXISTS (SELECT 1 FROM exam_suggestions
                WHERE subject_id = :subjectId AND detected_date = :date AND status != 'PENDING')
        """,
    )
    suspend fun isSettled(subjectId: Long, date: Long): Boolean

    @Upsert
    suspend fun upsert(suggestion: ExamSuggestionEntity)

    /** Decide por todos los anuncios de ese examen. */
    @Query(
        """
        UPDATE exam_suggestions SET status = :status, excerpt = NULL
        WHERE subject_id = :subjectId AND detected_date = :date AND status = 'PENDING'
        """,
    )
    suspend fun decide(subjectId: Long, date: Long, status: SuggestionStatus)

    @Query("DELETE FROM exam_suggestions WHERE announcement_id = :announcementId")
    suspend fun delete(announcementId: String)

    @Query("DELETE FROM exam_suggestions WHERE status = 'PENDING'")
    suspend fun deletePending()
}

@Dao
interface PlannedSessionDao {
    @Transaction
    @Query("SELECT * FROM planned_sessions WHERE date >= :fromDate ORDER BY date, start_minute")
    fun observeFrom(fromDate: Long): Flow<List<PlannedSessionWithSubject>>

    @Upsert
    suspend fun upsert(session: PlannedSessionEntity): Long

    @Query("DELETE FROM planned_sessions WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SessionLogDao {
    /** Días epoch, ambos incluidos. */
    @Transaction
    @Query("SELECT * FROM session_log WHERE local_date BETWEEN :from AND :to ORDER BY started_at")
    fun observeBetween(from: Long, to: Long): Flow<List<SessionLogWithSubject>>

    @Query("SELECT MIN(local_date) FROM session_log")
    fun observeFirstDate(): Flow<Long?>

    /** Devuelve -1 si esa fase ya estaba registrada. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(session: SessionLogEntity): Long

    @Query("SELECT EXISTS(SELECT 1 FROM subjects WHERE id = :id)")
    suspend fun subjectExists(id: Long): Boolean

    /** La materia pudo borrarse con la fase en curso: entonces se registra sin ella. */
    @Transaction
    suspend fun record(session: SessionLogEntity) {
        insert(session.copy(subjectId = session.subjectId?.takeIf { subjectExists(it) }))
    }
}

@Dao
interface SearchRecentDao {
    @Query("SELECT query FROM search_recents ORDER BY used_at DESC")
    fun observeAll(): Flow<List<String>>

    @Upsert
    suspend fun upsert(recent: SearchRecentEntity)

    @Query("DELETE FROM search_recents WHERE query IN (:queries)")
    suspend fun delete(queries: List<String>)

    @Query("DELETE FROM search_recents")
    suspend fun deleteAll()

    @Transaction
    suspend fun replace(old: List<String>, recent: SearchRecentEntity) {
        delete(old)
        upsert(recent)
    }
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE subject_id = :subjectId ORDER BY date DESC, id")
    fun observe(subjectId: Long): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeOne(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    @Query("SELECT file FROM notes WHERE subject_id = :subjectId")
    suspend fun filesOf(subjectId: Long): List<String>

    @Insert
    suspend fun insert(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)
}
