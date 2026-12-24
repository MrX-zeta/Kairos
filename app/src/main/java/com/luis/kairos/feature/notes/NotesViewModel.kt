package com.luis.kairos.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.today
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.notebook.UploadProgress
import com.luis.kairos.core.notes.NoteRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    /** Nula si se acaba de borrar. */
    val subject: Subject?,
    val notes: List<Note>,
    val today: LocalDate,
    val notebook: SubjectNotebook? = null,
    val strip: NotebookStrip? = null,
) {
    /** Por día, del más nuevo al más viejo. */
    val classes: Map<LocalDate, List<Note>> = notes.filter { it.kind == NoteKind.CLASS }.groupBy { it.date }
    val syllabus: List<Note> = notes.filter { it.kind == NoteKind.SYLLABUS }

    fun shown(kind: NoteKind): List<Note> = if (kind == NoteKind.CLASS) classes.values.flatten() else syllabus
}

class NotesViewModel(
    private val subjectId: Long,
    subjects: Flow<List<Subject>>,
    private val repository: NoteRepository,
    clock: Clock,
    account: Flow<GoogleState>,
    uploading: Flow<Boolean>,
    progress: Flow<Map<Long, UploadProgress>>,
    private val onRetry: suspend (subjectId: Long) -> Unit,
    private val onUploadAgain: suspend (subjectId: Long) -> Unit,
    private val onCheck: suspend (subjectId: Long) -> Unit,
) : ViewModel() {
    private val upload = progress.map { it[subjectId] }

    /** Cuánto se ha mandado, de 0 a 1. Aparte de lo demás: cambia varias veces por segundo y solo lo lee la franja. */
    val sent: StateFlow<Float?> = upload.map { it?.sent }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Nulo mientras se lee. */
    val uiState: StateFlow<NotesUiState?> = combine(
        combine(subjects, clock.today(), ::Pair),
        repository.notes(subjectId),
        repository.notebook(subjectId),
        account,
        combine(uploading, upload.map { it?.copy(sent = it.sent?.takeIf { sent -> sent == 1f }) }.distinctUntilChanged(), ::Pair),
    ) { (subjects, today), notes, notebook, account, (uploading, progress) ->
        NotesUiState(subjects.find { it.id == subjectId }, notes, today, notebook, notebookStrip(notes, notebook, account, uploading, progress))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun retry() {
        viewModelScope.launch { onRetry(subjectId) }
    }

    fun uploadAgain() {
        viewModelScope.launch { onUploadAgain(subjectId) }
    }

    /** Mira qué sigue en el cuaderno, por si quitó algo en Gemini Notebook. */
    fun check() {
        viewModelScope.launch { onCheck(subjectId) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { repository.delete(note) }
    }
}
