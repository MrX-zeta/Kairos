package com.luis.kairos.feature.search

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.SearchRepository
import com.luis.kairos.core.data.SearchResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    /** Lo buscado para obtener [results]: siempre van juntos. */
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val recents: List<String> = emptyList(),
)

class SearchViewModel(savedState: SavedStateHandle, private val repository: SearchRepository) : ViewModel() {
    private val _query = savedState.getMutableStateFlow("query", "")
    val query: StateFlow<String> = _query.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SearchUiState> = combine(
        _query.flatMapLatest { query -> repository.search(query).map { query to it } },
        repository.recents,
    ) { (query, results), recents -> SearchUiState(query, results, recents) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun search(query: String) {
        _query.value = query
    }

    /** Se recuerda lo elegido y no lo escrito: «Redes» dice más que «re». */
    fun remember(chosen: String) {
        viewModelScope.launch { repository.remember(chosen) }
    }

    fun forget(recent: String) {
        viewModelScope.launch { repository.forget(recent) }
    }

    fun clearRecents() {
        viewModelScope.launch { repository.clearRecents() }
    }
}
