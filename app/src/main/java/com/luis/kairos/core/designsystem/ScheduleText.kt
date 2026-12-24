package com.luis.kairos.core.designsystem

import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.textLocale
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** «Lun y mié» */
@Composable
internal fun daysText(times: List<ClassTime>): String {
    val locale = LocalResources.current.textLocale
    val days = times.map { it.day }.distinct().map { it.shortName(locale) }
    return ListFormatter.getInstance(locale).format(days).replaceFirstChar { it.titlecase(locale) }
}

/** «jue 14 ene» */
@Composable
internal fun dateText(date: LocalDate): String =
    DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern_day_month), LocalResources.current.textLocale).format(date)

/** «Hoy, mié 23», «Mañana, jue 24» o «Vie 8 ene» */
@Composable
internal fun dayText(date: LocalDate, today: LocalDate): String {
    val locale = LocalResources.current.textLocale
    val near = when (date) {
        today -> R.string.session_today
        today.plusDays(1) -> R.string.session_tomorrow
        else -> null
    }
    if (near == null) return dateText(date).replaceFirstChar { it.titlecase(locale) }
    return stringResource(near, DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern_day), locale).format(date))
}

/** «7:00 a 9:00» */
@Composable
internal fun hoursText(start: LocalTime, end: LocalTime, now: Boolean = false): String {
    val time = rememberTimeFormat()
    return stringResource(if (now) R.string.sessions_hours_now else R.string.sessions_hours, time(start), time(end))
}

/** «Lun y mié, 7:00 a 9:00», o solo los días si cada uno tiene su hora. */
@Composable
internal fun weekText(times: List<ClassTime>): String {
    val (start, end) = times.map { it.start to it.end }.distinct().singleOrNull() ?: return daysText(times)
    return stringResource(R.string.sessions_days_hours, daysText(times), hoursText(start, end))
}
