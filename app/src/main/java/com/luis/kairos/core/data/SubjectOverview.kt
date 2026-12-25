package com.luis.kairos.core.data

/** En Inicio el color es prioridad, no materia. */
enum class ExamPriority { HIGH, MEDIUM, NORMAL }

/** Una materia en Inicio: lo estudiado y los días que faltan para su próximo examen. */
data class SubjectOverview(
    val subject: Subject,
    /** Concentraciones completas. */
    val sessions: Int,
    /** Tiempo de concentración, aunque la fase se haya saltado. */
    val focusMs: Long,
    /** `null` si no tiene un examen próximo; 0 es hoy. */
    val examInDays: Int?,
) {
    val priority: ExamPriority get() = examPriority(examInDays)
}

fun examPriority(daysLeft: Int?): ExamPriority = when (daysLeft) {
    null -> ExamPriority.NORMAL
    in 0..7 -> ExamPriority.HIGH
    in 8..21 -> ExamPriority.MEDIUM
    else -> ExamPriority.NORMAL
}
