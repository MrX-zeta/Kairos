package com.luis.kairos.feature.exams

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.ExamRepository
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.launch

/** [id] es 0 para un examen nuevo. */
class ExamFormViewModel(
    private val id: Long,
    savedState: SavedStateHandle,
    private val repository: ExamRepository,
    subjects: Flow<List<Subject>>,
    settings: Flow<Settings>,
    private val clock: Clock,
) : ViewModel() {
    private val edited = savedState.getMutableStateFlow<ExamForm?>("form", null)
    private val attempted = savedState.getMutableStateFlow("attempted", false)
    private val saved = MutableStateFlow(false)
    private var busy = false

    /** Nulo mientras se leen las materias y el examen. */
    val uiState: StateFlow<ExamFormUiState?> = combine(
        // Una sola vez: lo que se guarda no debe cambiar el formulario mientras se cierra.
        repository.exams.take(1),
        subjects,
        edited,
        attempted,
        saved,
    ) { exams, subjects, edited, attempted, saved ->
        examFormUiState(edited, exams.find { it.id == id }, subjects, LocalDate.now(clock))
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
            if (repository.save(exam) is SaveResult.Saved) saved.value = true else busy = false
        }
    }
}
