package com.luis.kairos.core.designsystem

import android.icu.text.ListFormatter
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.shortDate
import com.luis.kairos.core.data.textLocale
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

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

/** «lunes y miércoles, de 9:00 a 11:00». Si cambia la hora, «lunes, de 9:00 a 11:00 y miércoles, de 10:00 a 12:00». */
@Composable
internal fun fullWeekText(times: List<ClassTime>): String {
    val locale = LocalResources.current.textLocale
    val list = ListFormatter.getInstance(locale)
    val time = rememberTimeFormat()
    val groups = times.groupBy({ it.start to it.end }, { it.day.getDisplayName(TextStyle.FULL, locale) })
    return list.format(groups.map { (hours, days) -> stringResource(R.string.subject_clash_when, list.format(days.distinct()), time(hours.first), time(hours.second)) })
}

/** «Lun y mié, 7:00 a 9:00», o solo los días si cada uno tiene su hora. */
@Composable
internal fun weekText(times: List<ClassTime>): String {
    val (start, end) = times.map { it.start to it.end }.distinct().singleOrNull() ?: return daysText(times)
    return stringResource(R.string.sessions_days_hours, daysText(times), hoursText(start, end))
}

/** «Martes 29 dic, 9:00», o solo el día si no tiene hora. */
@Composable
internal fun examDate(exam: Exam): String {
    val day = LocalResources.current.shortDate(exam.date)
    val start = exam.start ?: return day
    return stringResource(R.string.exam_date_time, day, rememberTimeFormat()(start))
}

/** «6 días» para un examen. El de hoy no lleva número. */
@Composable
internal fun ExamDays(days: Int, number: Color, label: Color, modifier: Modifier = Modifier) {
    Column(
        // En sp, para que tres cifras quepan con cualquier letra.
        modifier.width(with(LocalDensity.current) { 50.sp.toDp() }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FittedText(
            if (days == 0) stringResource(R.string.exam_today) else "$days",
            KairosTheme.type.symbol(30.sp, 34.sp),
            number,
        )
        if (days > 0) FittedText(pluralStringResource(R.plurals.exam_days, days), KairosTheme.type.label, label)
    }
}
