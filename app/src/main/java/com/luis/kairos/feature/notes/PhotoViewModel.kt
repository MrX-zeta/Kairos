package com.luis.kairos.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.notes.NoteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [note] es nula si se acaba de borrar. */
data class PhotoUiState(val note: Note?)

class PhotoViewModel(id: Long, private val repository: NoteRepository) : ViewModel() {
    /** Nulo mientras se lee. */
    val uiState: StateFlow<PhotoUiState?> = repository.note(id).map(::PhotoUiState).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun delete() {
        val note = uiState.value?.note ?: return
        viewModelScope.launch { repository.delete(note) }
    }
}
