package com.luis.kairos.feature.sessions

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.minutes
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

/** [id] es 0 para una sesión nueva. */
class SessionFormViewModel(
    private val id: Long,
    savedState: SavedStateHandle,
    private val repository: PlannedSessionRepository,
    subjects: Flow<List<Subject>>,
    settings: Flow<Settings>,
    clock: Clock,
) : ViewModel() {
    private val edited = savedState.getMutableStateFlow<SessionForm?>("form", null)
    private val attempted = savedState.getMutableStateFlow("attempted", false)
    private val result = MutableStateFlow<SessionFormResult?>(null)
    private var busy = false

    private val base = combine(
        // Una sola vez: lo que se guarda no debe cambiar el formulario mientras se cierra.
        repository.observeFrom(LocalDate.now(clock)).take(1),
        subjects,
        settings,
        // Una hora que era válida puede pasar con el formulario abierto.
        clock.minutes(),
    ) { sessions, subjects, settings, now ->
        { edited: SessionForm? -> sessionFormUiState(edited, sessions.find { it.id == id }, subjects, settings, now) }
    }

    /** Nulo mientras se leen los datos. */
    val uiState: StateFlow<SessionFormUiState?> = combine(base, edited, attempted, result) { state, edited, attempted, result ->
        state(edited).copy(showErrors = attempted, result = result)
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    fun change(form: SessionForm) {
        edited.value = form
    }

    fun save() {
        attempted.value = true
        val session = uiState.value?.session ?: return
        finish(SessionFormResult.SAVED) { repository.save(session) is SaveResult.Saved }
    }

    fun delete() = finish(SessionFormResult.DELETED) {
        repository.delete(id)
        true
    }

    /** Un segundo toque no guarda la sesión dos veces. */
    private fun finish(success: SessionFormResult, action: suspend () -> Boolean) {
        if (busy) return
        busy = true
        viewModelScope.launch {
            if (action()) result.value = success else busy = false
        }
    }
}
