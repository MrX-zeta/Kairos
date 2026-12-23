package com.luis.kairos.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.today
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

class StatsViewModel(private val log: SessionLogRepository, clock: Clock) : ViewModel() {
    /** Nulo es el mes de hoy, aunque cambie con la app abierta. */
    private val picked = MutableStateFlow<YearMonth?>(null)
    private val selected = MutableStateFlow<LocalDate?>(null)

    /** Nulo mientras se leen los datos. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StatsUiState?> = combine(picked, clock.today()) { month, today -> (month ?: YearMonth.from(today)) to today }
        .flatMapLatest { (month, today) ->
            combine(log.month(month), log.firstMonth, selected) { stats, first, selected ->
                statsUiState(month, stats, first, today, selected)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun showMonth(month: YearMonth) {
        picked.value = month
        selected.value = null
    }

    /** Tocar otra vez el mismo día lo suelta. */
    fun selectDay(day: LocalDate) {
        selected.value = day.takeIf { it != selected.value }
    }
}
