package com.luis.kairos.feature.settings

import com.luis.kairos.core.classroom.Course
import com.luis.kairos.core.classroom.cleanCourseName
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.isSameNameAs
import com.luis.kairos.core.data.newErrors
import com.luis.kairos.core.data.suggestColor
import com.luis.kairos.core.data.suggestSymbol
import com.luis.kairos.core.data.tidy
import java.io.Serializable

/** Lo que se cambió en un curso. Es `Serializable` para sobrevivir a que Android cierre el proceso. */
data class CourseChoice(
    val marked: Boolean,
    val name: String,
    /** 0 es una materia nueva. */
    val subjectId: Long,
) : Serializable

data class CourseItem(
    val course: Course,
    val marked: Boolean,
    /** El que se escribe, para una materia nueva. */
    val name: String,
    /** A dónde va, o a dónde iría si se marca. Con id 0, se crea. */
    val subject: Subject,
    /** Las que ya existen y no eligió otro curso. */
    val options: List<Subject>,
    val errors: Set<InputError> = emptySet(),
)

sealed interface CoursesUiState {
    data object Loading : CoursesUiState

    data class Failed(val offline: Boolean) : CoursesUiState

    data class Ready(val items: List<CourseItem>, val changed: Boolean) : CoursesUiState {
        val isValid: Boolean get() = items.all { it.errors.isEmpty() }
    }

    /** La pantalla lo atiende al cerrarse. */
    data class Closed(val saved: Boolean) : CoursesUiState
}

/** [links] son los cursos ya enlazados y [choices], lo que se cambió, por id del curso. */
internal fun coursesUiState(
    courses: List<Course>,
    saved: List<Subject>,
    links: Map<String, Long>,
    choices: Map<String, CourseChoice>,
): CoursesUiState.Ready {
    fun untouched(course: Course) = CourseChoice(course.id in links, cleanCourseName(course.name), links[course.id] ?: 0)
    val current = courses.map { it to (choices[it.id] ?: untouched(it)) }
    val used = current.filter { it.second.marked }.map { it.second.subjectId }.toSet()
    val colors = saved.map { it.color }.toMutableSet()

    val items = current.map { (course, choice) ->
        val wanted = if (choice.marked) {
            choice.subjectId
        } else {
            // Al marcarlo se propone la que ya tenía o la que se llama igual.
            links[course.id]?.takeIf { it !in used } ?: saved.find { it.id !in used && it.name.isSameNameAs(choice.name) }?.id
        }
        val subject = saved.find { it.id == wanted }
            ?: Subject(name = choice.name, symbol = suggestSymbol(choice.name), color = suggestColor(choice.name, colors).color).tidy()
        if (choice.marked) colors += subject.color
        CourseItem(course, choice.marked, choice.name, subject, saved.filter { it.id !in used || it.id == subject.id })
    }
    val new = items.filter { it.marked && it.subject.id == 0L }
    val errors = new.map { it.course.id }.zip(new.map { it.subject }.newErrors(saved)).toMap()
    return CoursesUiState.Ready(
        items.map { it.copy(errors = errors[it.course.id].orEmpty()) },
        // El nombre escrito no cuenta si el curso no crea una materia.
        changed = items.any { (it.marked != (it.course.id in links)) || (it.marked && it.subject.id != links[it.course.id]) },
    )
}
