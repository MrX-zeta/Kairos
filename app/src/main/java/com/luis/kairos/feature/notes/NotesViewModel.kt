package com.luis.kairos.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.today
import com.luis.kairos.core.notes.NoteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class NotesUiState(
    /** Nula si se acaba de borrar. */
    val subject: Subject?,
    val notes: List<Note>,
    val today: LocalDate,
) {
    /** Por día, del más nuevo al más viejo. */
    val classes: Map<LocalDate, List<Note>> = notes.filter { it.kind == NoteKind.CLASS }.groupBy { it.date }
    val syllabus: List<Note> = notes.filter { it.kind == NoteKind.SYLLABUS }
}

class NotesViewModel(
    subjectId: Long,
    subjects: Flow<List<Subject>>,
    private val repository: NoteRepository,
    clock: Clock,
) : ViewModel() {
    /** Nulo mientras se lee. */
    val uiState: StateFlow<NotesUiState?> = combine(subjects, repository.notes(subjectId), clock.today()) { subjects, notes, today ->
        NotesUiState(subjects.find { it.id == subjectId }, notes, today)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(note: Note) {
        viewModelScope.launch { repository.delete(note) }
    }
}
