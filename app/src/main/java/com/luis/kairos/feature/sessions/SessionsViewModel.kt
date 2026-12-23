package com.luis.kairos.feature.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.classroom.ClassroomResult
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.Subject
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionsViewModel(
    subjects: Flow<List<Subject>>,
    planned: PlannedSessionRepository,
    private val clock: Clock,
    private val sync: suspend () -> ClassroomResult<Int>,
) : ViewModel() {
    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _synced = MutableStateFlow<ClassroomResult<Int>?>(null)

    /** Cómo terminó la última búsqueda, hasta que la pantalla lo dice. */
    val synced: StateFlow<ClassroomResult<Int>?> = _synced.asStateFlow()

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

/** La hora, cada vez que cambia el minuto: así «ahora» pasa a tiempo de una clase a otra. */
internal fun Clock.minutes(): Flow<LocalDateTime> = flow {
    while (true) {
        emit(LocalDateTime.now(this@minutes).truncatedTo(ChronoUnit.MINUTES))
        delay(60_000 - millis() % 60_000)
    }
}
