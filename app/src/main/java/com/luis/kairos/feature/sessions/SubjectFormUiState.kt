package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.clashes
import com.luis.kairos.core.data.error
import com.luis.kairos.core.data.errors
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
    /** Las materias con las que se cruza, y en cuáles de sus clases. */
    val clashes: Map<Subject, List<ClassTime>>,
    /** Las clases de todas las materias, con las de este formulario. */
    val week: List<ClassTime>,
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

    /** Todo lo demás está bien y solo falta cambiar la hora. */
    val onlyClashes: Boolean
        get() = errors == setOf(InputError.SUBJECT_OVERLAP) && hourErrors.values.flatten().all { it == null || it == InputError.SUBJECT_OVERLAP }

    /** Con quién se cruza la clase [index] de [day]. */
    fun clashesOf(day: DayOfWeek, index: Int): List<String> {
        val own = form.on(day)[index].toClassTime(day) ?: return emptyList()
        return clashes.filterValues { own.clashesWith(it) }.keys.map { it.name }
    }

    /**
     * Dónde abre el reloj de «Empieza»: donde termina la última clase del día o, si no hay, en la hora de entrada
     * más común de la semana.
     */
    fun startOn(day: DayOfWeek): LocalTime {
        val days = week.groupBy { it.day }
        days[day]?.let { classes -> return classes.maxOf { it.end } }
        val entries = days.values.map { classes -> classes.minOf { it.start } }
        // Si hay empate, la más temprana.
        return entries.sorted().groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: LocalTime.of(7, 0)
    }
}

/** Una hora después, sin pasar al día siguiente. */
internal fun LocalTime.oneHourLater(): LocalTime = plusHours(1).takeIf { it > this } ?: LocalTime.of(23, 59)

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
    val clashes = subject.clashes(saved)
    return SubjectFormUiState(
        form = form,
        subject = subject,
        keyword = suggestion.keyword.takeIf { form.color == null },
        errors = subject.errors(saved),
        hourErrors = days.associateWith { day -> hourErrors(form.on(day).map { it.toClassTime(day) }, clashes.values.flatten()) },
        clashes = clashes,
        week = others.flatMap { it.classTimes } + subject.classTimes,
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

private fun ClassTime.clashesWith(others: List<ClassTime>) = others.any { it.day == day && it.overlaps(this) }

/** El cruce entre las dos del día se avisa en la segunda, que es la que se agregó. [others] son las de otras materias con las que hay cruce. */
private fun hourErrors(classes: List<ClassTime?>, others: List<ClassTime>): List<InputError?> = classes.mapIndexed { index, own ->
    when {
        own == null -> InputError.CLASS_TIME_MISSING
        own.error() != null -> own.error()
        classes.take(index).any { it != null && it.overlaps(own) } -> InputError.CLASS_OVERLAP
        own.clashesWith(others) -> InputError.SUBJECT_OVERLAP
        else -> null
    }
}
