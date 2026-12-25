package com.luis.kairos.core.notebook

import android.content.res.Resources
import androidx.annotation.StringRes
import com.luis.kairos.R
import com.luis.kairos.core.data.textLocale
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor

/** Lo que se quiere repasar y cómo se llega. Sin [lastClass] es todo el parcial; [sessions] solo cuenta con [exam]. */
data class StudyPlan(
    val subject: String,
    val lastClass: LocalDate?,
    val exam: LocalDate?,
    val sessions: Int,
    val minutes: Int,
    val text: String,
)

/** «Mi plan · 24 de diciembre de 2026, 18:05». La hora distingue dos del mismo día. */
fun Resources.planName(at: LocalDateTime): String = getString(R.string.plan_name, format(R.string.plan_name_pattern, at))

/** Lo que lee Gemini, sin su título. Lo escrito va tal cual. */
fun Resources.planText(plan: StudyPlan): String {
    val scope = plan.lastClass?.let { getString(R.string.plan_scope_class, format(R.string.plan_date_pattern, it)) } ?: getString(R.string.plan_scope_all)
    val lines = listOfNotNull(
        R.string.plan_subject to plan.subject,
        R.string.plan_scope to scope,
        plan.exam?.let { R.string.plan_exam to format(R.string.plan_date_pattern, it) },
        plan.exam?.let { R.string.plan_time to getQuantityString(R.plurals.plan_sessions, plan.sessions, plan.sessions, plan.minutes) },
    )
    return listOf(
        lines.joinToString("\n") { (label, value) -> "- **${getString(label)}** $value" },
        "## ${getString(R.string.plan_heading)}",
        plan.text.ifBlank { getString(R.string.plan_empty) },
    ).joinToString("\n\n", postfix = "\n")
}

private fun Resources.format(@StringRes pattern: Int, date: TemporalAccessor): String = DateTimeFormatter.ofPattern(getString(pattern), textLocale).format(date)
