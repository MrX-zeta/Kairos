package com.luis.kairos.feature.exams

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.PreviousExam
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.reminders.Reminder
import java.time.LocalDate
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

/** Uno que se acaba de agregar, desde Classroom o desde un texto, y todavía se puede deshacer. Con [previous], solo cambió de fecha. */
data class AddedExam(val examId: Long, val subject: Subject, val suggestion: ExamSuggestion? = null, val previous: Exam? = null)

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
    fun add(suggestion: ExamSuggestion) = add(Exam(subject = suggestion.subject, date = suggestion.date), suggestion)

    /** La fecha que dice un texto: un examen nuevo, con sus dos avisos, u otra fecha para [previous]. */
    fun schedule(subject: Subject, date: LocalDate, previous: Exam?) =
        add(previous?.copy(date = date) ?: Exam(subject = subject, date = date), previous = previous)

    private fun add(exam: Exam, suggestion: ExamSuggestion? = null, previous: Exam? = null) {
        // Dos toques seguidos no lo agregan dos veces.
        if (adding) return
        adding = true
        viewModelScope.launch {
            val result = repository.save(exam)
            if (result is SaveResult.Saved) {
                suggestion?.let { suggestionRepository.accept(it) }
                forget()
                _added.value = AddedExam(result.id, exam.subject, suggestion, previous)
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
        _added.value?.let { added ->
            forget()
            viewModelScope.launch {
                if (added.previous != null) repository.save(added.previous) else repository.undoAdd(added.examId)
                added.suggestion?.let { suggestionRepository.restore(it) }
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
