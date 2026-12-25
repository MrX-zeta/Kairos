package com.luis.kairos.feature.notes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.MAX_DRAFT_LENGTH
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.shortDateInside
import com.luis.kairos.core.designsystem.ExamDays
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSessionCount
import com.luis.kairos.core.designsystem.KairosTextArea
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.examDate
import com.luis.kairos.core.designsystem.pressable
import java.time.LocalDate
import java.time.LocalTime

/**
 * Preparar el examen que sigue con Gemini. [onSchedule] agrega la fecha que dice el texto o, si ya había examen, se la
 * cambia; [onOpen] recibe el mensaje y el cuaderno, si ya hay.
 */
@Composable
fun PrepareExamScreen(
    viewModel: PrepareExamViewModel,
    onAddExam: () -> Unit,
    onSchedule: (subject: Subject, date: LocalDate, previous: Exam?) -> Unit,
    onNotes: () -> Unit,
    onOpen: (message: String, notebook: SubjectNotebook?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LifecycleResumeEffect(viewModel) {
        viewModel.check()
        onPauseOrDispose {}
    }
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val text = viewModel.text
    val state = current ?: return
    val resources = LocalResources.current
    PrepareExamScreen(
        state,
        text,
        viewModel::write,
        viewModel::setSessions,
        onAddExam,
        onSchedule = { onSchedule(state.subject, it, state.exam?.exam) },
        onNotes,
        onOpen = {
            onOpen(
                resources.examMessage(state.subject.name, state.exam?.exam?.date, state.sessions, state.focusMinutes, text),
                state.notebook,
            )
        },
        onClose,
        modifier,
    )
}

@Composable
internal fun PrepareExamScreen(
    state: PrepareExamUiState,
    text: String,
    onWrite: (String) -> Unit,
    onSessions: (Int) -> Unit,
    onAddExam: () -> Unit,
    onSchedule: (LocalDate) -> Unit,
    onNotes: () -> Unit,
    onOpen: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focus = LocalFocusManager.current
    var asking by rememberSaveable { mutableStateOf(false) }
    KairosFormScreen(
        title = stringResource(R.string.prepare_title),
        save = stringResource(R.string.notes_open_notebook),
        ready = true,
        changed = false,
        onSave = { if (state.nothing && text.isBlank()) asking = true else onOpen() },
        onClose = onClose,
        modifier = modifier,
    ) {
        ExamCard(state, onAddExam)
        Column {
            KairosTextArea(
                stringResource(R.string.prepare_question),
                text,
                onWrite,
                MAX_DRAFT_LENGTH,
                placeholder = stringResource(R.string.prepare_hint),
                heading = true,
                minHeight = 140.dp,
            )
            FoundDate(state) { date ->
                // El teclado taparía el aviso con «Deshacer».
                focus.clearFocus()
                onSchedule(date)
            }
            Text(
                stringResource(if (text.isBlank()) R.string.prepare_help_empty else R.string.prepare_help_text),
                Modifier.padding(top = 8.dp),
                color = KairosTheme.colors.onSurfaceVariant,
                style = KairosTheme.type.data.copy(fontWeight = FontWeight.Normal),
            )
        }
        KairosSessionCount(stringResource(R.string.prepare_sessions), roughTime(state.sessions * state.focusMinutes), state.sessions, onSessions)
        Material(state, onNotes)
        PendingNotice(state.pending)
    }
    if (asking) {
        KairosDialog(
            stringResource(R.string.prepare_empty_title),
            stringResource(R.string.prepare_empty_text),
            stringResource(R.string.prepare_empty_open),
            onConfirm = { asking = false; onOpen() },
            onDismiss = { asking = false },
        )
    }
}

/** Faltan apuntes por subir, pero se puede continuar. */
@Composable
private fun PendingNotice(count: Int) {
    if (count > 0) NotesNotice(pluralStringResource(R.plurals.review_pending, count, count))
}

@Composable
private fun ExamCard(state: PrepareExamUiState, onAddExam: () -> Unit) {
    val colors = KairosTheme.colors
    val shape = KairosTheme.shapes.card
    val exam = state.exam
    val ink = if (exam == null) colors.onSurface else colors.onTertiary
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (exam == null) {
                    Modifier.pressable(shape, colors.surface, Touch.TONE, onClickLabel = stringResource(R.string.prepare_add_date), onClick = onAddExam)
                } else {
                    Modifier
                        .elevated(shape, colors.tertiary)
                        .semantics(mergeDescendants = true) {}
                },
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (exam != null) ExamDays(exam.daysLeft, ink, ink)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(state.subject.name, color = ink, style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold))
            Text(
                exam?.let { examDate(it.exam) } ?: stringResource(R.string.prepare_no_date),
                color = if (exam == null) colors.onSurfaceVariant else ink,
                style = KairosTheme.type.data.copy(fontWeight = FontWeight.Normal),
            )
        }
    }
}

