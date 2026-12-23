package com.luis.kairos.feature.exams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.PreviousExam
import com.luis.kairos.core.data.UpcomingExam
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Un examen que se acaba de quitar de la lista y todavía se puede recuperar. */
data class RemovedExam(val exam: Exam, val archived: Boolean)

/** Vive con la navegación y no con la pestaña: «Deshacer» sigue ahí al cambiar de pantalla. */
class ExamsViewModel(private val repository: ExamRepository) : ViewModel() {
    /** Nulo mientras se leen. */
    val exams: StateFlow<List<UpcomingExam>?> =
        repository.upcoming().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Los archivados y los que ya pasaron. Nulo mientras se leen. */
    val previous: StateFlow<List<PreviousExam>?> =
        repository.previous().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _removed = MutableStateFlow<RemovedExam?>(null)
    val removed: StateFlow<RemovedExam?> = _removed.asStateFlow()

    fun archive(exam: Exam) {
        viewModelScope.launch {
            repository.setArchived(exam.id, true)
            _removed.value = RemovedExam(exam, archived = true)
        }
    }

    fun delete(exam: Exam) {
        viewModelScope.launch {
            repository.delete(exam.id)
            _removed.value = RemovedExam(exam, archived = false)
        }
    }

    fun recover(exam: Exam) {
        viewModelScope.launch { repository.setArchived(exam.id, false) }
    }

    /** Sin «Deshacer»: uno que ya pasó no se puede volver a guardar. */
    fun deletePrevious(exam: Exam) {
        viewModelScope.launch { repository.delete(exam.id) }
    }

    fun undo() {
        val (exam, archived) = _removed.value ?: return
        forget()
        viewModelScope.launch {
            if (archived) repository.setArchived(exam.id, false) else repository.save(exam)
        }
    }

    fun forget() {
        _removed.value = null
    }
}
