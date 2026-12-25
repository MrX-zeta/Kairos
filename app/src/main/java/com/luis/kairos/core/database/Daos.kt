package com.luis.kairos.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import com.luis.kairos.core.data.NoteCount
import com.luis.kairos.core.data.UploadState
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

    /** Lo escrito para prepararlo queda para el que venga. */
    @Query("UPDATE drafts SET exam_id = NULL WHERE exam_id = :id")
    suspend fun releaseDrafts(id: Long)

    @Transaction
    suspend fun undoAdd(id: Long) {
        releaseDrafts(id)
        delete(id)
    }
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

    /** Las materias sin apuntes no salen. */
    @Query("SELECT subject_id AS subjectId, COUNT(*) AS total, MAX(kind = 'SYLLABUS') AS hasSyllabus FROM notes GROUP BY subject_id")
    fun observeCounts(): Flow<List<NoteCount>>

    @Query("SELECT * FROM notes WHERE id = :id")
    fun observeOne(id: Long): Flow<NoteEntity?>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<NoteEntity>

    /** Lo que falta subir: antes lo que se cortó, luego el temario y luego por orden. */
    @Query(
        """
        SELECT * FROM notes WHERE upload IN ('SENDING', 'WAITING')
        ORDER BY upload = 'SENDING' DESC, kind = 'SYLLABUS' DESC, id LIMIT 1
        """,
    )
    suspend fun nextToSend(): NoteEntity?

    @Query("SELECT * FROM notes WHERE upload IN ('SENDING', 'WAITING')")
    suspend fun unsent(): List<NoteEntity>

    /** Google ya los tiene, pero aún los está leyendo. */
    @Query("SELECT * FROM notes WHERE upload = 'PROCESSING'")
    suspend fun processing(): List<NoteEntity>

    /** El último apunte, si a alguno le falta algo por subir. Cambia al agregar otro. */
    @Query("SELECT (SELECT MAX(id) FROM notes) FROM notes WHERE upload IN ('WAITING', 'SENDING', 'PROCESSING') LIMIT 1")
    fun observeUnfinished(): Flow<Long?>

    @Query("SELECT upload FROM notes WHERE upload IN ('WAITING', 'SENDING', 'FAILED')")
    fun observeUnsent(): Flow<List<UploadState>>

    /** Los nombres ya elegidos en un cuaderno. */
    @Query("SELECT title FROM notes WHERE notebook_id = :notebookId AND title IS NOT NULL")
    suspend fun titles(notebookId: Long): List<String>

    /** Si se borró mientras tanto, no pasa nada. */
    @Update
    suspend fun update(note: NoteEntity)

    @Update
    suspend fun update(notes: List<NoteEntity>)

    /** Los que están o estuvieron en el cuaderno [notebookId], y los de uno que ya no existe. */
    @Query(
        """
        SELECT * FROM notes WHERE subject_id = :subjectId AND upload IN ('READY', 'REMOVED')
        AND (notebook_id IS NULL OR notebook_id = :notebookId)
        """,
    )
    suspend fun sentTo(subjectId: Long, notebookId: Long): List<NoteEntity>

    /** Lo que quitó en Gemini Notebook, menos lo de parciales pasados. Conserva su fuente, por si ya la devolvió. */
    @Query(
        """
        UPDATE notes SET upload = 'WAITING', notebook_id = NULL, title = NULL
        WHERE subject_id = :subjectId AND upload = 'REMOVED' AND (
            notebook_id IS NULL
            OR notebook_id = (SELECT id FROM notebooks WHERE subject_id = :subjectId ORDER BY number DESC, part DESC LIMIT 1)
        )
        """,
    )
    suspend fun uploadAgain(subjectId: Long)

    @Query("UPDATE notes SET upload = 'FAILED', error = :error, source_id = NULL WHERE upload IN ('WAITING', 'SENDING')")
    suspend fun failUnsent(error: String): Int

    /**
     * De una materia o, sin ella, de todas. Si Google no llegó a contestar, conserva su nombre para buscarlo antes de
     * mandarlo otra vez; si lo recibió y no lo pudo leer, va con otro.
     */
    @Query(
        """
        UPDATE notes SET
            upload = CASE WHEN source_id IS NULL AND title IS NOT NULL THEN 'SENDING' ELSE 'WAITING' END,
            title = CASE WHEN source_id IS NULL THEN title END,
            notebook_id = CASE WHEN source_id IS NULL THEN notebook_id END,
            source_id = NULL, error = NULL
        WHERE upload = 'FAILED' AND (:subjectId IS NULL OR subject_id = :subjectId)
        """,
    )
    suspend fun retry(subjectId: Long?)

    /** El cuaderno ya no está: lo que tenía queda como quitado y lo que faltaba, sin su enlace, que sigue llevando a él. */
    @Query(
        """
        UPDATE notes SET
            upload = CASE WHEN upload IN ('PROCESSING', 'READY') THEN 'REMOVED' WHEN upload = 'SENDING' THEN 'WAITING' ELSE upload END,
            notebook_id = NULL, title = NULL, upload_link = NULL
        WHERE notebook_id = :notebookId
        """,
    )
    suspend fun unassign(notebookId: Long)

    /** Para que el temario vaya también al cuaderno que sigue. El que quitó no va solo, pero se puede volver a subir. */
    @Query(
        """
        UPDATE notes SET
            upload = CASE upload WHEN 'REMOVED' THEN 'REMOVED' ELSE 'WAITING' END,
            source_id = CASE upload WHEN 'REMOVED' THEN source_id END,
            notebook_id = NULL, title = NULL, upload_link = NULL
        WHERE subject_id = :subjectId AND kind = 'SYLLABUS' AND upload != 'FAILED'
        """,
    )
    suspend fun resendSyllabus(subjectId: Long)

    @Query("SELECT file FROM notes WHERE subject_id = :subjectId")
    suspend fun filesOf(subjectId: Long): List<String>

    @Insert
    suspend fun insert(notes: List<NoteEntity>)

    @Query("DELETE FROM notes WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)
}

