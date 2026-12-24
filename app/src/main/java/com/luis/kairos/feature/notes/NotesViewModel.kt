package com.luis.kairos.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.today
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.notes.NoteRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
    private val onRetry: suspend (subjectId: Long) -> Unit,
) : ViewModel() {
    /** Nulo mientras se lee. */
    val uiState: StateFlow<NotesUiState?> = combine(
        combine(subjects, clock.today(), ::Pair),
        repository.notes(subjectId),
        repository.notebook(subjectId),
        account,
        uploading,
    ) { (subjects, today), notes, notebook, account, uploading ->
        NotesUiState(subjects.find { it.id == subjectId }, notes, today, notebook, notebookStrip(notes, notebook, account, uploading))
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun retry() {
        viewModelScope.launch { onRetry(subjectId) }
    }

    fun delete(note: Note) {
        viewModelScope.launch { repository.delete(note) }
    }
}
