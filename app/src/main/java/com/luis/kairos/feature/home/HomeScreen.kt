package com.luis.kairos.feature.home

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.PriorityCard
import com.luis.kairos.core.designsystem.PriorityLevel
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.designsystem.SessionButton
import com.luis.kairos.core.designsystem.SessionClock
import com.luis.kairos.core.designsystem.placementMotion
import com.luis.kairos.core.designsystem.reliefScroll
import com.luis.kairos.core.designsystem.totalMinutes
import com.luis.kairos.core.timer.SESSIONS_PER_CYCLE
import com.luis.kairos.core.timer.TimerState
import com.luis.kairos.core.timer.TimerStatus
import kotlinx.coroutines.delay

/** Alto de las tarjetas en Figma. Se reserva desde el principio para que el reloj no cambie de tamaño al llegar. */
private val CardsHeight = 128.dp

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSelectSubject: (Subject?) -> Unit,
    onSettings: () -> Unit,
    onAddSubject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        remainingMs = rememberRemaining(state.timer),
        onAction = { viewModel.onAction(it, state.timer.phase) },
        onEnd = viewModel::end,
        onSelectSubject = onSelectSubject,
        onSettings = onSettings,
        onAddSubject = onAddSubject,
        modifier = modifier,
    )
}

/** Lo que falta, contado solo mientras la pantalla está visible. */
@Composable
private fun rememberRemaining(timer: TimerState): () -> Long {
    // Con cada cambio se vuelve a leer la hora: con la de antes de una pausa, el primer cuadro mentiría.
    val now = remember(timer) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val remaining = remember(timer) { { timer.remainingMs(now.longValue) } }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(timer, lifecycle) {
        if (timer.status != TimerStatus.RUNNING) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            now.longValue = SystemClock.elapsedRealtime()
            while (remaining() > 0) {
                // Despierta justo cuando cambia el segundo.
                delay((remaining() - 1) % 1_000 + 1)
                now.longValue = SystemClock.elapsedRealtime()
            }
        }
    }
    return remaining
}

@Composable
internal fun HomeScreen(
    state: HomeUiState,
    remainingMs: () -> Long,
    onAction: (SessionAction) -> Unit,
    onEnd: () -> Unit,
    onSelectSubject: (Subject?) -> Unit,
    onSettings: () -> Unit,
    onAddSubject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = KairosTheme.spacing.screenMargin
    val gap = KairosTheme.spacing.betweenCards
    val top = 4.dp
    val largeFont = KairosTheme.largeFont
    val paused = state.timer.status == TimerStatus.PAUSED
    // Si se reanuda desde la notificación, ya no hay nada que confirmar.
    var ending by rememberSaveable(paused) { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        Header(onSettings)
        BoxWithConstraints {
            val viewport = maxHeight - top - margin
            Column(
                Modifier
                    .reliefScroll(rememberScrollState())
                    .padding(start = margin, top = top, end = margin, bottom = margin),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                FirstView(viewport, gap, clock = { Clock(state, remainingMs, onEnd = { ending = true }) }) {
                    Controls(state.timer, stacked = largeFont, onAction)
                    when {
                        state.subjects == null -> Spacer(Modifier.height(CardsHeight))
                        // Sin materias, el lugar de las tarjetas invita a registrar la primera.
                        state.subjects.isEmpty() ->
                            KairosAddCard(
                                stringResource(R.string.home_empty_title),
                                stringResource(R.string.home_empty_text),
                                onAddSubject,
                                Modifier.heightIn(min = CardsHeight),
                            )
                        else -> SubjectGrid(state.subjects, columns = if (largeFont) 2 else 3, gap, onSelectSubject)
                    }
                }
            }
        }
    }
    if (ending) {
        KairosDialog(
            stringResource(R.string.home_end_title),
            stringResource(R.string.home_end_text),
            stringResource(R.string.home_end_confirm),
            onConfirm = { ending = false; onEnd() },
            onDismiss = { ending = false },
            cancel = stringResource(R.string.home_end_cancel),
        )
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    val colors = KairosTheme.colors
    Row(
        Modifier
            .zIndex(1f)
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = KairosTheme.spacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp)) {
            Icon(painterResource(R.drawable.ic_logo_disc), contentDescription = null, tint = colors.onSurface)
            Icon(painterResource(R.drawable.ic_logo_session), contentDescription = null, tint = colors.primary)
        }
        Text(
            stringResource(R.string.app_name),
            Modifier
                .weight(1f)
                .semantics { heading() },
            color = colors.onSurface,
            style = KairosTheme.type.subscreenTitle,
        )
        KairosIconButton(R.drawable.ic_settings, stringResource(R.string.home_settings), onSettings, filled = true)
    }
}

