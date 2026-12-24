package com.luis.kairos.feature.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.DayStats
import com.luis.kairos.core.data.MonthStats
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectFocus
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.reliefScroll
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.ceil

@Composable
fun StatsScreen(viewModel: StatsViewModel, modifier: Modifier = Modifier, lit: Boolean = false, onLit: () -> Unit = {}) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    StatsScreen(state, viewModel::showMonth, viewModel::selectDay, modifier, lit, onLit)
}

/** [state] es nulo mientras se leen los datos: el título ya está en su lugar. Sin [lit], el mapa se enciende y avisa con [onLit]. */
@Composable
internal fun StatsScreen(
    state: StatsUiState?,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
    lit: Boolean = false,
    onLit: () -> Unit = {},
) {
    val margin = KairosTheme.spacing.screenMargin
    Column(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = margin),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                stringResource(R.string.nav_stats),
                Modifier.semantics { heading() },
                color = KairosTheme.colors.onSurface,
                style = KairosTheme.type.screenTitle,
            )
        }
        if (state == null) return@Column
        Column(
            Modifier
                .reliefScroll(rememberScrollState())
                .padding(start = margin, end = margin, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
        ) {
            HeatMap(state, onMonth, onDay, lit, onLit)
            Summary(state.stats)
            BySubject(state.stats.bySubject)
        }
    }
}

@Composable
private fun Summary(stats: MonthStats) {
    val colors = KairosTheme.colors
    TilePair(
        { Tile(stringResource(R.string.stats_focus), durationText(stats.focusMs), colors.primary, colors.onPrimary, colors.onPrimary, it) },
        { Tile(stringResource(R.string.stats_rest), durationText(stats.restMs), colors.secondary, colors.onSecondary, colors.onSecondary, it) },
    )
    TilePair(
        { Tile(stringResource(R.string.stats_sessions), "${stats.sessions}", colors.surface, colors.onSurfaceVariant, colors.onSurface, it) },
        {
            Tile(
                stringResource(R.string.stats_active_days),
                stringResource(R.string.stats_active_days_value, stats.activeDays, stats.countedDays),
                colors.surface, colors.onSurfaceVariant, colors.onSurface, it,
            )
        },
    )
}

/** Dos a lo ancho; con la letra muy grande, una sobre otra. */
@Composable
private fun TilePair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    if (KairosTheme.largeFont) {
        Column(verticalArrangement = gap) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = gap) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

@Composable
private fun Tile(name: String, value: String, container: Color, nameColor: Color, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .semantics(mergeDescendants = true) {}
            .elevated(KairosTheme.shapes.card, container)
            .heightIn(min = 82.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(name, color = nameColor, style = KairosTheme.type.data)
        FittedText(value, KairosTheme.type.symbol.copy(fontSize = 24.sp, lineHeight = 31.sp), valueColor)
    }
}

@Composable
private fun BySubject(subjects: List<SubjectFocus>) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Column(
        Modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(R.string.stats_by_subject),
            Modifier.semantics { heading() },
            color = colors.onSurface,
            style = type.support.copy(fontWeight = FontWeight.SemiBold),
        )
        if (subjects.isEmpty()) {
            Text(stringResource(R.string.stats_by_subject_empty), color = colors.onSurfaceVariant, style = type.data.copy(fontWeight = FontWeight.Normal))
        }
        // La barra llena es la siguiente hora entera: 9.2 h llega a 92 % de 10.
        val scale = ceil((subjects.firstOrNull()?.hours ?: 0.0)).coerceAtLeast(1.0)
        subjects.forEach { SubjectBar(it, (it.hours / scale).toFloat()) }
        if (subjects.any { it.subject == null }) {
            Text(
                stringResource(R.string.stats_no_subject_note),
                // La fila ya se anuncia como «Sin materia».
                Modifier.clearAndSetSemantics {},
                color = colors.onSurfaceVariant,
                style = type.label.copy(fontWeight = FontWeight.Normal),
            )
        }
    }
}

private val SubjectFocus.hours get() = focusMs / 3_600_000.0

@Composable
private fun SubjectBar(focus: SubjectFocus, fraction: Float) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val ink = focus.subject?.color?.ink ?: colors.onSurfaceVariant
    val hours = stringResource(R.string.home_hours, focus.hours)
    val spoken = stringResource(R.string.stats_day_detail, focus.subject?.name ?: stringResource(R.string.stats_no_subject), hours)
    val density = LocalDensity.current
    Row(
        Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Los anchos van en sp, para que quepan con cualquier letra.
        FittedText(
            focus.subject?.symbol ?: "—",
            type.symbol.copy(fontSize = 18.sp, lineHeight = 23.sp),
            ink,
            Modifier.width(with(density) { 28.sp.toDp() }),
        )
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(CircleShape)
                .background(colors.surfaceContainerHigh),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(ink, CircleShape),
            )
        }
        FittedText(
            hours,
            type.data.copy(textAlign = TextAlign.End),
            colors.onSurface,
            Modifier.width(with(density) { 44.sp.toDp() }),
        )
    }
}

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun StatsPreview() = StatsPreview(previewStats)

@Preview(widthDp = 412, heightDp = 785)
@Composable
private fun StatsEmptyPreview() = StatsPreview(MonthStats(emptyMap(), 0, 0, 0, 0, 17, emptyList()))

@Preview(widthDp = 412, heightDp = 1300, fontScale = 2f)
@Composable
private fun StatsLargeFontPreview() = StatsPreview(previewStats, LocalDate.of(2026, 12, 16))

@Composable
private fun StatsPreview(stats: MonthStats, selected: LocalDate? = null) = KairosTheme {
    StatsScreen(
        statsUiState(YearMonth.of(2026, 12), stats, firstMonth = YearMonth.of(2026, 11), LocalDate.of(2026, 12, 23), selected),
        {}, {},
    )
}

private val previewStats = MonthStats(
    days = listOf(1 to 4, 2 to 3, 3 to 5, 4 to 2, 7 to 4, 8 to 6, 9 to 5, 10 to 3, 14 to 4, 15 to 5, 16 to 8, 17 to 6, 18 to 2, 21 to 5, 22 to 4, 23 to 1)
        .associate { (day, sessions) -> LocalDate.of(2026, 12, day) to DayStats(sessions, sessions * 1_500_000L) },
    focusMs = 100_500_000,
    restMs = 29_700_000,
    sessions = 67,
    activeDays = 16,
    countedDays = 17,
    bySubject = listOf(
        Triple("IA", SubjectColor.VIOLET, 9.2),
        Triple("As", SubjectColor.GREEN, 8.8),
        Triple("Bd", SubjectColor.BLUE, 5.0),
        Triple("Ca", SubjectColor.AMBER, 3.3),
        Triple("Re", SubjectColor.TURQUOISE, 1.7),
    ).map { (symbol, color, hours) -> SubjectFocus(Subject(name = symbol, symbol = symbol, color = color), (hours * 3_600_000).toLong()) },
)
