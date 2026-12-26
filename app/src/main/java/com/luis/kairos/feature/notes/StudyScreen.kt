package com.luis.kairos.feature.notes

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.MAX_DRAFT_LENGTH
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.shortDateInside
import com.luis.kairos.core.designsystem.ExamDays
import com.luis.kairos.core.designsystem.FieldError
import com.luis.kairos.core.designsystem.KairosCalendar
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosRow
import com.luis.kairos.core.designsystem.KairosSegmented
import com.luis.kairos.core.designsystem.KairosSessionCount
import com.luis.kairos.core.designsystem.KairosSteps
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTextArea
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.KairosTimeDialog
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.ViewShift
import com.luis.kairos.core.designsystem.dateText
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.examDate
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.rememberTimeFormat
import com.luis.kairos.core.notes.NoteFiles
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val NOTES = 0
private const val KNOW = 1
private const val WHEN = 2

/**
 * «Preparar repaso», en tres pasos. [study] da lo de los dos últimos para la materia elegida, y [onSchedule] agrega la
 * fecha de examen que dice el texto o se la cambia al que ya había.
 */
@Composable
fun StudyScreen(
    viewModel: NewNotesViewModel,
    start: StudyStart,
    files: NoteFiles,
    study: @Composable (subjectId: Long) -> StudyViewModel,
    onAddSubject: () -> Unit,
    onAddExam: (subjectId: Long) -> Unit,
    onEditExam: (examId: Long) -> Unit,
    onSchedule: (subject: Subject, date: LocalDate, previous: Exam?) -> Unit,
    onNotice: (String) -> Unit,
    onSaved: (subjectId: Long) -> Unit,
    onReady: (subjectId: Long) -> Unit,
    onClose: () -> Unit,
    /** Si los apuntes llegan a un cuaderno. */
    connected: Boolean,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val camera = rememberLauncherForActivityResult(TakePicture(), viewModel::onPhoto)
    val gallery = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { viewModel.add(it) }
    val chooseFile = rememberFilePicker(viewModel::add, onNotice)
    val takePhoto = {
        try {
            camera.launch(viewModel.newPhoto())
        } catch (_: ActivityNotFoundException) {
            viewModel.onPhoto(false)
            onNotice(resources.getString(R.string.notes_no_app))
        }
    }
    var opened by rememberSaveable { mutableStateOf(start != StudyStart.CAMERA) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            takePhoto()
        }
    }
    // Antes de cualquier salida: si no, se olvida.
    var warned by rememberSaveable { mutableStateOf(false) }
    val notes = current ?: return
    val subject = notes.subject
    // Se lee desde el paso 1: así el 2 entra completo.
    val plan = subject?.let { study(it.id) }
    val planned = plan?.uiState?.collectAsStateWithLifecycle()?.value
    if (notes.step > NOTES && planned == null) return
    if (notes.finished && subject != null) LaunchedEffect(Unit) { onSaved(subject.id) }
    if (planned?.finished == true) LaunchedEffect(Unit) { onReady(planned.subject.id) }
    val step = notes.step
    // Lo recién guardado puede tardar un momento en llegar a [planned].
    if (step == KNOW && !warned && planned?.noNotes == true && !notes.saved && !notes.working && notes.files.isEmpty()) {
        KairosDialog(
            stringResource(R.string.study_no_notes_title),
            stringResource(if (connected) R.string.study_no_notes_gemini else R.string.study_no_notes_text),
            stringResource(R.string.suggestion_add),
            onConfirm = { warned = true; viewModel.goTo(NOTES) },
            onDismiss = { warned = true },
            cancel = stringResource(R.string.study_no_notes_skip),
            danger = false,
        )
    }
    StudySteps(
        step,
        viewModel::goTo,
        save = stringResource(
            when {
                step == WHEN -> R.string.study_done
                step == NOTES && notes.unsaved -> R.string.notes_save_continue
                else -> R.string.study_continue
            },
        ),
        onSave = {
            when (step) {
                NOTES -> viewModel.save(andContinue = true)
                KNOW -> viewModel.goTo(WHEN)
                else -> plan?.finish()
            }
        },
        onClose = { viewModel.discard(); onClose() },
        modifier,
        ready = step != NOTES || notes.ready,
        changed = notes.unsaved,
        working = if (step == NOTES) notes.working else planned?.working == true,
        // Quien entró por el paso 2 no viene del 1.
        onBack = if (step == NOTES || step == KNOW && start == StudyStart.PREPARE) null else ({ viewModel.goTo(step - 1) }),
        onOnlySave = if (step == NOTES && notes.unsaved) ({ viewModel.save(andContinue = false) }) else null,
    ) { shown ->
        when {
            shown == NOTES -> AddNotesStep(
                notes,
                files,
                takePhoto,
                onGallery = { gallery.launch(PickVisualMediaRequest(ImageOnly)) },
                chooseFile,
                viewModel::remove,
                viewModel::change,
                onAddSubject,
            )
            planned == null -> Unit
            shown == KNOW -> KnowStep(
                planned,
                plan.text,
                plan::write,
                onScope = { whole -> plan.change { it.copy(wholeTerm = whole) } },
                onSchedule = { onSchedule(planned.subject, it, planned.exam?.exam) },
            )
            else -> WhenStep(
                planned,
                onAddExam = { onAddExam(planned.subject.id) },
                onEditExam,
                onSessions = { count -> plan.change { it.copy(sessions = count) } },
                onReminder = plan::setReminder,
                onRemindAt = { at -> plan.change { it.copy(remindAt = at) } },
            )
        }
    }
}

