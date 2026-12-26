package com.luis.kairos.feature.stats

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.DayStats
import com.luis.kairos.core.data.textLocale
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.HeatLevels
import com.luis.kairos.core.designsystem.KairosMonthHeader
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.daySelector
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.heatColor
import com.luis.kairos.core.designsystem.heatDay
import com.luis.kairos.core.designsystem.heatFuture
import com.luis.kairos.core.designsystem.monthTransition
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.shortName
import com.luis.kairos.core.designsystem.titleRoom
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val MaxDay = DpSize(48.dp, 42.dp)
private val Gap = 6.dp

/** Las columnas de casi todos los meses. */
private const val USUAL_WEEKS = 5

@Composable
internal fun HeatMap(
    state: StatsUiState,
    onMonth: (YearMonth) -> Unit,
    onDay: (LocalDate) -> Unit,
    lit: Boolean,
    onLit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val elapsed = remember { Animatable(if (lit) KairosMotion.HEAT_ENTER.toFloat() else 0f) }
    LaunchedEffect(Unit) {
        onLit()
        elapsed.animateTo(KairosMotion.HEAT_ENTER.toFloat(), tween(KairosMotion.HEAT_ENTER, easing = LinearEasing))
    }
    Column(
        modifier
            .fillMaxWidth()
            .titleRoom()
            .elevated(KairosTheme.shapes.heatMap, KairosTheme.colors.surface)
            .padding(top = 4.dp, bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Las flechas miden 48 para tocarlas; su ícono queda alineado con lo demás.
        KairosMonthHeader(state.month, state.months, onMonth, Modifier.padding(horizontal = 2.dp), onBorder = 4.dp)
        AnimatedContent(
            state,
            Modifier.padding(horizontal = 16.dp),
            transitionSpec = monthTransition { from, to -> to.month > from.month },
            contentKey = { it.month },
        ) { Weeks(it, elapsed::value, onDay) }
        Foot(state, Modifier.padding(horizontal = 16.dp))
    }
}

/** Celdas de hasta [MaxDay]; el ancho que sobra se reparte entre las columnas. [elapsedMs] es lo que lleva la entrada. */
@Composable
private fun Weeks(state: StatsUiState, elapsedMs: () -> Float, onDay: (LocalDate) -> Unit) = BoxWithConstraints {
    val locale = LocalResources.current.textLocale
    val withMonth = DateTimeFormatter.ofPattern(stringResource(R.string.stats_week_pattern), locale)
    // Mide 30 y crece igual que su letra de 13 sp.
    val names = with(LocalDensity.current) { 13.sp.toDp() } * (30 / 13f)
    val room = maxWidth - names
    fun width(weeks: Int) = minOf(MaxDay.width, (room - Gap * weeks) / weeks)
    val width = width(state.weeks.size)
    // Con seis columnas no baja más: con la separación, tocar un día mide lo mismo que con cinco.
    val cell = DpSize(width, maxOf(width * (MaxDay.height / MaxDay.width), width(USUAL_WEEKS) - Gap))
    // Las columnas se reparten el ancho que sobra.
    val step = room / state.weeks.size
    val chosen = state.weeks.indices.firstNotNullOfOrNull { week ->
        val row = state.weeks[week].days.indexOfFirst { it != null && it.date == state.selected }
        if (row < 0) null else DpOffset(names + step * (week + 1) - cell.width, (cell.height + Gap) * row)
    }
    Row(Modifier.fillMaxWidth().daySelector(chosen, cell), horizontalArrangement = Arrangement.SpaceBetween) {
        Column(
            // Cada celda ya se anuncia con su fecha.
            Modifier
                .width(names)
                .clearAndSetSemantics {},
            verticalArrangement = Arrangement.spacedBy(Gap),
        ) {
            DayOfWeek.entries.forEach { day ->
                Box(Modifier.height(cell.height), contentAlignment = Alignment.CenterStart) {
                    Label(day.shortName(locale).replaceFirstChar { it.titlecase(locale) })
                }
            }
        }
        state.weeks.forEachIndexed { index, week ->
            Column(
                Modifier.width(cell.width),
                verticalArrangement = Arrangement.spacedBy(Gap),
            ) {
                week.days.forEachIndexed { row, day ->
                    if (day == null) {
                        Spacer(Modifier.size(cell))
                    } else {
                        // En diagonal, desde arriba a la izquierda.
                        val order = (index + row) / (state.weeks.lastIndex + week.days.lastIndex).toFloat()
                        Day(day, state, cell, { heatLight(order, elapsedMs()) }) { onDay(day.date) }
                    }
                }
                Label(
                    if (week.showMonth) withMonth.format(week.monday) else "${week.monday.dayOfMonth}",
                    Modifier
                        .fillMaxWidth()
                        .clearAndSetSemantics {},
                )
            }
        }
    }
}

@Composable
private fun Label(text: String, modifier: Modifier = Modifier) =
    FittedText(text, KairosTheme.type.label.copy(textAlign = TextAlign.Center), KairosTheme.colors.onSurfaceVariant, modifier)

@Composable
private fun Day(day: HeatDay, state: StatsUiState, cell: DpSize, light: () -> Float, onClick: () -> Unit) {
    val size = Modifier.size(cell)
    if (day.date > state.today) {
        Spacer(size.heatFuture())
        return
    }
    val selected = day.date == state.selected
    val locale = LocalResources.current.textLocale
    val spoken = stringResource(
        R.string.stats_day_detail,
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(day.date),
        dayText(day.stats),
    )
    Spacer(
        size
            .heatDay(day.level, day.date.dayOfYear, light, selected, day.date == state.today)
            .selectable(selected, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = spoken },
    )
}

/** Qué tan encendida va una celda. [order] va de 0, la primera, a 1, la última. */
internal fun heatLight(order: Float, elapsedMs: Float): Float {
    val start = order * (KairosMotion.HEAT_ENTER - KairosMotion.MARK_FADE)
    return KairosMotion.easeOut.transform(((elapsedMs - start) / KairosMotion.MARK_FADE).coerceIn(0f, 1f))
}

/** Con un día elegido, su detalle ocupa el lugar de la leyenda. */
@Composable
private fun Foot(state: StatsUiState, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val style = KairosTheme.type.data
    FlowRow(
        modifier
            .fillMaxWidth()
            .heightIn(min = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        if (state.selected == null) {
            Text(stringResource(R.string.stats_hint), color = colors.onSurfaceVariant, style = style.copy(fontWeight = FontWeight.Normal))
            Legend()
        } else {
            val locale = LocalResources.current.textLocale
            val day = DateTimeFormatter.ofPattern(stringResource(R.string.stats_day_pattern), locale).format(state.selected)
            Text(
                day.replaceFirstChar { it.titlecase(locale) },
                color = colors.onSurface,
                style = style.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(dayText(state.stats.days[state.selected]), color = colors.primaryText, style = style)
        }
    }
}

@Composable
private fun Legend() {
    val colors = KairosTheme.colors
    val style = KairosTheme.type.label.copy(fontWeight = FontWeight.Normal)
    Row(
        // Cada día ya dice sus sesiones: la escala de color solo sirve a la vista.
        Modifier.clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.stats_less), color = colors.onSurfaceVariant, style = style)
        HeatLevels.forEach { level ->
            Spacer(
                Modifier
                    .size(12.dp)
                    .clip(KairosTheme.shapes.heatLegend)
                    .background(heatColor(level)),
            )
        }
        Text(stringResource(R.string.stats_more), color = colors.onSurfaceVariant, style = style)
    }
}

/** «8 sesiones, 3 h 20 min» */
@Composable
private fun dayText(stats: DayStats?): String {
    if (stats == null) return stringResource(R.string.stats_day_empty)
    val sessions = pluralStringResource(R.plurals.session_count, stats.sessions, stats.sessions)
    return stringResource(R.string.stats_day_detail, sessions, durationText(stats.focusMs))
}

/** «3 h 20 min», «3 h» o «45 min» */
@Composable
internal fun durationText(ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return when {
        minutes < 60 -> stringResource(R.string.duration_minutes, minutes)
        minutes % 60 == 0 -> stringResource(R.string.duration_hours, minutes / 60)
        else -> stringResource(R.string.duration_hours_minutes, minutes / 60, minutes % 60)
    }
}
