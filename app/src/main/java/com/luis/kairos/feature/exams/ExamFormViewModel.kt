package com.luis.kairos.feature.exams

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [id] es 0 para un examen nuevo. */
class ExamFormViewModel(
    private val id: Long,
    savedState: SavedStateHandle,
    private val repository: ExamRepository,
    subjects: Flow<List<Subject>>,
    settings: Flow<Settings>,
    private val clock: Clock,
    /** El anuncio de Classroom que se corrige antes de agregarlo. */
    suggestionId: String? = null,
    private val suggestions: ExamSuggestionRepository? = null,
    /** La materia desde donde se abrió. */
    private val subjectId: Long? = null,
) : ViewModel() {
    private val edited = savedState.getMutableStateFlow<ExamForm?>("form", null)
    private val attempted = savedState.getMutableStateFlow("attempted", false)
    private val saved = MutableStateFlow(false)
    private var busy = false

    private var suggestion: ExamSuggestion? = null

    // Una sola vez: lo que se guarda no debe cambiar el formulario mientras se cierra.
    private val original = flow {
        suggestion = suggestionId?.let { suggestions?.find(it) }
        emit(repository.exams.first().find { it.id == id })
    }

    /** Nulo mientras se leen las materias y el examen. */
    val uiState: StateFlow<ExamFormUiState?> = combine(
        original,
        subjects,
        edited,
        attempted,
        saved,
    ) { original, subjects, edited, attempted, saved ->
        examFormUiState(edited, original, subjects, LocalDate.now(clock), suggestion, subjectId)
            .copy(showErrors = attempted, saved = saved)
    }.combine(settings) { state, settings -> state.copy(settings = settings) }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun change(form: ExamForm) {
        edited.value = form
    }

    /** Un segundo toque no guarda el examen dos veces. */
    fun save() {
        attempted.value = true
        val exam = uiState.value?.exam ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            if (repository.save(exam) is SaveResult.Saved) {
                suggestion?.let { suggestions?.accept(it) }
                saved.value = true
            } else {
                busy = false
            }
        }
    }
}
