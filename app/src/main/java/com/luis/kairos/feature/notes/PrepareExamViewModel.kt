package com.luis.kairos.feature.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.classroom.detectExam
import com.luis.kairos.core.data.DraftRepository
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.data.today
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notes.NoteRepository
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que se espera al dejar de escribir para guardar y para buscar una fecha. */
internal const val WRITING_PAUSE_MS = 500L

/** Con 25 minutos, dos horas y media. */
private const val DEFAULT_SESSIONS = 6

data class PrepareExamUiState(
    val subject: Subject,
    /** El que sigue. */
    val exam: UpcomingExam?,
    val today: LocalDate,
    val sessions: Int,
    val focusMinutes: Int,
    val notebook: SubjectNotebook?,
    /** Lo que ya está en el cuaderno o, si aún no hay, en Apuntes. */
    val photos: Int,
    val files: Int,
    /** Lo que va en camino. */
    val pending: Int,
    /** La fecha que dice el texto, si falta registrarla. */
    val found: LocalDate?,
) {
    val nothing: Boolean get() = photos + files + pending == 0
}

/** [exams] son los de esta materia que faltan, y [found], la fecha que dice el texto. */
internal fun prepareExamUiState(
    subject: Subject,
    exams: List<UpcomingExam>,
    today: LocalDate,
    notes: List<Note>,
    notebook: SubjectNotebook?,
    account: GoogleState,
    settings: Settings,
    sessions: Int,
    found: LocalDate?,
): PrepareExamUiState {
    val material = if (notebook == null) notes else notes.filter { it.upload == UploadState.READY && it.notebookId == notebook.id }
    val photos = material.count { it.type == NoteType.PHOTO }
    return PrepareExamUiState(
        subject,
        exams.firstOrNull(),
        today,
        sessions,
        settings.focusMinutes,
        notebook,
        photos,
        files = material.size - photos,
        notes.onTheWay(account),
        found?.takeIf { date -> exams.none { it.exam.date == date } },
    )
}

class PrepareExamViewModel(
    private val subjectId: Long,
    savedState: SavedStateHandle,
    subjects: Flow<List<Subject>>,
    exams: ExamRepository,
    notes: NoteRepository,
    private val drafts: DraftRepository,
    settings: Flow<Settings>,
    account: Flow<GoogleState>,
    clock: Clock,
    /** Para guardar lo último al salir. */
    private val scope: CoroutineScope,
    private val onCheck: suspend (subjectId: Long) -> Unit,
) : ViewModel() {
    /** Estado de Compose y no un flujo: el campo lo necesita al momento para no perder letras al escribir rápido. */
    var text by mutableStateOf("")
        private set
    private val sessions = savedState.getMutableStateFlow("sessions", DEFAULT_SESSIONS)
    private val found = MutableStateFlow<LocalDate?>(null)
    private val loaded = MutableStateFlow(false)
    private var examId: Long? = null
    private val ofSubject = exams.upcoming().map { all -> all.filter { it.exam.subject.id == subjectId } }.distinctUntilChanged()

    /** Nulo mientras se lee. */
    val uiState: StateFlow<PrepareExamUiState?> = combine(
        combine(subjects, ofSubject, clock.today(), ::Triple),
        combine(notes.notes(subjectId), notes.notebook(subjectId), account, ::Triple),
        settings,
        combine(sessions, found, ::Pair),
        loaded,
    ) { (subjects, exams, today), (notes, notebook, account), settings, (sessions, found), loaded ->
        val subject = subjects.find { it.id == subjectId }
        if (!loaded || subject == null) return@combine null
        prepareExamUiState(subject, exams, today, notes, notebook, account, settings, sessions, found)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            examId = nextExamId()
            text = drafts.ofExam(subjectId, examId)
            loaded.value = true
            snapshotFlow { text }.collectLatest { text ->
                delay(WRITING_PAUSE_MS)
                found.value = detectExam(text, LocalDate.now(clock))?.date
                save(text)
            }
        }
    }

    /** Mira qué sigue en el cuaderno, para contar lo que hay. */
    fun check() {
        viewModelScope.launch { onCheck(subjectId) }
    }

    fun write(new: String) {
        text = new
    }

    fun setSessions(count: Int) {
        sessions.value = count
    }

    private suspend fun nextExamId(): Long? = ofSubject.first().firstOrNull()?.exam?.id

    private suspend fun save(text: String) {
        // Se queda con su examen: si cambia de fecha, el que sigue puede ser otro con su propio texto.
        examId = examId ?: nextExamId()
        drafts.saveOfExam(subjectId, examId, text)
    }

    override fun onCleared() {
        if (loaded.value) scope.launch { save(text) }
    }
}

/** Los que faltan por llegar al cuaderno. Sin cuenta no va ninguno. */
internal fun List<Note>.onTheWay(account: GoogleState): Int =
    if (account.status == GoogleStatus.CONNECTED) count { it.upload in ON_THE_WAY } else 0

private val ON_THE_WAY = setOf(UploadState.WAITING, UploadState.SENDING, UploadState.PROCESSING)
