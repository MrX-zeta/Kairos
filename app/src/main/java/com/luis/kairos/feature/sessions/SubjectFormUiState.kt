package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.error
import com.luis.kairos.core.data.errors
import com.luis.kairos.core.data.isNameTaken
import com.luis.kairos.core.data.overlaps
import com.luis.kairos.core.data.suggestColor
import com.luis.kairos.core.data.suggestSymbol
import com.luis.kairos.core.data.tidy
import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalTime

/** Una clase a medio llenar. */
data class ClassHours(val start: LocalTime? = null, val end: LocalTime? = null) : Serializable

/**
 * Lo que se escribe. [symbol] y [color] son nulos mientras sigan al sugerido.
 * Es `Serializable` para sobrevivir a que Android cierre el proceso.
 */
data class SubjectForm(
    val name: String = "",
    val teacher: String = "",
    val symbol: String? = null,
    val color: SubjectColor? = null,
    val days: Set<DayOfWeek> = emptySet(),
    /** También guarda las de un día que se quitó, por si se vuelve a elegir. */
    val hours: Map<DayOfWeek, List<ClassHours>> = emptyMap(),
) : Serializable {
    /** Las clases de un día elegido. Al principio, una vacía. */
    fun on(day: DayOfWeek): List<ClassHours> = hours[day] ?: listOf(ClassHours())

    fun with(day: DayOfWeek, classes: List<ClassHours>): SubjectForm = copy(hours = hours + (day to classes))

    fun toggle(day: DayOfWeek): SubjectForm = copy(days = if (day in days) days - day else days + day)
}

data class SubjectFormUiState(
    val form: SubjectForm,
    /** La materia como se guardaría. También es la vista previa. */
    val subject: Subject,
    /** La palabra que decidió el color, mientras nadie elija otro. */
    val keyword: String?,
    val errors: Set<InputError>,
    /** Lo que falla en cada clase, en el orden de [SubjectForm.on]. */
    val hourErrors: Map<DayOfWeek, List<InputError?>>,
    val changed: Boolean,
    /** Ya se intentó guardar: antes de eso, un campo vacío no es un error. */
    val showErrors: Boolean = false,
    /** La pantalla lo atiende al avisar y cerrarse. */
    val result: SubjectFormResult? = null,
) {
    val isNew: Boolean get() = subject.id == 0L
    val isValid: Boolean get() = errors.isEmpty() && firstHourError == null

    /** El primer día con un error y el lugar de su clase. */
    val firstHourError: Pair<DayOfWeek, Int>?
        get() = hourErrors.firstNotNullOfOrNull { (day, errors) ->
            errors.indexOfFirst { it != null }.takeIf { it >= 0 }?.let { day to it }
        }
}

enum class SubjectFormResult { SAVED, DELETED }

/** [edited] es nulo si no se ha tocado nada; [id], 0 si la materia es nueva. */
internal fun subjectFormUiState(edited: SubjectForm?, id: Long, saved: List<Subject>): SubjectFormUiState {
    val (own, others) = saved.partition { it.id == id }
    val untouched = own.singleOrNull()?.toForm() ?: SubjectForm()
    val form = edited ?: untouched
    val suggestion = suggestColor(form.name, others.map { it.color }.toSet())
    val days = form.days.sorted()
    val subject = Subject(
        id = own.singleOrNull()?.id ?: 0,
        name = form.name,
        symbol = form.symbol ?: suggestSymbol(form.name),
        color = form.color ?: suggestion.color,
        teacher = form.teacher,
        classTimes = days.flatMap { day -> form.on(day).mapNotNull { it.toClassTime(day) }.sortedBy { it.start } },
    ).tidy()
    return SubjectFormUiState(
        form = form,
        subject = subject,
        keyword = suggestion.keyword.takeIf { form.color == null },
        errors = if (subject.isNameTaken(saved)) subject.errors() + InputError.NAME_TAKEN else subject.errors(),
        hourErrors = days.associateWith { day -> hourErrors(form.on(day).map { it.toClassTime(day) }) },
        changed = form.visible() != untouched.visible(),
    )
}

private fun Subject.toForm() = SubjectForm(
    name,
    teacher.orEmpty(),
    symbol,
    color,
    classTimes.map { it.day }.toSet(),
    classTimes.groupBy({ it.day }, { ClassHours(it.start, it.end) }),
)

/** Sin las horas de los días que se quitaron, que no cuentan como cambio. */
private fun SubjectForm.visible() = copy(hours = days.associateWith(::on))

private fun ClassHours.toClassTime(day: DayOfWeek): ClassTime? =
    if (start != null && end != null) ClassTime(day, start, end) else null

/** El cruce se avisa en la segunda, que es la que se agregó. */
private fun hourErrors(classes: List<ClassTime?>): List<InputError?> = classes.mapIndexed { index, own ->
    when {
        own == null -> InputError.CLASS_TIME_MISSING
        own.error() != null -> own.error()
        classes.take(index).any { it != null && it.overlaps(own) } -> InputError.CLASS_OVERLAP
        else -> null
    }
}
