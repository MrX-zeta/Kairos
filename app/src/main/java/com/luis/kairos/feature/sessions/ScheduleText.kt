package com.luis.kairos.feature.sessions

import android.icu.text.ListFormatter
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.designsystem.rememberTimeFormat
import com.luis.kairos.core.designsystem.shortName
import java.time.LocalTime

/** «Lun y mié» */
@Composable
internal fun daysText(times: List<ClassTime>): String {
    val locale = LocalConfiguration.current.locales[0]
    val days = times.map { it.day }.distinct().map { it.shortName(locale) }
    return ListFormatter.getInstance(locale).format(days).replaceFirstChar { it.titlecase(locale) }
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
    val (start, end) = times.sharedHours() ?: return daysText(times)
    return stringResource(R.string.sessions_days_hours, daysText(times), hoursText(start, end))
}