/** La fecha que dice el texto. Solo se guarda si se toca. */
@Composable
private fun FoundDate(state: PrepareExamUiState, onSchedule: (LocalDate) -> Unit) {
    // Mientras sale, sigue diciendo lo mismo.
    val shown = remember { arrayOfNulls<Pair<LocalDate, Boolean>>(1) }
    if (state.found != null) shown[0] = state.found to (state.exam != null)
    AnimatedVisibility(
        state.found != null,
        enter = fadeIn(KairosMotion.itemEnter) + expandVertically(KairosMotion.travel()),
        exit = fadeOut(KairosMotion.itemExit) + shrinkVertically(KairosMotion.travel()),
    ) {
        val (date, change) = shown[0] ?: return@AnimatedVisibility
        val day = LocalResources.current.shortDateInside(date, state.today)
        Strip(
            R.drawable.ic_calendar,
            stringResource(if (change) R.string.prepare_change_question else R.string.prepare_found, day),
            StripAction(stringResource(if (change) R.string.prepare_change else R.string.suggestion_add), { state.found?.let(onSchedule) }),
            Modifier.padding(top = 8.dp),
        )
    }
}

/** Lo que Gemini tendrá para responder. */
@Composable
private fun Material(state: PrepareExamUiState, onNotes: () -> Unit) {
    val colors = KairosTheme.colors
    val content = @Composable { modifier: Modifier ->
        Text(
            stringResource(if (state.notebook == null) R.string.prepare_in_notes else R.string.prepare_in_notebook),
            modifier,
            color = colors.onSurface,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
        )
        Text(materialText(state), color = colors.onSurfaceVariant, style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal))
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(KairosTheme.shapes.card, colors.surface, Touch.TONE, onClick = onNotes)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (KairosTheme.largeFont) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { content(Modifier) }
        } else {
            content(Modifier.weight(1f))
        }
        Icon(painterResource(R.drawable.ic_right), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurface)
    }
}

/** «12 fotos y 3 archivos» */
@Composable
private fun materialText(state: PrepareExamUiState): String {
    val photos = pluralStringResource(R.plurals.prepare_photos, state.photos, state.photos)
    val files = pluralStringResource(R.plurals.notes_files, state.files, state.files)
    return when {
        state.photos > 0 && state.files > 0 -> stringResource(R.string.prepare_photos_files, photos, files)
        state.photos > 0 -> photos
        state.files > 0 -> files
        else -> stringResource(R.string.prepare_nothing)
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
private fun PrepareExamEmptyPreview() = KairosTheme { PrepareExamPreview(previewPrepare, "") }

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun PrepareExamFoundPreview() = KairosTheme(light = true) {
    PrepareExamPreview(
        previewPrepare.copy(exam = null, found = LocalDate.of(2027, 2, 4)),
        "el examen es el jueves 4 de febrero a las 10. cadena de custodia ya la entiendo, creo. memoria RAM ni idea, ese lunes falté",
    )
}

@Preview(widthDp = 360, heightDp = 1500, fontScale = 2f)
@Composable
private fun PrepareExamLargeFontPreview() = KairosTheme { PrepareExamPreview(previewPrepare.copy(found = LocalDate.of(2027, 2, 11), pending = 2), "examen el 11 de febrero") }

@Composable
private fun PrepareExamPreview(state: PrepareExamUiState, text: String) = PrepareExamScreen(state, text, {}, {}, {}, {}, {}, {}, {})

private val previewPrepare = Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE).let { subject ->
    PrepareExamUiState(
        subject,
        UpcomingExam(Exam(1, subject, LocalDate.of(2027, 2, 4), LocalTime.of(10, 0)), 21),
        today = LocalDate.of(2027, 1, 14),
        sessions = 6,
        focusMinutes = 25,
        SubjectNotebook(1, "", 17),
        photos = 12,
        files = 3,
        pending = 0,
        found = null,
    )
}