/** El marco de los tres pasos: el título, en cuál se va y los botones. */
@Composable
internal fun StudySteps(
    step: Int,
    onStep: (Int) -> Unit,
    save: String,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    ready: Boolean = true,
    changed: Boolean = false,
    working: Boolean = false,
    onBack: (() -> Unit)? = null,
    onOnlySave: (() -> Unit)? = null,
    content: @Composable (step: Int) -> Unit,
) {
    val focus = LocalFocusManager.current
    val shift = with(LocalDensity.current) { ViewShift.roundToPx() }
    LaunchedEffect(step) { focus.clearFocus() }
    KairosFormScreen(
        title = stringResource(if (step == NOTES) R.string.notes_add_title else R.string.study_title),
        save = save,
        ready = ready,
        changed = changed,
        onSave = onSave,
        onClose = onClose,
        modifier = modifier,
        // Cada paso empieza arriba.
        scroll = rememberSaveable(step, saver = ScrollState.Saver) { ScrollState(0) },
        working = working,
        discard = stringResource(R.string.notes_discard_text),
        onBack = onBack,
        below = onOnlySave?.let { { KairosTextButton(stringResource(R.string.notes_save_only), it, Modifier.fillMaxWidth()) } },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            KairosSteps(listOf(stringResource(R.string.notes_title), stringResource(R.string.study_step_know), stringResource(R.string.study_step_when)), step, onStep)
            AnimatedContent(step, transitionSpec = { KairosMotion.sideways(targetState > initialState, shift) }) { content(it) }
        }
    }
}

/** Paso 2: qué se repasa y cómo se llega. */
@Composable
internal fun KnowStep(state: StudyUiState, text: String, onWrite: (String) -> Unit, onScope: (wholeTerm: Boolean) -> Unit, onSchedule: (LocalDate) -> Unit) {
    val focus = LocalFocusManager.current
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.study_scope),
                Modifier.semantics { heading() },
                color = KairosTheme.colors.onSurface,
                style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
            )
            val whole = stringResource(R.string.study_scope_all)
            if (state.lastClass == null) {
                KairosSegmented(listOf(whole), 0, {})
            } else {
                KairosSegmented(listOf(stringResource(R.string.study_scope_class), whole), if (state.wholeTerm) 1 else 0, { onScope(it == 1) })
            }
        }
        Column {
            KairosTextArea(
                stringResource(R.string.study_question),
                text,
                onWrite,
                MAX_DRAFT_LENGTH,
                hints = stringArrayResource(R.array.study_hints).toList(),
                heading = true,
                minHeight = 268.dp,
            )
            FoundDate(state) { date ->
                // El teclado taparía el aviso con «Deshacer».
                focus.clearFocus()
                onSchedule(date)
            }
            Text(
                stringResource(R.string.study_help),
                Modifier.padding(top = 8.dp),
                color = KairosTheme.colors.onSurfaceVariant,
                style = KairosTheme.type.data.copy(fontWeight = FontWeight.Normal),
            )
        }
    }
}

/** La fecha que dice el texto. Solo se guarda si se toca. */
@Composable
private fun ColumnScope.FoundDate(state: StudyUiState, onSchedule: (LocalDate) -> Unit) = Appearing(state.found?.let { it to (state.exam != null) }) { (date, change) ->
    val day = LocalResources.current.shortDateInside(date, state.today)
    Strip(
        R.drawable.ic_calendar,
        stringResource(if (change) R.string.prepare_change_question else R.string.prepare_found, day),
        StripAction(stringResource(if (change) R.string.prepare_change else R.string.suggestion_add), { state.found?.let(onSchedule) }),
        Modifier.padding(top = 8.dp),
    )
}

/** Paso 3: el examen, cuánto tiempo hay y si se quiere un aviso. */
@Composable
internal fun WhenStep(
    state: StudyUiState,
    onAddExam: () -> Unit,
    onEditExam: (examId: Long) -> Unit,
    onSessions: (Int) -> Unit,
    onReminder: (Boolean) -> Unit,
    onRemindAt: (LocalDateTime) -> Unit,
) = Column {
    if (state.exam == null) {
        KairosRow(stringResource(R.string.study_exam_date), stringResource(R.string.suggestion_add), onClick = onAddExam)
    } else {
        ExamCard(state.exam) { onEditExam(state.exam.exam.id) }
        KairosSessionCount(
            stringResource(R.string.prepare_sessions),
            roughTime(state.sessions * state.focusMinutes),
            state.sessions,
            onSessions,
            Modifier.padding(top = 12.dp),
        )
    }
    Box(
        Modifier
            .padding(top = 12.dp)
            .elevated(KairosTheme.shapes.card, KairosTheme.colors.surface)
            .padding(start = 18.dp, top = 5.dp, end = 16.dp, bottom = 5.dp),
    ) {
        KairosSwitchRow(stringResource(R.string.study_remind), state.remindAt != null, onReminder)
    }
    Appearing(state.remindAt) { Reminder(it, state, onRemindAt) }
}

