package com.luis.kairos.feature.home

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.CesiumClock
import com.luis.kairos.core.designsystem.KairosClock
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.PriorityCard
import com.luis.kairos.core.designsystem.PriorityLevel
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.designsystem.SessionButton
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.totalMinutes
import com.luis.kairos.core.timer.TimerState
import com.luis.kairos.core.timer.TimerStatus
import kotlinx.coroutines.delay

/** Desde aquí «Concentrarme» ya no cabe en media pantalla: los botones se apilan y van dos tarjetas por fila. */
private const val LARGE_FONT = 1.3f

/** Alto de las tarjetas en Figma. Se reserva desde el principio para que el reloj no cambie de tamaño al llegar. */
private val CardsHeight = 128.dp

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onSettings: () -> Unit,
    onAddSubject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        remainingMs = rememberRemaining(state.timer),
        onAction = { viewModel.onAction(it, state.timer.phase) },
        onSelectSubject = viewModel::selectSubject,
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
    onSelectSubject: (Long) -> Unit,
    onSettings: () -> Unit,
    onAddSubject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = KairosTheme.spacing.screenMargin
    val gap = KairosTheme.spacing.betweenCards
    val top = 4.dp
    val largeFont = LocalDensity.current.fontScale >= LARGE_FONT
    val columns = if (largeFont) 2 else 3
    val rows = state.subjects.orEmpty().chunked(columns)
    Column(modifier.fillMaxSize()) {
        Header(onSettings)
        BoxWithConstraints {
            val viewport = maxHeight - top - margin
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = margin, top = top, end = margin, bottom = margin),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                FirstView(viewport, gap, clock = { Clock(state, remainingMs) }) {
                    Controls(state.timer, stacked = largeFont, onAction)
                    when {
                        state.subjects == null -> Spacer(Modifier.height(CardsHeight))
                        rows.isEmpty() -> AddSubject(onAddSubject)
                        else -> SubjectRow(rows.first(), columns, onSelectSubject)
                    }
                }
                rows.drop(1).forEach { SubjectRow(it, columns, onSelectSubject) }
            }
        }
    }
}

@Composable
private fun Header(onSettings: () -> Unit) {
    val colors = KairosTheme.colors
    Row(
        Modifier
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
        Box(
            Modifier
                .size(KairosTheme.spacing.minTouch)
                .pressable(KairosTheme.shapes.card, colors.surface, onClick = onSettings),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(R.drawable.ic_settings),
                stringResource(R.string.home_settings),
                Modifier.size(20.dp),
                tint = colors.onSurface,
            )
        }
    }
}

/**
 * Lo que se ve al entrar: el reloj ocupa lo que dejan libre los botones y las primeras tarjetas.
 * Si no cabe, conserva su tamaño y la pantalla se desplaza.
 */
@Composable
private fun FirstView(height: Dp, gap: Dp, clock: @Composable () -> Unit, content: @Composable () -> Unit) {
    Layout(listOf(clock, content)) { (clocks, others), constraints ->
        val space = gap.roundToPx()
        val below = others.map { it.measure(constraints) }
        val free = height.roundToPx() - below.sumOf { space + it.height }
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
private fun Clock(state: HomeUiState, remainingMs: () -> Long) {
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
    val width = Modifier.fillMaxWidth()
    if (KairosTheme.style == AppStyle.KAIROS) {
        KairosClock(timer.phase, paused, remainingMs, timer.durationMs, state.session, label, detail, next, width)
    } else {
        val short = if (focus) {
            stringResource(R.string.home_session_short, state.session)
        } else {
            stringResource(R.string.home_break_short, totalMinutes(timer.durationMs))
        }
        CesiumClock(timer.phase, paused, remainingMs, timer.durationMs, label, short, detail, next, width)
    }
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

@Composable
private fun SubjectRow(subjects: List<HomeSubject>, columns: Int, onSelect: (Long) -> Unit) {
    Row(
        Modifier.height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
    ) {
        subjects.forEach { (overview, level, detail) ->
            val subject = overview.subject
            key(subject.id) {
                PriorityCard(
                    subject.symbol,
                    subject.name,
                    overview.sessions,
                    when (detail) {
                        is SubjectDetail.Studied -> stringResource(R.string.home_hours, detail.hours)
                        SubjectDetail.ExamToday -> stringResource(R.string.home_exam_today)
                        SubjectDetail.ExamTomorrow -> stringResource(R.string.home_exam_tomorrow)
                        is SubjectDetail.ExamInDays ->
                            pluralStringResource(R.plurals.home_exam_in_days, detail.days, detail.days)
                    },
                    level,
                    Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    onClickLabel = stringResource(R.string.home_select_subject),
                    // La que ya está en curso no promete nada al tocarla.
                    onClick = if (level == PriorityLevel.NOW) null else ({ onSelect(subject.id) }),
                )
            }
        }
        repeat(columns - subjects.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** Sin materias, el lugar de las tarjetas invita a registrar la primera. */
@Composable
private fun AddSubject(onClick: () -> Unit) {
    val colors = KairosTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = CardsHeight)
            .pressable(KairosTheme.shapes.card, colors.surfaceContainerHigh, onClick = onClick)
            .padding(KairosTheme.spacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_plus), contentDescription = null, Modifier.size(22.dp), tint = colors.primary)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.home_empty_title), color = colors.onSurface, style = KairosTheme.type.title)
            Text(stringResource(R.string.home_empty_text), color = colors.onSurfaceVariant, style = KairosTheme.type.support)
        }
    }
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
    HomeScreen(homeUiState(timer, Settings(), subjects), { remainingMs }, {}, {}, {}, {})
}
