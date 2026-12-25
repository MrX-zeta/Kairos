package com.luis.kairos.feature.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.minutes
import com.luis.kairos.core.google.GoogleResult
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionsViewModel(
    subjects: Flow<List<Subject>>,
    planned: PlannedSessionRepository,
    private val clock: Clock,
    private val sync: suspend () -> GoogleResult<Int>,
) : ViewModel() {
    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _synced = MutableStateFlow<GoogleResult<Int>?>(null)

    /** Cómo terminó la última búsqueda, hasta que la pantalla lo dice. */
    val synced: StateFlow<GoogleResult<Int>?> = _synced.asStateFlow()

    fun sync() {
        if (_syncing.value) return
        _syncing.value = true
        viewModelScope.launch {
            _synced.value = sync.invoke()
            _syncing.value = false
        }
    }

    fun onSyncTold() {
        _synced.value = null
    }

    private val picked = MutableStateFlow<PickedDay?>(null)

    val uiState: StateFlow<SessionsUiState> = combine(
        subjects,
        planned.observeFrom(LocalDate.now(clock)),
        clock.minutes(),
        picked,
        ::sessionsUiState,
    ).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        sessionsUiState(subjects = null, planned = emptyList(), LocalDateTime.now(clock), picked = null),
    )

    fun selectDay(day: DayOfWeek) {
        picked.value = PickedDay(day, LocalDate.now(clock))
    }
}
