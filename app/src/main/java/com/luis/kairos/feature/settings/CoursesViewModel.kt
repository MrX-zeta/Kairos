package com.luis.kairos.feature.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.classroom.ClassroomConnection
import com.luis.kairos.core.classroom.ClassroomResult
import com.luis.kairos.core.classroom.Course
import com.luis.kairos.core.data.SubjectRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CoursesViewModel(
    savedState: SavedStateHandle,
    private val connection: ClassroomConnection,
    private val repository: SubjectRepository,
    /** Busca exámenes en lo recién elegido, aunque se cierre la pantalla. */
    private val onSaved: () -> Unit,
) : ViewModel() {
    // HashMap y no Map: es lo que Android sabe guardar.
    private val choices = savedState.getMutableStateFlow("choices", HashMap<String, CourseChoice>())
    private val courses = MutableStateFlow<List<Course>?>(null)

    /** Cargando, falla o cierre: ocupan el lugar de la lista. */
    private val outcome = MutableStateFlow<CoursesUiState?>(CoursesUiState.Loading)
    private var busy = false

    val uiState: StateFlow<CoursesUiState> = combine(
        courses,
        // Una sola vez: al guardar, sus propios nombres contarían como ocupados mientras se cierra.
        repository.subjects.take(1),
        repository.courseLinks.take(1),
        choices,
        outcome,
    ) { courses, subjects, links, choices, outcome ->
        outcome ?: coursesUiState(courses.orEmpty(), subjects, links, choices)
    }.stateIn(viewModelScope, SharingStarted.Lazily, CoursesUiState.Loading)

    init {
        load()
    }

    fun load() {
        outcome.value = CoursesUiState.Loading
        viewModelScope.launch {
            outcome.value = when (val result = connection.courses()) {
                is ClassroomResult.Success -> null.also { courses.value = result.value }
                ClassroomResult.Offline -> CoursesUiState.Failed(offline = true)
                ClassroomResult.Unavailable -> CoursesUiState.Failed(offline = false)
                // La pantalla de atrás explica qué pasó con la cuenta.
                ClassroomResult.Unauthorized, ClassroomResult.Forbidden -> CoursesUiState.Closed(saved = false)
            }
        }
    }

    fun change(courseId: String, choice: CourseChoice) = choices.update { HashMap(it + (courseId to choice)) }

    fun save() {
        val state = uiState.value as? CoursesUiState.Ready ?: return
        if (busy || !state.changed || !state.isValid) return
        busy = true
        viewModelScope.launch {
            val chosen = state.items.filter { it.marked }.associate { it.course.id to it.subject }
            val saved = repository.importCourses(state.items.map { it.course.id }, chosen)
            if (saved) {
                outcome.value = CoursesUiState.Closed(saved = true)
                onSaved()
            } else {
                busy = false
            }
        }
    }
}
