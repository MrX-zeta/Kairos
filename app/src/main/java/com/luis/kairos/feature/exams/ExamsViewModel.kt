package com.luis.kairos.feature.exams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.PreviousExam
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.reminders.Reminder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Un examen que se acaba de quitar de la lista y todavía se puede recuperar. */
data class RemovedExam(val exam: Exam, val archived: Boolean)

/** Uno de Classroom que se acaba de agregar y todavía se puede deshacer. */
data class AddedExam(val examId: Long, val suggestion: ExamSuggestion)

/** Un examen de la lista y cuántos avisos le quedan, contando los interruptores de Ajustes. */
data class ExamItem(val upcoming: UpcomingExam, val reminders: Int)

/** Vive con la navegación y no con la pestaña: «Deshacer» sigue ahí al cambiar de pantalla. */
class ExamsViewModel(
    private val repository: ExamRepository,
    reminders: Flow<List<Reminder>>,
    private val suggestionRepository: ExamSuggestionRepository,
) : ViewModel() {
    /** Nulo mientras se leen. */
    val exams: StateFlow<List<ExamItem>?> =
        combine(repository.upcoming(), reminders) { exams, reminders ->
            exams.map { upcoming -> ExamItem(upcoming, reminders.count { it is Reminder.OfExam && it.exam.id == upcoming.exam.id }) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Los archivados y los que ya pasaron. Nulo mientras se leen. */
    val previous: StateFlow<List<PreviousExam>?> =
        repository.previous().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Los que encontró Classroom y faltan de decidir. Nulo mientras se leen. */
    val suggestions: StateFlow<List<ExamSuggestion>?> =
        suggestionRepository.pending.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _removed = MutableStateFlow<RemovedExam?>(null)
    val removed: StateFlow<RemovedExam?> = _removed.asStateFlow()

    private val _added = MutableStateFlow<AddedExam?>(null)
    val added: StateFlow<AddedExam?> = _added.asStateFlow()
    private var adding = false

    /** Con sus dos avisos. */
    fun add(suggestion: ExamSuggestion) {
        // Dos toques seguidos no lo agregan dos veces.
        if (adding) return
        adding = true
        viewModelScope.launch {
            val result = repository.save(Exam(subject = suggestion.subject, date = suggestion.date))
            if (result is SaveResult.Saved) {
                suggestionRepository.accept(suggestion)
                forget()
                _added.value = AddedExam(result.id, suggestion)
            }
            adding = false
        }
    }

    /** No vuelve a proponerse. */
    fun dismiss(suggestion: ExamSuggestion) {
        viewModelScope.launch { suggestionRepository.dismiss(suggestion) }
    }

    fun archive(exam: Exam) {
        viewModelScope.launch {
            repository.setArchived(exam.id, true)
            forget()
            _removed.value = RemovedExam(exam, archived = true)
        }
    }

    fun delete(exam: Exam) {
        viewModelScope.launch {
            repository.delete(exam.id)
            forget()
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
        _added.value?.let { (examId, suggestion) ->
            forget()
            viewModelScope.launch {
                repository.delete(examId)
                suggestionRepository.restore(suggestion)
            }
            return
        }
        val (exam, archived) = _removed.value ?: return
        forget()
        viewModelScope.launch {
            if (archived) repository.setArchived(exam.id, false) else repository.save(exam)
        }
    }

    fun forget() {
        _removed.value = null
        _added.value = null
    }
}
