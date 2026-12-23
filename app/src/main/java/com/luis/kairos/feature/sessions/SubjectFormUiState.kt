package com.luis.kairos.feature.sessions

import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.errors
import com.luis.kairos.core.data.suggestColor
import com.luis.kairos.core.data.suggestSymbol
import com.luis.kairos.core.data.tidy
import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalTime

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
    val start: LocalTime? = null,
    val end: LocalTime? = null,
) : Serializable

data class SubjectFormUiState(
    val form: SubjectForm,
    /** La materia como se guardaría. También es la vista previa. */
    val subject: Subject,
    /** La palabra que decidió el color, mientras nadie elija otro. */
    val keyword: String?,
    val errors: Set<InputError>,
    val missingStart: Boolean,
    val missingEnd: Boolean,
    /** Cada día conserva su propia hora, que el formulario no alcanza a mostrar. */
    val mixedHours: Boolean,
    val changed: Boolean,
    /** Ya se intentó guardar: antes de eso, un campo vacío no es un error. */
    val showErrors: Boolean = false,
    /** La pantalla lo atiende al avisar y cerrarse. */
    val result: SubjectFormResult? = null,
) {
    val isNew: Boolean get() = subject.id == 0L
    val isValid: Boolean get() = errors.isEmpty() && !missingStart && !missingEnd
}

enum class SubjectFormResult { SAVED, DELETED }

/** [edited] es nulo si no se ha tocado nada; [original], si la materia es nueva. */
internal fun subjectFormUiState(
    edited: SubjectForm?,
    original: Subject?,
    taken: Set<SubjectColor>,
): SubjectFormUiState {
    val untouched = original?.toForm() ?: SubjectForm()
    val form = edited ?: untouched
    val suggestion = suggestColor(form.name, taken)
    val times = form.classTimes(original?.classTimes.orEmpty(), keepHours = form.start == untouched.start && form.end == untouched.end)
    val subject = Subject(
        id = original?.id ?: 0,
        name = form.name,
        symbol = form.symbol ?: suggestSymbol(form.name),
        color = form.color ?: suggestion.color,
        teacher = form.teacher,
        classTimes = times,
    ).tidy()
    val withoutHour = form.days.any { day -> times.none { it.day == day } }
    return SubjectFormUiState(
        form = form,
        subject = subject,
        keyword = suggestion.keyword.takeIf { form.color == null },
        errors = subject.errors(),
        missingStart = withoutHour && form.start == null,
        missingEnd = withoutHour && form.end == null,
        mixedHours = times.isNotEmpty() && times.sharedHours() == null,
        changed = form != untouched,
    )
}

private fun Subject.toForm(): SubjectForm {
    val hours = classTimes.sharedHours()
    return SubjectForm(name, teacher.orEmpty(), symbol, color, classTimes.map { it.day }.toSet(), hours?.first, hours?.second)
}

/** Con [keepHours], cada día que ya tenía clases conserva las suyas; la hora escrita es para los nuevos. */
private fun SubjectForm.classTimes(original: List<ClassTime>, keepHours: Boolean): List<ClassTime> =
    days.sorted().flatMap { day ->
        val own = if (keepHours) original.filter { it.day == day } else emptyList()
        own.ifEmpty { if (start != null && end != null) listOf(ClassTime(day, start, end)) else emptyList() }
    }

/** La hora de todas las clases, o nulo si no hay o cambia de un día a otro. */
internal fun List<ClassTime>.sharedHours(): Pair<LocalTime, LocalTime>? = map { it.start to it.end }.distinct().singleOrNull()