@Composable
private fun ExamCard(exam: UpcomingExam, onClick: () -> Unit) {
    val ink = KairosTheme.colors.onTertiary
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(KairosTheme.shapes.card, KairosTheme.colors.tertiary, Touch.TONE, onClickLabel = stringResource(R.string.exam_edit), onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExamDays(exam.daysLeft, ink, ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(exam.exam.subject.name, color = ink, asWritten = true, style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold))
            Text(examDate(exam.exam), color = ink, style = KairosTheme.type.data.copy(fontWeight = FontWeight.Normal))
        }
        Icon(painterResource(R.drawable.ic_right), contentDescription = null, Modifier.size(20.dp), tint = ink)
    }
}

/** El día y luego la hora. */
@Composable
private fun Reminder(at: LocalDateTime, state: StudyUiState, onChange: (LocalDateTime) -> Unit) {
    val label = stringResource(R.string.study_step_when)
    var picking by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        KairosRow(label, momentText(at, state.today)) { picking = true }
        if (state.late) FieldError(stringResource(R.string.session_past))
    }
    if (picking) {
        Dialog({ picking = false }) {
            KairosCalendar(
                at.toLocalDate(),
                { picking = false; day = it },
                state.today..state.today.plusYears(1),
                Modifier.semantics { paneTitle = label },
            )
        }
    }
    day?.let { KairosTimeDialog(label, at.toLocalTime(), onConfirm = { time -> day = null; onChange(it.atTime(time)) }, onDismiss = { day = null }) }
}

/** Aparece y se va empujando lo de abajo. Mientras sale, sigue diciendo lo mismo. */
@Composable
private fun <T : Any> ColumnScope.Appearing(value: T?, content: @Composable (T) -> Unit) {
    var shown by remember { mutableStateOf(value) }
    if (value != null) shown = value
    AnimatedVisibility(
        value != null,
        enter = fadeIn(KairosMotion.itemEnter) + expandVertically(KairosMotion.travel()),
        exit = fadeOut(KairosMotion.itemExit) + shrinkVertically(KairosMotion.travel()),
    ) { shown?.let { content(it) } }
}

/** «Hoy, 18:00», «Mañana, 18:00» o «Vie 8 ene, 18:00» */
@Composable
internal fun momentText(at: LocalDateTime, today: LocalDate): String {
    val time = rememberTimeFormat()(at.toLocalTime())
    return when (val date = at.toLocalDate()) {
        today -> stringResource(R.string.session_today, time)
        today.plusDays(1) -> stringResource(R.string.session_tomorrow, time)
        else -> stringResource(R.string.exam_date_time, dateText(date), time)
    }
}

/** «Unas 2 horas y media»: a la media hora más cercana. Menos de una hora va en minutos. */
@Composable
private fun roughTime(minutes: Int): String {
    if (minutes < 60) return pluralStringResource(R.plurals.prepare_minutes, minutes, minutes)
    val halves = (minutes + 15) / 30
    val hours = halves / 2
    return pluralStringResource(if (halves % 2 == 0) R.plurals.prepare_hours else R.plurals.prepare_hours_half, hours, hours)
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun KnowEmptyPreview() = KairosTheme { KnowPreview(previewStudy, "") }

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun KnowFoundPreview() = KairosTheme(light = true) {
    KnowPreview(
        previewStudy.copy(exam = null, found = LocalDate.of(2027, 2, 4)),
        "el examen es el jueves 4 de febrero a las 10. cadena de custodia ya la entiendo, creo. memoria RAM ni idea, ese lunes falté",
    )
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun WhenPreview() = KairosTheme { WhenPreview(previewStudy) }

@Preview(widthDp = 360, heightDp = 1200, fontScale = 2f)
@Composable
private fun WhenLargeFontPreview() = KairosTheme(light = true) { WhenPreview(previewStudy.copy(late = true)) }

@Composable
private fun KnowPreview(state: StudyUiState, text: String) =
    StudySteps(KNOW, {}, stringResource(R.string.study_continue), {}, {}) { KnowStep(state, text, {}, {}, {}) }

@Composable
private fun WhenPreview(state: StudyUiState) =
    StudySteps(WHEN, {}, stringResource(R.string.study_done), {}, {}) { WhenStep(state, {}, {}, {}, {}, {}) }

private val previewStudy = Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE).let { subject ->
    StudyUiState(
        subject,
        UpcomingExam(Exam(1, subject, LocalDate.of(2027, 1, 19), LocalTime.of(10, 0)), 5),
        today = LocalDate.of(2027, 1, 14),
        lastClass = LocalDate.of(2027, 1, 14),
        noNotes = false,
        wholeTerm = true,
        sessions = 6,
        focusMinutes = 25,
        found = null,
        remindAt = LocalDateTime.of(2027, 1, 14, 18, 0),
    )
}
