package com.luis.kairos.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.timer.TimerEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [initialSettings] son los ya leídos durante el splash: el primer cuadro sale con sus minutos. */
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

    fun selectSubject(id: Long) {
        viewModelScope.launch { timer.selectSubject(id) }
    }
}
