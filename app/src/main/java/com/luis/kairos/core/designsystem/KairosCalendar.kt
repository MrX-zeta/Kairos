package com.luis.kairos.core.designsystem

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.AppStyle
import com.luis.kairos.core.data.textLocale
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

/** Un mes a la vez, de lunes a domingo. Solo se eligen los días de [days]. */
@Composable
fun KairosCalendar(
    selected: LocalDate?,
    onSelect: (LocalDate) -> Unit,
    days: ClosedRange<LocalDate>,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val locale = LocalResources.current.textLocale
    var month by rememberSaveable { mutableStateOf(YearMonth.from(selected ?: days.start)) }
    Column(
        modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surface)
            // Cada día mide 48 para tocarlo mejor; su marca, 40.
            .padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 10.dp),
    ) {
        KairosMonthHeader(month, YearMonth.from(days.start)..YearMonth.from(days.endInclusive), { month = it })
        Row(Modifier.padding(top = 6.dp, bottom = 4.dp)) {
            DayOfWeek.entries.forEach { day ->
                FittedText(
                    day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    type.label.copy(textAlign = TextAlign.Center),
                    colors.onSurfaceVariant,
                    Modifier
                        .weight(1f)
                        // Cada día ya se anuncia con su fecha completa.
                        .clearAndSetSemantics {},
                )
            }
        }
        AnimatedContent(
            month,
            transitionSpec = monthTransition { from, to -> to > from },
        ) { shown ->
            Column(Modifier.selectableGroup()) {
                shown.weeks().forEach { week ->
                    Row {
                        week.forEach { day ->
                            if (day == null) Spacer(Modifier.weight(1f)) else Day(day, day == selected, day in days) { onSelect(day) }
                        }
                    }
                }
            }
        }
    }
}

/** El mes entra por el lado hacia el que se avanza. Si cambian las semanas, el alto lo sigue. */
@Composable
internal fun <T> monthTransition(forward: (from: T, to: T) -> Boolean): AnimatedContentTransitionScope<T>.() -> ContentTransform {
    val shift = with(LocalDensity.current) { ViewShift.roundToPx() }
    return {
        KairosMotion.sideways(forward(initialState, targetState), shift, tween(KairosMotion.VIEW_ENTER, easing = KairosMotion.easeOut))
    }
}

/**
 * El mes con sus flechas para cambiarlo dentro de [months]. Si encabeza una tarjeta, [onBorder] es lo que hay hasta
 * su borde: en Terminal, el mes va sobre él.
 */
@Composable
fun KairosMonthHeader(
    month: YearMonth,
    months: ClosedRange<YearMonth>,
    onChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    onBorder: Dp? = null,
) {
    val colors = KairosTheme.colors
    val locale = LocalResources.current.textLocale
    val pattern = DateTimeFormatter.ofPattern(stringResource(R.string.calendar_month_pattern), locale)
    val live = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
    val name = pattern.format(month).replaceFirstChar { it.titlecase(locale) }
    val style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold)
    val above = onBorder != null && KairosTheme.style == AppStyle.TERMINAL && !KairosTheme.largeFont
    Box(modifier) {
        if (above) Text(name, live.padding(start = 12.dp).onBorder(onBorder, colors.surface), color = colors.onSurfaceVariant, style = style)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Arrow(R.drawable.ic_left, R.string.calendar_previous, enabled = month > months.start) { onChange(month.minusMonths(1)) }
            if (above) {
                Spacer(Modifier.weight(1f))
            } else {
                Text(name, live.weight(1f), color = colors.onSurface, textAlign = TextAlign.Center, style = style)
            }
            Arrow(R.drawable.ic_right, R.string.calendar_next, enabled = month < months.endInclusive) { onChange(month.plusMonths(1)) }
        }
    }
}

/** Semanas completas de lunes a domingo; nulo donde el día es de otro mes. */
internal fun YearMonth.weeks(): List<List<LocalDate?>> {
    val before = atDay(1).dayOfWeek.ordinal
    val cells = List(before) { null } + (1..lengthOfMonth()).map(::atDay)
    return (cells + List((7 - cells.size % 7) % 7) { null }).chunked(7)
}

@Composable
private fun Arrow(@DrawableRes icon: Int, @StringRes description: Int, enabled: Boolean, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .size(KairosTheme.spacing.minTouch)
            .clip(KairosTheme.shapes.circle)
            .clickable(null, ripple(color = colors.onSurface), enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            stringResource(description),
            Modifier.size(20.dp),
            tint = colors.onSurface.copy(alpha = if (enabled) 1f else 0.35f),
        )
    }
}

@Composable
private fun RowScope.Day(day: LocalDate, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    val locale = LocalResources.current.textLocale
    val fullDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(day)
    Box(
        Modifier
            .weight(1f)
            .height(KairosTheme.spacing.minTouch)
            .clip(KairosTheme.shapes.tab)
            .selectable(selected, null, ripple(color = colors.onSurface), enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = fullDate },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .panel(KairosTheme.shapes.tab, if (selected) colors.primary else Color.Transparent)
                .padding(2.dp),
            contentAlignment = Alignment.Center,
        ) {
            FittedText(
                "${day.dayOfMonth}",
                KairosTheme.type.support.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                when {
                    selected -> colors.onPrimary
                    enabled -> colors.onSurface
                    else -> colors.onSurfaceVariant.copy(alpha = 0.5f)
                },
                Modifier.clearAndSetSemantics {},
            )
        }
    }
}

@Preview(widthDp = 380)
@Composable
private fun KairosCalendarPreview() = KairosTheme {
    val today = LocalDate.of(2027, 1, 8)
    KairosCalendar(LocalDate.of(2027, 1, 20), {}, today..today.plusYears(1))
}
