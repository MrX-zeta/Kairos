package com.luis.kairos.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.data.today
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notes.NoteRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que Android puede tardar en empezar a subir. Antes de eso no se dice que falta internet. */
private const val START_MS = 2_000L

/** Cómo va el plan. */
enum class PlanStatus { UNCONNECTED, SENDING, WAITING, FAILED, READY }

data class ReadyUiState(
    /** Nula si se acaba de borrar. */
    val subject: Subject?,
    val plan: Note?,
    val notes: List<Note>,
    val notebook: SubjectNotebook?,
    val status: PlanStatus,
    val wifiOnly: Boolean,
    /** La que programó el repaso, si falta. */
    val reminder: PlannedSession?,
    val today: LocalDate,
)

/** [uploading] dice si algo se está subiendo o si apenas se le pidió a Android. */
internal fun planStatus(plan: Note?, account: GoogleState, uploading: Boolean): PlanStatus = when {
    account.status != GoogleStatus.CONNECTED -> PlanStatus.UNCONNECTED
    plan?.upload == UploadState.FAILED -> PlanStatus.FAILED
    plan?.upload == UploadState.WAITING || plan?.upload == UploadState.SENDING -> if (uploading) PlanStatus.SENDING else PlanStatus.WAITING
    else -> PlanStatus.READY
}

class ReadyViewModel(
    private val subjectId: Long,
    subjects: Flow<List<Subject>>,
    notes: NoteRepository,
    account: Flow<GoogleState>,
    uploading: Flow<Boolean>,
    reminder: Flow<PlannedSession?>,
    clock: Clock,
    private val onRetry: suspend (subjectId: Long) -> Unit,
) : ViewModel() {
    private val starting = flow {
        emit(true)
        delay(START_MS)
        emit(false)
    }

    /** Nulo mientras se lee. */
    val uiState: StateFlow<ReadyUiState?> = combine(
        combine(subjects, clock.today(), ::Pair),
        combine(notes.plan(subjectId), notes.notes(subjectId), notes.notebook(subjectId), ::Triple),
        account,
        combine(uploading, starting) { uploading, starting -> uploading || starting },
        reminder,
    ) { (subjects, today), (plan, notes, notebook), account, uploading, reminder ->
        ReadyUiState(
            subjects.find { it.id == subjectId },
            plan,
            notes,
            notebook,
            planStatus(plan, account, uploading),
            account.wifiOnly,
            reminder,
            today,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun retry() {
        viewModelScope.launch { onRetry(subjectId) }
    }
}
