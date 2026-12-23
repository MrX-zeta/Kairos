package com.luis.kairos.feature.sessions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.SubjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

/** [id] es 0 para una materia nueva. */
class SubjectFormViewModel(
    private val id: Long,
    savedState: SavedStateHandle,
    private val repository: SubjectRepository,
) : ViewModel() {
    private val edited = savedState.getMutableStateFlow<SubjectForm?>("form", null)
    private val attempted = savedState.getMutableStateFlow("attempted", false)
    private val result = MutableStateFlow<SubjectFormResult?>(null)
    private var busy = false

    /** Nulo mientras se leen las materias. */
    val uiState: StateFlow<SubjectFormUiState?> = combine(
        // Una sola vez: al guardar, su propio color contaría como ocupado y cambiaría mientras se cierra.
        repository.subjects.take(1),
        edited,
        attempted,
        result,
    ) { subjects, edited, attempted, result ->
        val (own, others) = subjects.partition { it.id == id }
        subjectFormUiState(edited, own.singleOrNull(), others.map { it.color }.toSet())
            .copy(showErrors = attempted, result = result)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun change(form: SubjectForm) {
        edited.value = form
    }

    fun save() {
        val state = uiState.value ?: return
        attempted.value = true
        if (state.isValid) finish(SubjectFormResult.SAVED) { repository.save(state.subject) is SaveResult.Saved }
    }

    fun delete() = finish(SubjectFormResult.DELETED) {
        repository.delete(id)
        true
    }

    /** Un segundo toque no guarda la materia dos veces. */
    private fun finish(success: SubjectFormResult, action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            if (action()) result.value = success else busy = false
        }
    }
}
