package com.luis.kairos.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.timer.TimerEngine
import com.luis.kairos.core.timer.TimerStatus
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** La materia que se acaba de cambiar; nula si se quitó. Todavía se puede volver a [previousId]. */
data class SubjectChange(val subject: Subject?, val previousId: Long?)

/** Vive con la navegación, como los exámenes: «Deshacer» sigue ahí al cambiar de pantalla. [initialSettings] son los ya leídos durante el splash: el primer cuadro sale con sus minutos. */
class HomeViewModel(
    private val timer: TimerEngine,
    initialSettings: Settings,
    settings: Flow<Settings>,
    overviews: Flow<List<SubjectOverview>>,
) : ViewModel() {
    val uiState: StateFlow<HomeUiState> = combine(timer.state, settings, overviews, ::homeUiState).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        homeUiState(timer.state.value, initialSettings, overviews = null),
    )

    private val _changed = MutableStateFlow<SubjectChange?>(null)
    val changed: StateFlow<SubjectChange?> = _changed.asStateFlow()

    /** [seen] es la fase dibujada al tocar: un segundo toque no salta también la siguiente. */
    fun onAction(action: SessionAction, seen: Phase) {
        viewModelScope.launch {
            when (action) {
                SessionAction.START -> timer.start()
                SessionAction.PAUSE -> timer.pause()
                SessionAction.RESUME -> timer.resume()
                SessionAction.BREAK, SessionAction.FOCUS -> timer.skip(seen)
            }
        }
    }

    fun end() {
        viewModelScope.launch { timer.end() }
    }

    /** Sin materia si [subject] es nulo. Elegir una antes de empezar no necesita aviso. */
    fun selectSubject(subject: Subject?) {
        viewModelScope.launch {
            val before = timer.state.value
            timer.selectSubject(subject?.id)
            _changed.value = SubjectChange(subject, before.subjectId)
                .takeIf { subject == null || before.status != TimerStatus.IDLE }
        }
    }

    fun undo() {
        val change = _changed.value ?: return
        forget()
        viewModelScope.launch { timer.selectSubject(change.previousId) }
    }

    fun forget() {
        _changed.value = null
    }
}
