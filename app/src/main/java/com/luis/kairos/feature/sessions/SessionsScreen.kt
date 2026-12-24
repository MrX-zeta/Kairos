package com.luis.kairos.feature.sessions

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.textLocale
import com.luis.kairos.core.designsystem.FabClearance
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosDayChips
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSegmented
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.SubjectCard
import com.luis.kairos.core.designsystem.SubjectCell
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.ViewShift
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.designsystem.daysText
import com.luis.kairos.core.designsystem.hoursText
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.placementMotion
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.rememberTimeFormat
import com.luis.kairos.core.google.GoogleResult
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle

enum class SessionsTab(@StringRes val label: Int) {
    SCHEDULE(R.string.sessions_schedule),
    SUBJECTS(R.string.sessions_subjects),
    EXAMS(R.string.sessions_exams),
}

/** [exams] llena su pestaña: una pantalla no conoce a otra. Lleva su propio desplazamiento. */
@Composable
fun SessionsScreen(
    viewModel: SessionsViewModel,
    tab: SessionsTab,
    onSelectTab: (SessionsTab) -> Unit,
    onSearch: () -> Unit,
    onAddSubject: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onEditSession: (Long) -> Unit,
    exams: @Composable () -> Unit,
    /** Nulo sin una cuenta de Classroom conectada. */
    onClassroom: (() -> Unit)?,
    /** Si hay anuncios que buscar al jalar en Materias. */
    canSync: Boolean,
    onSynced: (GoogleResult<Int>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val syncing by viewModel.syncing.collectAsStateWithLifecycle()
    val synced by viewModel.synced.collectAsStateWithLifecycle()
    LaunchedEffect(synced) {
        synced?.let {
            onSynced(it)
            viewModel.onSyncTold()
        }
    }
    SessionsScreen(
        state,
        tab,
        onSelectTab,
        viewModel::selectDay,
        onSearch,
        onAddSubject,
        onOpenSubject,
        onEditSession,
        exams,
        modifier,
        onClassroom,
        syncing,
        onSync = if (canSync) viewModel::sync else null,
    )
}

@Composable
internal fun SessionsScreen(
    state: SessionsUiState,
    tab: SessionsTab,
    onSelectTab: (SessionsTab) -> Unit,
    onSelectDay: (DayOfWeek) -> Unit,
    onSearch: () -> Unit,
    onAddSubject: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onEditSession: (Long) -> Unit,
    exams: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onClassroom: (() -> Unit)? = null,
    syncing: Boolean = false,
    onSync: (() -> Unit)? = null,
) {
    val margin = KairosTheme.spacing.screenMargin
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = margin),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.nav_sessions),
                Modifier
                    .weight(1f)
                    .semantics { heading() },
                color = KairosTheme.colors.onSurface,
                style = KairosTheme.type.screenTitle,
            )
            KairosIconButton(R.drawable.ic_search, stringResource(R.string.search_hint), onSearch, filled = true)
            if (onClassroom != null) {
                KairosIconButton(R.drawable.ic_cap, stringResource(R.string.classroom), onClassroom, filled = true)
            }
        }
        KairosSegmented(
            SessionsTab.entries.map { stringResource(it.label) },
            tab.ordinal,
            onSelect = { onSelectTab(SessionsTab.entries[it]) },
            Modifier.padding(start = margin, top = 4.dp, end = margin),
        )
        val pages = rememberSaveableStateHolder()
        val shift = with(LocalDensity.current) { ViewShift.roundToPx() }
        AnimatedContent(tab, transitionSpec = { KairosMotion.sideways(targetState > initialState, shift) }) { shown ->
            // Cada pestaña recuerda dónde estaba su desplazamiento.
            pages.SaveableStateProvider(shown) {
                when (shown) {
                    SessionsTab.SCHEDULE -> Page {
                        KairosDayChips(setOf(state.day), onSelectDay, single = true)
                        WithSubjects(state.subjects, onAddSubject) {
                            AnimatedContent(
                                state,
                                transitionSpec = { KairosMotion.sideways(targetState.day > initialState.day, shift) },
                                contentKey = { it.day },
                            ) { Schedule(it, onOpenSubject) }
                        }
                        if (state.planned.isNotEmpty()) Planned(state.planned, state.today, onEditSession, Modifier.placementMotion())
                    }
                    SessionsTab.SUBJECTS -> {
                        val page = @Composable { Page { WithSubjects(state.subjects, onAddSubject) { Subjects(it, onOpenSubject) } } }
                        if (onSync != null) PullToSync(syncing, onSync, page) else page()
                    }
                    SessionsTab.EXAMS -> exams()
                }
            }
        }
    }
}

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    val margin = KairosTheme.spacing.screenMargin
    Column(
        Modifier
            // Hasta abajo: con pocas materias también se jala desde el hueco.
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = margin, top = 12.dp, end = margin, bottom = FabClearance),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** Sin materias, las dos pestañas invitan a registrar la primera. */
@Composable
private fun WithSubjects(
    subjects: List<Subject>?,
    onAddSubject: () -> Unit,
    content: @Composable (List<Subject>) -> Unit,
) {
    when {
        subjects == null -> Unit
        subjects.isEmpty() ->
            KairosAddCard(stringResource(R.string.home_empty_title), stringResource(R.string.sessions_empty_text), onAddSubject)
        else -> content(subjects)
    }
}

