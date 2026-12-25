package com.luis.kairos.core.notes

import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteCount
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadProblem
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.database.NoteDao
import com.luis.kairos.core.database.NoteEntity
import com.luis.kairos.core.database.NotebookDao
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** Tiempo de sobra para volver a una pantalla que quedó a medias en Recientes. */
private const val ABANDONED_MS = 7 * 24 * 60 * 60 * 1000L

/** Los apuntes: cada fila va con su archivo, y se borran juntos. */
class NoteRepository(
    private val dao: NoteDao,
    private val notebooks: NotebookDao,
    private val files: NoteFiles,
    private val clock: Clock,
) {
    /** Primero la fecha más nueva; en el mismo día, como se agregaron. */
    fun notes(subjectId: Long): Flow<List<Note>> = dao.observe(subjectId).map { rows -> rows.map(NoteEntity::toModel) }

    fun counts(): Flow<List<NoteCount>> = dao.observeCounts()

    fun note(id: Long): Flow<Note?> = dao.observeOne(id).map { it?.toModel() }

    fun notebook(subjectId: Long): Flow<SubjectNotebook?> =
        notebooks.observeLatest(subjectId).map { row -> row?.let { SubjectNotebook(it.id, it.remoteId, it.sources) } }

    /** Todos o ninguno. Los archivos ya están en su lugar: guardar es solo anotarlos. */
    suspend fun save(subjectId: Long, kind: NoteKind, date: LocalDate, new: List<NewNote>) = dao.insert(
        new.map {
            NoteEntity(
                subjectId = subjectId,
                kind = kind,
                date = date.toEpochDay(),
                file = it.file,
                type = it.type,
                // De una foto no hace falta: se ve.
                name = it.name.takeIf { _ -> it.type != NoteType.PHOTO },
                upload = UploadState.WAITING,
                createdAt = clock.millis(),
            )
        },
    )

    suspend fun delete(note: Note) = withContext(Dispatchers.IO) {
        dao.delete(listOf(note.id))
        files.delete(note.file)
    }

    /** Antes de borrar la materia, que se lleva las filas: si se corta en medio, [clean] termina. */
    suspend fun deleteFilesOf(subjectId: Long) = withContext(Dispatchers.IO) { dao.filesOf(subjectId).forEach(files::delete) }

    /** Quita lo que quedó sin su par: archivos que nadie guardó y, tras restaurar una copia en otro teléfono, filas sin archivo. */
    suspend fun clean() = withContext(Dispatchers.IO) {
        val old = files.olderThan(ABANDONED_MS)
        val notes = dao.all()
        (old - notes.map { it.file }.toSet()).forEach(files::delete)
        // SQLite no acepta más de 999 valores por consulta en los teléfonos viejos.
        notes.filterNot { files.file(it.file).exists() }.map { it.id }.chunked(500).forEach { dao.delete(it) }
    }
}

private fun NoteEntity.toModel() = Note(
    id,
    subjectId,
    kind,
    LocalDate.ofEpochDay(date),
    file,
    type,
    name,
    upload,
    notebookId,
    UploadProblem(error.orEmpty(), sourceId != null).takeIf { upload == UploadState.FAILED },
)
