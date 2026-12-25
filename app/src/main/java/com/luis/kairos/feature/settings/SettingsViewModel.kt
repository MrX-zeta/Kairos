package com.luis.kairos.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.timer.TimerEngine
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Para Ajustes y Apariencia. [initial] son los ya leídos: ningún interruptor salta al abrir. */
class SettingsViewModel(initial: Settings, private val repository: SettingsRepository, private val timer: TimerEngine) : ViewModel() {
    val uiState: StateFlow<Settings> = repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initial)

    fun update(change: (Settings) -> Settings) {
        viewModelScope.launch {
            repository.update(change)
            // El reloj en reposo toma sus minutos nuevos, y la notificación aparece si se acaba de encender.
            timer.sync()
        }
    }
}