@Composable
private fun Schedule(state: SessionsUiState, onOpenSubject: (Long) -> Unit) {
    if (state.schedule.isEmpty()) {
        val locale = LocalResources.current.textLocale
        FreeSlot(stringResource(R.string.sessions_free_day, state.day.getDisplayName(TextStyle.FULL, locale)))
        return
    }
    val time = rememberTimeFormat()
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        state.schedule.forEach { item ->
            when (item) {
                // La hora ya va en el bloque: TalkBack no la repite.
                is ScheduleItem.Lesson -> key(item.subject.id, item.start) {
                    HourRow(time(item.start), spoken = false) {
                        SubjectCard(
                            item.subject,
                            hoursText(item.start, item.end, item.now),
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 142.dp),
                            onClickLabel = stringResource(R.string.sessions_open_subject),
                            onClick = { onOpenSubject(item.subject.id) },
                        )
                    }
                }
                is ScheduleItem.Free -> HourRow(time(item.start)) { FreeSlot(freeText(item.minutes)) }
            }
        }
    }
}

/** La hora al margen; con la letra muy grande, encima. */
@Composable
private fun HourRow(hour: String, spoken: Boolean = true, content: @Composable () -> Unit) {
    val label = @Composable { modifier: Modifier ->
        Text(
            hour,
            if (spoken) modifier else modifier.clearAndSetSemantics {},
            color = KairosTheme.colors.onSurfaceVariant,
            style = KairosTheme.type.data,
        )
    }
    if (KairosTheme.largeFont) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            label(Modifier)
            content()
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // En sp, para que «12:00» quepa en un renglón con cualquier letra.
            label(Modifier.width(with(LocalDensity.current) { 46.sp.toDp() }))
            content()
        }
    }
}

@Composable
private fun FreeSlot(text: String) {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .border(1.dp, colors.surfaceContainerHigh, KairosTheme.shapes.control)
            .padding(KairosTheme.spacing.screenMargin),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, color = colors.onSurfaceVariant, style = KairosTheme.type.data)
    }
}

@Composable
private fun freeText(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        rest == 0 -> pluralStringResource(R.plurals.sessions_free_hours, hours, hours)
        hours == 0 -> pluralStringResource(R.plurals.sessions_free_minutes, rest, rest)
        else -> stringResource(R.string.sessions_free_hours_minutes, hours, rest)
    }
}