/**
 * Lo que se ve al entrar: el reloj ocupa lo que dejan libre los botones y la primera fila de tarjetas.
 * Si no cabe, conserva su tamaño y la pantalla se desplaza.
 */
@Composable
private fun FirstView(height: Dp, gap: Dp, clock: @Composable () -> Unit, content: @Composable () -> Unit) {
    Layout(listOf(clock, content)) { (clocks, others), constraints ->
        val space = gap.roundToPx()
        val below = others.map { it.measure(constraints) }
        val free = height.roundToPx() - below.sumOf { other ->
            space + (other[FirstRow].takeIf { it != AlignmentLine.Unspecified } ?: other.height)
        }
        val clockPlaceable = clocks.single().measure(constraints.copy(minHeight = free.coerceAtLeast(0)))
        layout(constraints.maxWidth, clockPlaceable.height + below.sumOf { space + it.height }) {
            clockPlaceable.placeRelative(0, 0)
            below.fold(clockPlaceable.height + space) { y, placeable ->
                placeable.placeRelative(0, y)
                y + placeable.height + space
            }
        }
    }
}

@Composable
private fun Clock(state: HomeUiState, remainingMs: () -> Long, onEnd: () -> Unit) {
    val timer = state.timer
    val focus = timer.phase == Phase.FOCUS
    val paused = timer.status == TimerStatus.PAUSED
    val label = stringResource(
        when {
            paused -> R.string.home_paused
            focus -> R.string.timer_focus
            timer.phase == Phase.SHORT_BREAK -> R.string.timer_short_break
            else -> R.string.timer_long_break
        },
    )
    val detail = when {
        focus -> stringResource(R.string.timer_session, state.session)
        state.session > 0 -> stringResource(R.string.home_session_done, state.session)
        else -> ""
    }
    val next = when (val next = state.next) {
        is Next.Break -> pluralStringResource(
            if (next.long) R.plurals.home_next_long_break else R.plurals.home_next_break,
            next.minutes,
            next.minutes,
        )
        is Next.Focus -> stringResource(R.string.timer_next_session, next.session)
    }
    val short = if (focus) {
        stringResource(R.string.home_session_short, state.session)
    } else {
        stringResource(R.string.home_break_short, totalMinutes(timer.durationMs))
    }
    SessionClock(
        timer.phase,
        idle = timer.status == TimerStatus.IDLE,
        paused,
        remainingMs,
        timer.durationMs,
        state.session,
        SESSIONS_PER_CYCLE,
        subject = state.subjects?.let { all -> all.find { it.level == PriorityLevel.NOW }?.overview?.subject?.name.orEmpty() },
        label,
        short,
        detail,
        next,
        Modifier.fillMaxWidth(),
        onEnd.takeIf { paused },
    )
}

