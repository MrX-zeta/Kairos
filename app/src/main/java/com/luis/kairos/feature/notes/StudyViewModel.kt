package com.luis.kairos.feature.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.classroom.detectExam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.StudyRepository
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.today
import com.luis.kairos.core.notebook.StudyPlan
import com.luis.kairos.core.notes.NoteRepository
import java.io.Serializable
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Lo que se espera al dejar de escribir para guardar y para buscar una fecha. */
internal const val WRITING_PAUSE_MS = 500L

/** Con 25 minutos, dos horas y media. */
private const val DEFAULT_SESSIONS = 6

/** Con el examen así de cerca se propone repasar todo el parcial. */
private const val EXAM_IS_NEAR_DAYS = 7

/** Lo que se elige en los pasos 2 y 3. Sin [wholeTerm], se propone. */
data class StudyForm(val wholeTerm: Boolean? = null, val sessions: Int = DEFAULT_SESSIONS, val remindAt: LocalDateTime? = null) : Serializable

data class StudyUiState(
    val subject: Subject,
    /** El que sigue. */
    val exam: UpcomingExam?,
    val today: LocalDate,
    /** El día de su última clase con apuntes. Nulo si no hay. */
    val lastClass: LocalDate?,
    /** Ni una clase ni temario. Los planes no cuentan. */
    val noNotes: Boolean,
    /** Se repasa todo el parcial y no solo la última clase. */
    val wholeTerm: Boolean,
    val sessions: Int,
    val focusMinutes: Int,
    /** La fecha que dice el texto, si falta registrarla. */
    val found: LocalDate?,
    /** Nulo si no se pidió un aviso. */
    val remindAt: LocalDateTime?,
    /** Se intentó dejar listo con una hora que ya pasó. */
    val late: Boolean = false,
    val working: Boolean = false,
    /** El plan ya está hecho. La pantalla lo atiende al cerrarse. */
    val finished: Boolean = false,
)

/** [exams] son los de esta materia que faltan, y [found], la fecha que dice el texto. */
internal fun studyUiState(
    form: StudyForm,
    subject: Subject,
    exams: List<UpcomingExam>,
    today: LocalDate,
    notes: List<Note>,
    settings: Settings,
    found: LocalDate?,
): StudyUiState {
    val exam = exams.firstOrNull()
    val lastClass = notes.filter { it.kind == NoteKind.CLASS }.maxOfOrNull { it.date }
    return StudyUiState(
        subject,
        exam,
        today,
        lastClass,
        noNotes = notes.none { it.kind != NoteKind.PLAN },
        wholeTerm = lastClass == null || form.wholeTerm ?: (exam != null && exam.daysLeft <= EXAM_IS_NEAR_DAYS),
        form.sessions,
        settings.focusMinutes,
        found?.takeIf { date -> exams.none { it.exam.date == date } },
        form.remindAt,
    )
}

/** Los pasos 2 y 3 de «Preparar repaso»: arma «Mi plan». */
class StudyViewModel(
    private val subjectId: Long,
    savedState: SavedStateHandle,
    subjects: Flow<List<Subject>>,
    exams: ExamRepository,
    private val notes: NoteRepository,
    private val study: StudyRepository,
    settings: Flow<Settings>,
    private val clock: Clock,
    /** Para guardar lo último al salir. */
    private val scope: CoroutineScope,
    /** El nombre y el texto del plan. */
    private val describe: (StudyPlan, LocalDateTime) -> Pair<String, String>,
) : ViewModel() {
    /** Estado de Compose y no un flujo: el campo lo necesita al momento para no perder letras al escribir rápido. */
    var text by mutableStateOf("")
        private set
    private val form = savedState.getMutableStateFlow("form", StudyForm())
    private val found = MutableStateFlow<LocalDate?>(null)
    private val loaded = MutableStateFlow(false)
    private val late = MutableStateFlow(false)
    private val working = MutableStateFlow(false)
    private val finished = MutableStateFlow(false)

    /** Nulo mientras se lee. */
    val uiState: StateFlow<StudyUiState?> = combine(
        combine(subjects, exams.upcoming().map { all -> all.filter { it.exam.subject.id == subjectId } }, clock.today(), ::Triple),
        notes.notes(subjectId),
        settings,
        combine(form, found, loaded, ::Triple),
        combine(late, working, finished, ::Triple),
    ) { (subjects, exams, today), notes, settings, (form, found, loaded), (late, working, finished) ->
        val subject = subjects.find { it.id == subjectId }
        if (!loaded || subject == null) return@combine null
        studyUiState(form, subject, exams, today, notes, settings, found).copy(late = late, working = working, finished = finished)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            text = study.draft(subjectId)
            loaded.value = true
            snapshotFlow { text }.collectLatest { text ->
                delay(WRITING_PAUSE_MS)
                found.value = detectExam(text, LocalDate.now(clock))?.date
                study.saveDraft(subjectId, text)
            }
        }
    }

    fun write(new: String) {
        text = new
    }

    fun change(change: (StudyForm) -> StudyForm) {
        late.value = false
        form.value = change(form.value)
    }

    /** Propone la próxima hora en punto. */
    fun setReminder(on: Boolean) = change { form ->
        form.copy(remindAt = if (on) LocalDateTime.now(clock).truncatedTo(ChronoUnit.HOURS).plusHours(1) else null)
    }

    fun finish() {
        val state = uiState.value ?: return
        // Un segundo toque no lo hace dos veces.
        if (working.value) return
        working.value = true
        viewModelScope.launch {
            if (state.remindAt != null && !study.remind(state.subject, state.remindAt)) {
                late.value = true
                working.value = false
                return@launch
            }
            val plan = StudyPlan(
                state.subject.name,
                state.lastClass.takeUnless { state.wholeTerm },
                state.exam?.exam?.date,
                state.sessions,
                state.focusMinutes,
                text,
            )
            val (name, body) = describe(plan, LocalDateTime.now(clock))
            study.saveDraft(subjectId, text)
            notes.savePlan(subjectId, name, body)
            study.useDraft(subjectId)
            finished.value = true
        }
    }

    override fun onCleared() {
        if (loaded.value) scope.launch { study.saveDraft(subjectId, text) }
    }
}
