package com.luis.kairos.core.notebook

import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.database.NoteDao
import com.luis.kairos.core.database.NoteEntity
import com.luis.kairos.core.database.NotebookDao
import com.luis.kairos.core.database.NotebookEntity
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.notes.mimeType
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Las que admite un cuaderno gratis. Google cuenta también las que agregó el usuario. */
const val MAX_SOURCES = 50

/** Google admite 20 por minuto. */
private const val PACE_MS = 3_000L

/** Leer un apunte le toma a Google unos segundos; un documento largo sigue en el próximo intento. */
private const val READ_EVERY_MS = 5_000L
private const val READS = 12

/**
 * Sube los apuntes, de uno en uno. Cada paso queda anotado antes de darlo, así que se puede cortar en cualquier
 * momento: el siguiente intento mira qué hay en el cuaderno y sigue desde ahí, sin repetir nada.
 */
class NotebookUploader(
    private val connection: NotebookConnection,
    private val notes: NoteDao,
    private val notebooks: NotebookDao,
    private val file: (String) -> File,
    private val texts: NotebookTexts,
    private val clock: Clock,
    /** Avisa cuántos no se pudieron subir y de qué materia es el primero. */
    private val onFailed: (subjectId: Long, count: Int) -> Unit,
    private val wait: suspend (Long) -> Unit = { delay(it) },
) {
    private val mutex = Mutex()
    private val meter = UploadMeter(clock) { file(it.file).length() }
    private val working = MutableStateFlow(false)

    /** Si está subiendo ahora. */
    val active: StateFlow<Boolean> = working

    /** Cuánto va de cada materia mientras sube. */
    val progress: StateFlow<Map<Long, UploadProgress>> = meter.progress

    /** Cambia cuando hay algo nuevo que subir. Nulo si no falta nada. */
    val unfinished: Flow<Long?> = notes.observeUnfinished()

    /** Cómo va cada uno de los que Google todavía no tiene. */
    val unsent: Flow<List<UploadState>> = notes.observeUnsent()

    // Solo dentro del turno.
    private val failed = mutableListOf<Long>()
    private val created = mutableSetOf<Long>()
    private var lastSent = 0L

    /** Falso si hace falta otro intento. Con [lastTry], un error de Google que no se quita se da por definitivo. */
    suspend fun run(lastTry: Boolean = false): Boolean = mutex.withLock {
        working.value = true
        failed.clear()
        created.clear()
        var finished = false
        try {
            finished = sendAll(lastTry)
            finished
        } finally {
            working.value = false
            meter.stop(finished)
            if (failed.isNotEmpty()) onFailed(failed.first(), failed.size)
        }
    }

    private suspend fun sendAll(lastTry: Boolean): Boolean = try {
        repeat(READS) {
            while (true) {
                val next = notes.nextToSend() ?: break
                meter.update(notes.unsent(), next)
                advance(next)
            }
            if (notes.processing().isEmpty()) return true
            wait(READ_EVERY_MS)
            readAgain()
        }
        false
    } catch (e: Stopped) {
        stop(e.failure, lastTry)
    }

    suspend fun retry(subjectId: Long?) = notes.retry(subjectId)

    private suspend fun stop(failure: GoogleResult.Failure, lastTry: Boolean): Boolean {
        val temporary = failure is GoogleResult.Unavailable && (failure.code <= 200 || failure.code == 429 || failure.code >= 500)
        return when {
            // Quien usa la conexión ya avisó que hay que reconectar.
            failure == GoogleResult.Unauthorized -> true
            failure == GoogleResult.Offline || temporary && !lastTry -> false
            else -> {
                val first = notes.nextToSend()
                val count = notes.failUnsent(failure.code())
                if (first != null) repeat(count) { failed += first.subjectId }
                true
            }
        }
    }

    /** Un solo paso: crear el cuaderno que falta, olvidar el que ya no está o subir [note]. */
    private suspend fun advance(note: NoteEntity) {
        if (!file(note.file).exists()) return notes.delete(listOf(note.id))
        val notebook = notebookFor(note) ?: return create(note.subjectId)
        val sources = when (val answer = connection.sources(notebook.remoteId)) {
            is GoogleResult.Success -> answer.value
            is GoogleResult.Failure -> {
                // Si el que se acaba de crear tampoco está, el problema es otro.
                if (!answer.isGone || notebook.id in created) throw Stopped(answer)
                notes.unassign(notebook.id)
                return notebooks.delete(notebook.id)
            }
        }
        // Se subió, pero la respuesta no llegó.
        sources.find { it.name == note.title }?.let { return finish(note, it) }
        val instructions = texts.instructions.filterKeys { name -> sources.none { it.name == name } }
        val total = sources.size + instructions.size + 1
        if (total > MAX_SOURCES) {
            notes.update(note.unassigned())
            if (notebooks.latest(note.subjectId)?.id == notebook.id) create(note.subjectId, full = notebook)
            return
        }
        instructions.forEach { (name, text) ->
            pace()
            connection.addText(notebook.remoteId, name, text).orStop()
        }
        upload(note, notebook, sources)
        notebooks.setSources(notebook.id, total)
    }

    /** Lo que se cortó sigue en el suyo; lo demás va al último, salvo que su examen ya haya pasado. */
    private suspend fun notebookFor(note: NoteEntity): NotebookEntity? {
        note.notebookId?.let { return notebooks.find(it) }
        val latest = notebooks.latest(note.subjectId) ?: return null
        val since = Instant.ofEpochMilli(latest.createdAt).atZone(clock.zone).toLocalDate()
        return latest.takeUnless { notebooks.hadExam(note.subjectId, since.toEpochDay(), LocalDate.now(clock).toEpochDay()) }
    }

    /** El del parcial que sigue o, si [full] se llenó, su continuación. */
    private suspend fun create(subjectId: Long, full: NotebookEntity? = null) {
        val number = full?.number ?: ((notebooks.latest(subjectId)?.number ?: 0) + 1)
        val part = (full?.part ?: 0) + 1
        val name = texts.notebook(notebooks.subjectName(subjectId) ?: return, number, part)
        val known = notebooks.remoteIds()
        // Si crearlo se cortó sin respuesta, ya está en la cuenta.
        val notebook = connection.notebooks().orStop().find { it.name == name && it.id !in known } ?: run {
            pace()
            connection.create(name).orStop()
        }
        // Antes de anotarlo: si se corta aquí, se repite completo. El temario no va en las continuaciones, que se llenarían con él.
        if (part == 1) notes.resendSyllabus(subjectId)
        created += notebooks.insert(
            NotebookEntity(
                subjectId = subjectId,
                examId = notebooks.nextExam(subjectId, LocalDate.now(clock).toEpochDay()),
                remoteId = notebook.id,
                name = name,
                number = number,
                part = part,
                sources = 0,
                createdAt = clock.millis(),
            ),
        )
    }

    private suspend fun upload(note: NoteEntity, notebook: NotebookEntity, sources: List<Source>) {
        val taken = sources.map { it.name } + notes.titles(notebook.id)
        val subject = notebooks.subjectName(note.subjectId) ?: return
        val title = note.title ?: texts.freeSource(subject, note.kind, LocalDate.ofEpochDay(note.date), note.name, taken)
        val sending = note.copy(upload = UploadState.SENDING, notebookId = notebook.id, title = title)
        notes.update(sending)
        when (val answer = send(sending, notebook, title)) {
            is GoogleResult.Success -> finish(sending, answer.value)
            is GoogleResult.Failure -> {
                // Google no quiere ese archivo; los demás siguen.
                if ((answer as? GoogleResult.Unavailable)?.code !in listOf(400, 413)) throw Stopped(answer)
                fail(sending.copy(uploadLink = null, error = answer.code()))
            }
        }
    }

    private suspend fun send(note: NoteEntity, notebook: NotebookEntity, title: String): GoogleResult<Source> {
        val file = file(note.file)
        note.uploadLink?.let { link ->
            when (val received = connection.received(link)) {
                is GoogleResult.Success -> {
                    meter.sent(note, received.value)
                    return connection.send(link, file, received.value) { meter.sent(note, it) }
                }
                GoogleResult.Offline -> return GoogleResult.Offline
                // Caducó: se empieza otro.
                is GoogleResult.Failure -> Unit
            }
        }
        meter.sent(note, 0)
        pace()
        val link = when (val started = connection.startUpload(notebook.remoteId, title, note.type.mimeType, file.length())) {
            is GoogleResult.Success -> started.value
            is GoogleResult.Failure -> return started
        }
        notes.update(note.copy(uploadLink = link))
        return connection.send(link, file, 0) { meter.sent(note, it) }
    }

    private suspend fun finish(note: NoteEntity, source: Source) {
        val done = note.copy(sourceId = source.id, uploadLink = null)
        when (source.state) {
            SourceState.PROCESSING -> notes.update(done.copy(upload = UploadState.PROCESSING))
            SourceState.READY -> notes.update(done.copy(upload = UploadState.READY))
            SourceState.FAILED -> fail(done.copy(error = source.error?.toString()))
        }
    }

    private suspend fun fail(note: NoteEntity) {
        notes.update(note.copy(upload = UploadState.FAILED))
        failed += note.subjectId
    }

    private suspend fun readAgain() = notes.processing().groupBy { it.notebookId }.forEach { (notebookId, group) ->
        val remoteId = notebookId?.let { notebooks.find(it) }?.remoteId
        val answer = remoteId?.let { connection.sources(it) }
        val sources = if (answer == null || answer is GoogleResult.Failure && answer.isGone) emptyList() else answer.orStop()
        group.forEach { note ->
            val source = sources.find { it.id == note.sourceId }
            // Si ya no está, lo quitó del cuaderno: no hay nada que esperar.
            if (source == null) notes.update(note.copy(upload = UploadState.READY)) else if (source.state != SourceState.PROCESSING) finish(note, source)
        }
    }

    private suspend fun pace() {
        // El límite de arriba, por si cambió la hora del teléfono.
        wait((lastSent + PACE_MS - clock.millis()).coerceIn(0, PACE_MS))
        lastSent = clock.millis()
    }
}

private class Stopped(val failure: GoogleResult.Failure) : Exception()

private fun <T> GoogleResult<T>.orStop(): T = when (this) {
    is GoogleResult.Success -> value
    is GoogleResult.Failure -> throw Stopped(this)
}

/** El cuaderno ya no está: lo borró, o es de la cuenta que estaba conectada antes. */
private val GoogleResult.Failure.isGone
    get() = this is GoogleResult.Unavailable && code == 404 || this == GoogleResult.Forbidden("PERMISSION_DENIED")

/** Para que vuelva a elegir cuaderno. */
private fun NoteEntity.unassigned() = copy(upload = UploadState.WAITING, notebookId = null, title = null, uploadLink = null)
