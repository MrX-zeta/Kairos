package com.luis.kairos.core.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

data class Subject(
    val id: Long = 0,
    val name: String,
    val symbol: String,
    val color: SubjectColor,
    val teacher: String? = null,
    val classTimes: List<ClassTime> = emptyList(),
)

data class ClassTime(val day: DayOfWeek, val start: LocalTime, val end: LocalTime)

data class Exam(
    val id: Long = 0,
    val subject: Subject,
    val date: LocalDate,
    val start: LocalTime? = null,
    val remindWeek: Boolean = true,
    val remindDay: Boolean = true,
)

data class PlannedSession(
    val id: Long = 0,
    val subject: Subject,
    val date: LocalDate,
    val start: LocalTime,
    val count: Int,
    val notify: Boolean = true,
)

/** Room y DataStore guardan su nombre: no se renombran sin migración. */
enum class Phase { FOCUS, SHORT_BREAK, LONG_BREAK }

/** Una fase terminada o saltada. `activeMs` es el tiempo real, sin pausas. */
data class SessionRecord(
    val subjectId: Long?,
    val phase: Phase,
    val startedAt: Instant,
    val endedAt: Instant,
    val plannedMs: Long,
    val activeMs: Long,
    val completed: Boolean,
)

/** Dónde se ve un apunte. `PLAN` es «Mi plan»: se sube igual, pero no es un apunte. Room guarda el nombre de estos tres: no se renombran sin migración. */
enum class NoteKind { CLASS, SYLLABUS, PLAN }

/** `TEXT` solo lo escribe Kairos. */
enum class NoteType { PHOTO, PDF, PPTX, TEXT }

/** Cómo va su subida al cuaderno. `REMOVED`: se subió, pero ya no está ahí. */
enum class UploadState { WAITING, SENDING, PROCESSING, READY, FAILED, REMOVED }

/** Una foto o un archivo de la materia, o su plan. [name] no lo traen las fotos. */
data class Note(
    val id: Long,
    val subjectId: Long,
    val kind: NoteKind,
    val date: LocalDate,
    val file: String,
    val type: NoteType,
    val name: String?,
    val upload: UploadState,
    val notebookId: Long? = null,
    val problem: UploadProblem? = null,
)

/** Los apuntes que tiene una materia, y si entre ellos está su temario. */
data class NoteCount(val subjectId: Long, val total: Int, val hasSyllabus: Boolean)

/** Por qué no se subió. Con [unreadable], Google lo recibió pero no pudo leerlo. */
data class UploadProblem(val code: String, val unreadable: Boolean)

/** El cuaderno que recibe lo nuevo de una materia. [sources] son las que tenía la última vez que se vio. */
data class SubjectNotebook(val id: Long, val remoteId: String, val sources: Int, val name: String = "")
