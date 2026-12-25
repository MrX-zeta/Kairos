package com.luis.kairos.core.database

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UploadState

@Entity(tableName = "subjects", indices = [Index("classroom_course_id", unique = true)])
data class SubjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val symbol: String,
    val color: SubjectColor,
    val teacher: String?,
    @ColumnInfo("classroom_course_id") val classroomCourseId: String? = null,
    @ColumnInfo("created_at") val createdAt: Long,
)

@Entity(
    tableName = "class_times",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("subject_id"), Index("day_of_week", "start_minute")],
)
data class ClassTimeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long,
    @ColumnInfo("day_of_week") val dayOfWeek: Int,
    @ColumnInfo("start_minute") val startMinute: Int,
    @ColumnInfo("end_minute") val endMinute: Int,
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("subject_id"), Index("date")],
)
data class ExamEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long,
    val date: Long,
    @ColumnInfo("start_minute") val startMinute: Int?,
    @ColumnInfo("remind_week", defaultValue = "1") val remindWeek: Boolean,
    @ColumnInfo("remind_day", defaultValue = "1") val remindDay: Boolean,
    @ColumnInfo("archived_at") val archivedAt: Long?,
    @ColumnInfo("created_at") val createdAt: Long,
)

@Entity(
    tableName = "planned_sessions",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("subject_id"), Index("date", "start_minute")],
)
data class PlannedSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long,
    val date: Long,
    @ColumnInfo("start_minute") val startMinute: Int,
    @ColumnInfo("session_count") val sessionCount: Int,
    val notify: Boolean,
)

@Entity(
    tableName = "session_log",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("started_at", "phase", unique = true), Index("local_date"), Index("subject_id")],
)
data class SessionLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long?,
    val phase: Phase,
    @ColumnInfo("started_at") val startedAt: Long,
    @ColumnInfo("ended_at") val endedAt: Long,
    @ColumnInfo("local_date") val localDate: Long,
    @ColumnInfo("planned_ms") val plannedMs: Long,
    @ColumnInfo("active_ms") val activeMs: Long,
    val completed: Boolean,
)

/** Room guarda su nombre: no se renombran sin migración. */
enum class SuggestionStatus { PENDING, ACCEPTED, DISMISSED }

/** Las decididas se quedan sin [excerpt], para no volver a proponer el mismo anuncio. */
@Entity(
    tableName = "exam_suggestions",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("subject_id")],
)
data class ExamSuggestionEntity(
    @PrimaryKey @ColumnInfo("announcement_id") val announcementId: String,
    @ColumnInfo("subject_id") val subjectId: Long,
    @ColumnInfo("detected_date") val detectedDate: Long?,
    val excerpt: String?,
    val status: SuggestionStatus,
    @ColumnInfo("published_date") val publishedDate: Long,
    @ColumnInfo("created_at") val createdAt: Long,
)

/** Un cuaderno de Gemini Notebook: uno por examen, o [part] 2 si el primero se llenó. */
@Entity(
    tableName = "notebooks",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExamEntity::class, ["id"], ["exam_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("subject_id"), Index("exam_id")],
)
data class NotebookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long,
    @ColumnInfo("exam_id") val examId: Long?,
    @ColumnInfo("remote_id") val remoteId: String,
    val name: String,
    val number: Int,
    val part: Int,
    /** Cuántas fuentes tenía la última vez que se vio. */
    val sources: Int,
    @ColumnInfo("created_at") val createdAt: Long,
)

/** Una foto, un archivo o un plan. [file] es su nombre en la carpeta privada, puesto por Kairos; [name], el que traía un archivo o el del plan. */
@Entity(
    tableName = "notes",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(NotebookEntity::class, ["id"], ["notebook_id"], onDelete = ForeignKey.SET_NULL),
    ],
    indices = [Index("subject_id"), Index("notebook_id"), Index("file", unique = true)],
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long,
    val kind: NoteKind,
    val date: Long,
    val file: String,
    val type: NoteType,
    val name: String?,
    val upload: UploadState,
    @ColumnInfo("notebook_id") val notebookId: Long? = null,
    /** Su nombre en el cuaderno, elegido antes de subirlo. */
    val title: String? = null,
    /** Adónde seguir mandándolo si se cortó a la mitad. */
    @ColumnInfo("upload_link") val uploadLink: String? = null,
    @ColumnInfo("source_id") val sourceId: String? = null,
    /** El código que dio Google. Con [sourceId], recibió el archivo pero no pudo leerlo. */
    val error: String? = null,
    @ColumnInfo("created_at") val createdAt: Long,
)

/** Lo escrito para repasar una materia. [examId] y [date] son de antes de la 1.0.0, cuando había uno por clase y por examen. */
@Entity(
    tableName = "drafts",
    foreignKeys = [
        ForeignKey(SubjectEntity::class, ["id"], ["subject_id"], onDelete = ForeignKey.CASCADE),
        ForeignKey(ExamEntity::class, ["id"], ["exam_id"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("subject_id"), Index("exam_id")],
)
data class DraftEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo("subject_id") val subjectId: Long,
    @ColumnInfo("exam_id") val examId: Long?,
    val date: Long?,
    val text: String,
)

@Entity(tableName = "search_recents")
data class SearchRecentEntity(
    @PrimaryKey val query: String,
    @ColumnInfo("used_at") val usedAt: Long,
)

data class SubjectWithTimes(
    @Embedded val subject: SubjectEntity,
    @Relation(parentColumn = "id", entityColumn = "subject_id") val times: List<ClassTimeEntity>,
)

/** `next_exam` es el día de su examen más cercano sin archivar. */
data class SubjectWithStudy(
    @Embedded val subject: SubjectWithTimes,
    val sessions: Int,
    @ColumnInfo("focus_ms") val focusMs: Long,
    @ColumnInfo("next_exam") val nextExam: Long?,
)

data class ExamWithSubject(
    @Embedded val exam: ExamEntity,
    @Relation(SubjectEntity::class, parentColumn = "subject_id", entityColumn = "id") val subject: SubjectWithTimes,
)

data class SessionLogWithSubject(
    @Embedded val log: SessionLogEntity,
    @Relation(SubjectEntity::class, parentColumn = "subject_id", entityColumn = "id") val subject: SubjectWithTimes?,
)

data class PlannedSessionWithSubject(
    @Embedded val session: PlannedSessionEntity,
    @Relation(SubjectEntity::class, parentColumn = "subject_id", entityColumn = "id") val subject: SubjectWithTimes,
)

data class SuggestionWithSubject(
    @Embedded val suggestion: ExamSuggestionEntity,
    @Relation(SubjectEntity::class, parentColumn = "subject_id", entityColumn = "id") val subject: SubjectWithTimes,
)