@Dao
interface NotebookDao {
    /** El que recibe lo nuevo. */
    @Query("SELECT * FROM notebooks WHERE subject_id = :subjectId ORDER BY number DESC, part DESC LIMIT 1")
    suspend fun latest(subjectId: Long): NotebookEntity?

    @Query("SELECT * FROM notebooks WHERE subject_id = :subjectId ORDER BY number DESC, part DESC LIMIT 1")
    fun observeLatest(subjectId: Long): Flow<NotebookEntity?>

    @Query("SELECT * FROM notebooks WHERE id = :id")
    suspend fun find(id: Long): NotebookEntity?

    @Query("SELECT remote_id FROM notebooks")
    suspend fun remoteIds(): List<String>

    @Insert
    suspend fun insert(notebook: NotebookEntity): Long

    @Query("UPDATE notebooks SET sources = :sources WHERE id = :id")
    suspend fun setSources(id: Long, sources: Int)

    @Query("DELETE FROM notebooks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT name FROM subjects WHERE id = :id")
    suspend fun subjectName(id: Long): String?

    /** Si hubo examen desde [from] y antes de [day]. Uno archivado también se presentó. */
    @Query("SELECT EXISTS (SELECT 1 FROM exams WHERE subject_id = :subjectId AND date >= :from AND date < :day)")
    suspend fun hadExam(subjectId: Long, from: Long, day: Long): Boolean

    @Query("SELECT id FROM exams WHERE subject_id = :subjectId AND archived_at IS NULL AND date >= :day ORDER BY date LIMIT 1")
    suspend fun nextExam(subjectId: Long, day: Long): Long?
}

@Dao
interface DraftDao {
    /** Con [date], lo de repasar esa clase; sin ella, lo de preparar [examId] o, si aún no hay fecha, el examen que venga. */
    @Query("SELECT text FROM drafts WHERE subject_id = :subjectId AND exam_id IS :examId AND date IS :date")
    suspend fun find(subjectId: Long, examId: Long?, date: Long?): String?

    @Query("DELETE FROM drafts WHERE subject_id = :subjectId AND exam_id IS :examId AND date IS :date")
    suspend fun delete(subjectId: Long, examId: Long?, date: Long?)

    /** Si el examen se acaba de borrar, queda sin él; si se borró la materia, no se guarda. */
    @Query(
        """
        INSERT INTO drafts (subject_id, exam_id, date, text)
        SELECT id, (SELECT id FROM exams WHERE id = :examId), :date, :text FROM subjects WHERE id = :subjectId
        """,
    )
    suspend fun insert(subjectId: Long, examId: Long?, date: Long?, text: String)

    @Transaction
    suspend fun replace(subjectId: Long, examId: Long?, date: Long?, text: String) {
        delete(subjectId, examId, date)
        // Lo que se escribió antes de saber la fecha ya es de este examen.
        if (examId != null) delete(subjectId, null, null)
        if (text.isNotBlank()) insert(subjectId, examId, date, text)
    }
}
