package com.luis.kairos.core.data

import java.text.Normalizer
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime

/** Límites de SECURITY.md. Los repositorios los aplican siempre; las pantallas los usan para avisar antes. */
const val MAX_TEXT_LENGTH = 80

/** Lo que se escribe para repasar o preparar un examen. */
const val MAX_DRAFT_LENGTH = 4_000
val SESSION_COUNT_RANGE = 1..12
const val MAX_CLASSES_PER_DAY = 2
private val MAX_CLASS_LENGTH = Duration.ofHours(5)

enum class InputError {
    NAME_EMPTY,
    NAME_TOO_LONG,
    NAME_TAKEN,
    TEACHER_TOO_LONG,
    SYMBOL_INVALID,
    /** Solo del formulario: una clase sin sus dos horas no llega al repositorio. */
    CLASS_TIME_MISSING,
    CLASS_TIME_ORDER,
    CLASS_TOO_LONG,
    CLASS_OVERLAP,
    /** Con una clase de otra materia. */
    SUBJECT_OVERLAP,
    TOO_MANY_CLASSES,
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

// Letra por letra: así las posiciones del texto sin acentos son las mismas que las del original.
internal fun String.folded(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
    .map(Char::lowercaseChar)
    // La «ñ» es otra letra, no una «n» con acento.
    .map { if (it == 'ñ') it else Normalizer.normalize(it.toString(), Normalizer.Form.NFD).first() }
    .joinToString("")

/** El mismo nombre, sin distinguir acentos, mayúsculas ni espacios. */
internal fun String.isSameNameAs(other: String): Boolean =
    filterNot(Char::isWhitespace).folded() == other.filterNot(Char::isWhitespace).folded()

/** [saved] son todas las guardadas. Sin cambiar el nombre no hay choque, ni con una repetida de antes. */
fun Subject.isNameTaken(saved: List<Subject>): Boolean {
    val (own, others) = saved.partition { it.id == id }
    return own.none { it.name.isSameNameAs(name) } && others.any { it.name.isSameNameAs(name) }
}

/**
 * Las materias con las que se cruza, y en cuáles de sus clases. Sin cambiar las horas no hay cruce, ni con uno
 * guardado antes de la 1.1.0: si no, esa materia ya no se podría editar.
 */
fun Subject.clashes(saved: List<Subject>): Map<Subject, List<ClassTime>> {
    val (own, others) = saved.partition { it.id == id }
    if (own.any { it.classTimes.toSet() == classTimes.toSet() }) return emptyMap()
    return others
        .associateWith { other -> other.classTimes.filter { theirs -> classTimes.any { it.day == theirs.day && it.overlaps(theirs) } } }
        .filterValues { it.isNotEmpty() }
}

/** Todo lo que impide guardarla junto a las [saved]. */
fun Subject.errors(saved: List<Subject>): Set<InputError> = buildSet {
    addAll(errors())
    if (isNameTaken(saved)) add(InputError.NAME_TAKEN)
    if (clashes(saved).isNotEmpty()) add(InputError.SUBJECT_OVERLAP)
}

/** Los errores de cada materia nueva de la lista. Tampoco se repiten entre ellas: el choque se avisa en la segunda. */
fun List<Subject>.newErrors(saved: List<Subject>): List<Set<InputError>> = mapIndexed { index, subject ->
    val taken = (saved + take(index)).any { it.name.isSameNameAs(subject.name) }
    if (taken) subject.errors() + InputError.NAME_TAKEN else subject.errors()
}

fun Subject.tidy(): Subject =
    copy(name = name.tidy(), symbol = symbol.trim(), teacher = teacher?.tidy()?.ifEmpty { null })

fun Subject.errors(): Set<InputError> = buildSet {
    if (name.isBlank()) add(InputError.NAME_EMPTY)
    if (name.length > MAX_TEXT_LENGTH) add(InputError.NAME_TOO_LONG)
    if ((teacher?.length ?: 0) > MAX_TEXT_LENGTH) add(InputError.TEACHER_TOO_LONG)
    if (symbol.length !in 1..2 || !symbol.all(Char::isLetter)) add(InputError.SYMBOL_INVALID)
    addAll(classTimes.mapNotNull(ClassTime::error))
    classTimes.groupBy { it.day }.values.forEach { day ->
        if (day.size > MAX_CLASSES_PER_DAY) add(InputError.TOO_MANY_CLASSES)
        if (day.sortedBy { it.start }.zipWithNext().any { (first, second) -> first.overlaps(second) }) add(InputError.CLASS_OVERLAP)
    }
}

fun ClassTime.error(): InputError? = when {
    end <= start -> InputError.CLASS_TIME_ORDER
    Duration.between(start, end) > MAX_CLASS_LENGTH -> InputError.CLASS_TOO_LONG
    else -> null
}

/** Dos del mismo día. Una que empieza cuando termina la otra no se cruza. */
fun ClassTime.overlaps(other: ClassTime): Boolean = start < other.end && other.start < end

fun Exam.errors(today: LocalDate): Set<InputError> =
    if (date in today..today.plusYears(1)) emptySet() else setOf(InputError.EXAM_DATE_OUT_OF_RANGE)

fun PlannedSession.errors(now: LocalDateTime): Set<InputError> = buildSet {
    if (count !in SESSION_COUNT_RANGE) add(InputError.SESSION_COUNT_OUT_OF_RANGE)
    if (date.atTime(start) < now) add(InputError.SESSION_IN_THE_PAST)
}
