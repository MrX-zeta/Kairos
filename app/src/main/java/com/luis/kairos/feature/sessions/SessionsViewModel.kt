package com.luis.kairos.feature.sessions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn

class SessionsViewModel(subjects: Flow<List<Subject>>, private val clock: Clock) : ViewModel() {
    private val picked = MutableStateFlow<PickedDay?>(null)

    val uiState: StateFlow<SessionsUiState> = combine(subjects, clock.minutes(), picked, ::sessionsUiState).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        sessionsUiState(subjects = null, LocalDateTime.now(clock), picked = null),
    )

    fun selectDay(day: DayOfWeek) {
        picked.value = PickedDay(day, LocalDate.now(clock))
    }
}

/** La hora, cada vez que cambia el minuto: así «ahora» pasa a tiempo de una clase a otra. */
private fun Clock.minutes(): Flow<LocalDateTime> = flow {
    while (true) {
        emit(LocalDateTime.now(this@minutes).truncatedTo(ChronoUnit.MINUTES))
        delay(60_000 - millis() % 60_000)
    }
}
