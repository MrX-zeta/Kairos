package com.luis.kairos.feature.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.DraftRepository
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.data.today
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notes.NoteRepository
import com.luis.kairos.core.timer.TimerEngine
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que se espera al dejar de escribir para guardar y para buscar una fecha. */
internal const val WRITING_PAUSE_MS = 500L

data class ReviewUiState(
    val subject: Subject,
    /** La clase que se repasa. */
    val date: LocalDate,
    val today: LocalDate,
    val photos: List<Note>,
    /** Los apuntes de esa clase que van en camino al cuaderno. */
    val pending: Int,
    val notebook: SubjectNotebook?,
)

class ReviewViewModel(
    private val subjectId: Long,
    subjects: Flow<List<Subject>>,
    notes: NoteRepository,
    private val drafts: DraftRepository,
    private val timer: TimerEngine,
    account: Flow<GoogleState>,
    clock: Clock,
    /** Para guardar lo último al salir. */
    private val scope: CoroutineScope,
) : ViewModel() {
    /** Estado de Compose y no un flujo: el campo lo necesita al momento para no perder letras al escribir rápido. */
    var text by mutableStateOf("")
        private set

    // Se elige una vez: si cambiara con una foto o a medianoche, lo escrito quedaría en otra clase.
    private val date = MutableStateFlow<LocalDate?>(null)

    /** Nulo mientras se lee. */
    val uiState: StateFlow<ReviewUiState?> = combine(
        subjects.mapNotNull { all -> all.find { it.id == subjectId } },
        combine(date.filterNotNull(), clock.today(), ::Pair),
        notes.notes(subjectId),
        notes.notebook(subjectId),
        account,
    ) { subject, (date, today), notes, notebook, account ->
        val ofClass = notes.filter { it.kind == NoteKind.CLASS && it.date == date }
        ReviewUiState(subject, date, today, ofClass.filter { it.type == NoteType.PHOTO }, ofClass.onTheWay(account), notebook)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            val subject = subjects.mapNotNull { all -> all.find { it.id == subjectId } }.first()
            val day = reviewDate(subject, notes.notes(subjectId).first(), LocalDateTime.now(clock))
            text = drafts.ofClass(subjectId, day)
            date.value = day
            snapshotFlow { text }.collectLatest {
                delay(WRITING_PAUSE_MS)
                drafts.saveOfClass(subjectId, day, it)
            }
        }
    }

    fun write(new: String) {
        text = new
    }

    /** Con los tiempos de Ajustes. Lo que ya corre no se reinicia. */
    suspend fun startFocus() = timer.startFocus(subjectId)

    override fun onCleared() {
        val day = date.value ?: return
        scope.launch { drafts.saveOfClass(subjectId, day, text) }
    }
}

/** La clase más reciente: la del horario o la de los apuntes más nuevos. Sin ninguna, hoy. */
internal fun reviewDate(subject: Subject, notes: List<Note>, now: LocalDateTime): LocalDate {
    val today = now.toLocalDate()
    val dates = notes.filter { it.kind == NoteKind.CLASS && it.date <= today }.map { it.date }
    return (dates + listOfNotNull(listOf(subject).lastClass(now)?.second)).maxOrNull() ?: today
}

/** Los que faltan por llegar al cuaderno. Sin cuenta no va ninguno. */
internal fun List<Note>.onTheWay(account: GoogleState): Int =
    if (account.status == GoogleStatus.CONNECTED) count { it.upload in ON_THE_WAY } else 0

private val ON_THE_WAY = setOf(UploadState.WAITING, UploadState.SENDING, UploadState.PROCESSING)
