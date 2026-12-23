package com.luis.kairos.core.data

import java.time.LocalDate
import java.time.LocalDateTime

/** Límites de SECURITY.md. Los repositorios los aplican siempre; las pantallas los usan para avisar antes. */
const val MAX_TEXT_LENGTH = 80
val SESSION_COUNT_RANGE = 1..12

enum class InputError {
    NAME_EMPTY,
    NAME_TOO_LONG,
    TEACHER_TOO_LONG,
    SYMBOL_INVALID,
    CLASS_TIME_ORDER,
    EXAM_DATE_OUT_OF_RANGE,
    SESSION_COUNT_OUT_OF_RANGE,
    SESSION_IN_THE_PAST,
}

sealed interface SaveResult {
    data class Saved(val id: Long) : SaveResult
    data class Invalid(val errors: Set<InputError>) : SaveResult
}

/** Sin espacios sobrantes, ni al borde ni en medio. */
fun String.tidy(): String = trim().replace(Regex("\\s+"), " ")

fun Subject.tidy(): Subject =
    copy(name = name.tidy(), symbol = symbol.trim(), teacher = teacher?.tidy()?.ifEmpty { null })

fun Subject.errors(): Set<InputError> = buildSet {
    if (name.isBlank()) add(InputError.NAME_EMPTY)
    if (name.length > MAX_TEXT_LENGTH) add(InputError.NAME_TOO_LONG)
    if ((teacher?.length ?: 0) > MAX_TEXT_LENGTH) add(InputError.TEACHER_TOO_LONG)
    if (symbol.length !in 1..2 || !symbol.all(Char::isLetter)) add(InputError.SYMBOL_INVALID)
    if (classTimes.any { it.end <= it.start }) add(InputError.CLASS_TIME_ORDER)
}

fun Exam.errors(today: LocalDate): Set<InputError> =
    if (date in today..today.plusYears(1)) emptySet() else setOf(InputError.EXAM_DATE_OUT_OF_RANGE)

fun PlannedSession.errors(now: LocalDateTime): Set<InputError> = buildSet {
    if (count !in SESSION_COUNT_RANGE) add(InputError.SESSION_COUNT_OUT_OF_RANGE)
    if (date.atTime(start) < now) add(InputError.SESSION_IN_THE_PAST)
}