/** Son pocas y de cualquier día: van juntas bajo el horario. */
@Composable
private fun Planned(sessions: List<PlannedSession>, today: LocalDate, onEdit: (Long) -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val time = rememberTimeFormat()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        Text(
            stringResource(R.string.planned_title),
            Modifier
                .padding(start = 4.dp, top = 12.dp)
                .semantics { heading() },
            color = colors.onSurface,
            style = type.body.copy(fontWeight = FontWeight.SemiBold),
        )
        sessions.forEach { session ->
            key(session.id) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 72.dp)
                        .pressable(
                            KairosTheme.shapes.card,
                            colors.surface,
                            Touch.TONE,
                            onClickLabel = stringResource(R.string.planned_edit),
                            onClick = { onEdit(session.id) },
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Repite el nombre: TalkBack no lo lee.
                    FittedText(
                        session.subject.symbol,
                        type.symbol.copy(fontSize = 26.sp, lineHeight = 32.sp),
                        session.subject.color.ink,
                        Modifier
                            .width(with(LocalDensity.current) { 42.sp.toDp() })
                            .clearAndSetSemantics {},
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(session.subject.name, color = colors.onSurface, style = type.body.copy(fontWeight = FontWeight.SemiBold))
                        Text(
                            stringResource(
                                R.string.planned_detail,
                                dayText(session.date, today),
                                time(session.start),
                                pluralStringResource(R.plurals.session_count, session.count, session.count),
                            ),
                            color = colors.onSurfaceVariant,
                            style = type.data.copy(fontWeight = FontWeight.Normal),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Subjects(subjects: List<Subject>, onOpenSubject: (Long) -> Unit) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val columns = if (KairosTheme.largeFont) 1 else 2
    Column(verticalArrangement = gap) {
        subjects.chunked(columns).forEach { row ->
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gap) {
                row.forEach { subject ->
                    key(subject.id) {
                        SubjectCell(
                            subject,
                            daysText(subject.classTimes).ifEmpty { stringResource(R.string.sessions_no_times) },
                            Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClickLabel = stringResource(R.string.sessions_open_subject),
                            onClick = { onOpenSubject(subject.id) },
                        )
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun SchedulePreview() = SessionsPreview()

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun SubjectsPreview() = SessionsPreview(SessionsTab.SUBJECTS)

@Preview(widthDp = 412, heightDp = 785, fontScale = 2f)
@Composable
private fun ScheduleLargeFontPreview() = SessionsPreview()

@Preview(widthDp = 412, heightDp = 400)
@Composable
private fun SessionsEmptyPreview() = SessionsPreview(subjects = emptyList())

@Composable
private fun SessionsPreview(tab: SessionsTab = SessionsTab.SCHEDULE, subjects: List<Subject> = previewSubjects) = KairosTheme {
    SessionsScreen(
        sessionsUiState(subjects, previewPlanned, LocalDateTime.of(2026, 7, 22, 9, 30), picked = null),
        tab,
        onSelectTab = {},
        onSelectDay = {},
        onSearch = {},
        onAddSubject = {},
        onOpenSubject = {},
        onEditSession = {},
        exams = {},
    )
}

private val previewSubjects = listOf(
    previewSubject(1, "Administración de servidores", "As", SubjectColor.GREEN, "Mtro. Iván Cruz", 7, DayOfWeek.MONDAY),
    previewSubject(2, "Bases de datos", "Bd", SubjectColor.BLUE, "Mtra. Elena Ríos", 9, DayOfWeek.FRIDAY),
    previewSubject(3, "Programación para Inteligencia Artificial", "IA", SubjectColor.VIOLET, "Dr. Óscar Luna", 12, DayOfWeek.TUESDAY),
)

private val previewPlanned = listOf(PlannedSession(1, previewSubjects[1], LocalDate.of(2026, 7, 22), LocalTime.of(18, 0), 4))

private fun previewSubject(id: Long, name: String, symbol: String, color: SubjectColor, teacher: String, hour: Int, day: DayOfWeek) =
    Subject(
        id, name, symbol, color, teacher,
        listOf(day, DayOfWeek.WEDNESDAY).sorted().map { ClassTime(it, LocalTime.of(hour, 0), LocalTime.of(hour + 2, 0)) },
    )