@Composable
private fun Controls(timer: TimerState, stacked: Boolean, onAction: (SessionAction) -> Unit) {
    val main = when (timer.status) {
        TimerStatus.IDLE -> SessionAction.START
        TimerStatus.RUNNING -> SessionAction.PAUSE
        TimerStatus.PAUSED -> SessionAction.RESUME
    }
    val skip = if (timer.phase == Phase.FOCUS) SessionAction.BREAK else SessionAction.FOCUS
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    if (stacked) {
        Column(verticalArrangement = gap) {
            SessionButton(main, { onAction(main) }, Modifier.fillMaxWidth())
            SessionButton(skip, { onAction(skip) }, Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = gap) {
            SessionButton(main, { onAction(main) }, Modifier.weight(1f))
            SessionButton(skip, { onAction(skip) }, Modifier.weight(1f))
        }
    }
}

/** Dónde termina la primera fila de tarjetas. */
private val FirstRow = HorizontalAlignmentLine(::minOf)

/** Todas en un mismo contenedor: al elegir una, se ve ir a su lugar y a las demás recorrerse. */
@Composable
private fun SubjectGrid(subjects: List<HomeSubject>, columns: Int, gap: Dp, onSelect: (Subject?) -> Unit) {
    Layout({ subjects.forEach { key(it.overview.subject.id) { SubjectCard(it, onSelect) } } }) { cards, constraints ->
        val space = gap.roundToPx()
        val width = (constraints.maxWidth - space * (columns - 1)) / columns
        val rows = cards.chunked(columns).map { row ->
            val height = row.maxOf { it.minIntrinsicHeight(width) }
            row.map { it.measure(Constraints.fixed(width, height)) }
        }
        val height = rows.sumOf { it.first().height } + space * (rows.size - 1)
        layout(constraints.maxWidth, height, mapOf(FirstRow to rows.first().first().height)) {
            rows.fold(0) { y, row ->
                row.forEachIndexed { column, card -> card.placeRelative(column * (width + space), y) }
                y + row.first().height + space
            }
        }
    }
}

@Composable
private fun SubjectCard(item: HomeSubject, onSelect: (Subject?) -> Unit) {
    val (overview, level, detail) = item
    val subject = overview.subject
    val now = level == PriorityLevel.NOW
    PriorityCard(
        subject.symbol,
        subject.name,
        overview.sessions,
        when (detail) {
            is SubjectDetail.Studied -> stringResource(R.string.home_hours, detail.hours)
            SubjectDetail.ExamToday -> stringResource(R.string.home_exam_today)
            SubjectDetail.ExamTomorrow -> stringResource(R.string.home_exam_tomorrow)
            is SubjectDetail.ExamInDays -> pluralStringResource(R.plurals.home_exam_in_days, detail.days, detail.days)
        },
        level,
        // La elegida pasa por encima de las demás.
        Modifier
            .zIndex(if (now) 1f else 0f)
            .placementMotion(),
        onClickLabel = stringResource(if (now) R.string.home_clear_subject else R.string.home_select_subject),
        onClick = { onSelect(subject.takeUnless { now }) },
    )
}

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun HomeFocusPreview() = HomePreview(TimerState(status = TimerStatus.RUNNING, session = 2, subjectId = 1), 1_104_000)

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun HomeBreakPreview() = HomePreview(
    TimerState(Phase.SHORT_BREAK, TimerStatus.RUNNING, durationMs = 300_000, session = 3, subjectId = 1),
    220_000,
    AppTheme.BLUE_LINE,
)

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun HomePausedPreview() =
    HomePreview(TimerState(status = TimerStatus.PAUSED, session = 2, subjectId = 1), 1_104_000, AppTheme.BLUE_LINE)

@Preview(widthDp = 360, heightDp = 600, fontScale = 2f)
@Composable
private fun HomeLargeFontPreview() = HomePreview(TimerState(), 1_500_000)

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun HomeEmptyPreview() = HomePreview(TimerState(), 1_500_000, subjects = emptyList())

@Composable
private fun HomePreview(
    timer: TimerState,
    remainingMs: Long,
    theme: AppTheme = AppTheme.EMBER,
    subjects: List<SubjectOverview> = listOf(
        SubjectOverview(Subject(1, "Datos", "Da", SubjectColor.entries[0]), sessions = 12, focusMs = 18_000_000, examInDays = null),
        SubjectOverview(Subject(2, "Redes", "Re", SubjectColor.entries[1]), sessions = 4, focusMs = 6_000_000, examInDays = 6),
        SubjectOverview(Subject(3, "Cálculo", "Ca", SubjectColor.entries[2]), sessions = 8, focusMs = 12_000_000, examInDays = 15),
    ),
) = KairosTheme(theme) {
    HomeScreen(homeUiState(timer, Settings(), subjects), { remainingMs }, {}, {}, {}, {}, {})
}
