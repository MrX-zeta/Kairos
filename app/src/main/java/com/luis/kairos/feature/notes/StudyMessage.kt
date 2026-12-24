package com.luis.kairos.feature.notes

import android.content.res.Resources
import com.luis.kairos.R
import com.luis.kairos.core.data.fullDate
import java.time.LocalDate

/** Lo que se pega en el chat para repasar una clase. Lo escrito va tal cual. */
internal fun Resources.reviewMessage(date: LocalDate, text: String): String = listOfNotNull(
    getString(R.string.review_message, fullDate(date), getString(R.string.notebook_how_to_review)),
    if (text.isBlank()) null else getString(R.string.review_message_text, text),
).joinToString("\n\n")

/** Lo que se pega en el chat para preparar un examen. Sin [date], solo la dice el texto, si acaso. */
internal fun Resources.examMessage(subject: String, date: LocalDate?, sessions: Int, minutes: Int, text: String): String = listOf(
    listOfNotNull(
        getString(R.string.prepare_message, subject, getString(R.string.notebook_how_to_prepare)),
        date?.let { getString(R.string.prepare_message_date, fullDate(it)) },
        getQuantityString(R.plurals.prepare_message_sessions, sessions, sessions, minutes),
    ).joinToString(" "),
    if (text.isBlank()) getString(R.string.prepare_message_zero) else getString(R.string.prepare_message_text, text),
).joinToString("\n\n")
