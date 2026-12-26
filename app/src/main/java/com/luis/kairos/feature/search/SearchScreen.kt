package com.luis.kairos.feature.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.SearchResult
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.matchRange
import com.luis.kairos.core.data.shortDate
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosSearchField
import com.luis.kairos.core.designsystem.KairosSearchSuggestions
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.SearchSuggestion
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.rowMotion
import com.luis.kairos.core.designsystem.toneIndication
import java.time.LocalDate

@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenSubject: (Long) -> Unit,
    onOpenExam: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    SearchScreen(
        query,
        state,
        viewModel::search,
        onOpen = { result ->
            when (result) {
                is SearchResult.OfSubject -> {
                    // Se encontró por su nombre o por quien la da.
                    val subject = result.subject
                    viewModel.remember(if (result.byTeacher(state.query)) subject.teacher.orEmpty() else subject.name)
                    onOpenSubject(subject.id)
                }
                is SearchResult.OfExam -> {
                    viewModel.remember(result.title)
                    onOpenExam(result.upcoming.exam.id)
                }
            }
        },
        viewModel::forget,
        viewModel::clearRecents,
        onBack,
        modifier,
    )
}

private fun SearchResult.OfSubject.byTeacher(query: String) = matchRange(subject.name, query) == null

@Composable
internal fun SearchScreen(
    query: String,
    state: SearchUiState,
    onSearch: (String) -> Unit,
    onOpen: (SearchResult) -> Unit,
    onForget: (String) -> Unit,
    onClearRecents: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = KairosTheme.spacing.screenMargin
    val focus = remember { FocusRequester() }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Solo al abrir: al volver de un resultado, el teclado no lo tapa todo otra vez.
        if (!opened) focus.requestFocus()
        opened = true
    }
    Column(modifier.fillMaxSize()) {
        KairosSearchField(query, onSearch, onBack, Modifier.padding(start = margin, top = 4.dp, end = margin), focus)
        LazyColumn(contentPadding = PaddingValues(margin)) {
            // Juntos: si los resultados llegaran como otra fila, la lista se quedaría anclada a las recientes.
            item(key = 0) {
                Column {
                    if (state.results.isNotEmpty()) {
                        KairosSearchSuggestions(
                            state.query,
                            state.results.map { it.suggestion(state.query) },
                            { onOpen(state.results[it]) },
                            Modifier.padding(bottom = margin),
                        )
                    } else if (state.query.isNotBlank()) {
                        Text(
                            stringResource(R.string.search_empty, state.query.trim()),
                            Modifier
                                .padding(start = 4.dp, top = 4.dp, end = 4.dp, bottom = margin + 4.dp)
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            color = KairosTheme.colors.onSurfaceVariant,
                            style = KairosTheme.type.body,
                        )
                    }
                    if (state.recents.isNotEmpty()) RecentsHeader(onClearRecents)
                }
            }
            items(state.recents, key = { it }) {
                // Al escribir, los resultados crecen encima: ahí las filas no rebotan con cada letra.
                Recent(it, onSearch, onForget, Modifier.rowMotion(this, moves = state.query.isBlank()))
            }
        }
    }
}

@Composable
private fun SearchResult.suggestion(query: String): SearchSuggestion = when (this) {
    is SearchResult.OfSubject -> SearchSuggestion(
        R.drawable.ic_book,
        subject.name,
        subject.teacher?.takeIf { byTeacher(query) } ?: stringResource(R.string.search_subject),
        listOfNotNull(subject.name, subject.teacher),
    )
    is SearchResult.OfExam -> SearchSuggestion(
        R.drawable.ic_calendar,
        title,
        LocalResources.current.shortDate(upcoming.exam.date),
        listOf(upcoming.exam.subject.name),
    )
}

@Composable
private fun RecentsHeader(onClear: () -> Unit) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    var clearing by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.search_recents),
            Modifier
                .weight(1f)
                .semantics { heading() },
            color = colors.onSurface,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
        )
        Box(
            Modifier
                .heightIn(min = KairosTheme.spacing.minTouch)
                .pressable(KairosTheme.shapes.control, Color.Transparent, Touch.RIPPLE, flat = true) { clearing = true }
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                stringResource(R.string.search_recents_clear),
                color = colors.primaryText,
                style = type.support.copy(fontWeight = FontWeight.SemiBold),
            )
        }
    }
    if (clearing) {
        KairosDialog(
            stringResource(R.string.search_recents_clear_title),
            stringResource(R.string.search_recents_clear_text),
            stringResource(R.string.search_recents_clear),
            onConfirm = { clearing = false; onClear() },
            onDismiss = { clearing = false },
        )
    }
}

@Composable
private fun Recent(recent: String, onSearch: (String) -> Unit, onForget: (String) -> Unit, modifier: Modifier) {
    val colors = KairosTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clip(KairosTheme.shapes.control)
            .clickable(null, toneIndication(), role = Role.Button) { onSearch(recent) }
            .padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_clock), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        Text(recent, Modifier.weight(1f), color = colors.onSurface, asWritten = true, style = KairosTheme.type.body)
        KairosIconButton(
            R.drawable.ic_close,
            stringResource(R.string.search_recent_forget, recent),
            { onForget(recent) },
            size = 18.dp,
            tint = colors.onSurfaceVariant,
        )
    }
}

@Preview(widthDp = 412, heightDp = 600)
@Composable
private fun SearchScreenPreview() = SearchPreview(
    SearchUiState("ser", previewResults, listOf("Redes", "Examen de Cálculo", "Mtra. Elena Ríos")),
)

@Preview(widthDp = 412, heightDp = 500, fontScale = 2f)
@Composable
private fun SearchScreenEmptyPreview() = SearchPreview(SearchUiState("xyz", recents = listOf("Redes")))

@Composable
private fun SearchPreview(state: SearchUiState) = KairosTheme { SearchScreen(state.query, state, {}, {}, {}, {}, {}) }

private val previewResults = Subject(1, "Administración de servidores", "As", SubjectColor.GREEN).let {
    listOf(
        SearchResult.OfSubject(it),
        SearchResult.OfExam(UpcomingExam(Exam(1, it, LocalDate.of(2027, 1, 18)), 26), "Examen de ${it.name}"),
    )
}
