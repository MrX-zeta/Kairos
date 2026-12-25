package com.luis.kairos.feature.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadProblem
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosRow
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.LocalDate
import java.time.LocalTime

/** «Repaso listo»: qué escribir en la computadora. [onStudy] empieza ahora y [onShare] manda todo sin cuenta. */
@Composable
fun ReadyScreen(
    viewModel: ReadyViewModel,
    onStudy: (subjectId: Long, notebook: SubjectNotebook) -> Unit,
    onOpenNotebook: (SubjectNotebook) -> Unit,
    onOpenReminder: (sessionId: Long) -> Unit,
    onConnect: () -> Unit,
    onShare: (subject: Subject, plan: Note, notes: List<Note>) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val state = current ?: return
    val subject = state.subject
    if (subject == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    ReadyScreen(
        state,
        onStudy = { state.notebook?.let { onStudy(subject.id, it) } },
        onOpenNotebook = { state.notebook?.let(onOpenNotebook) },
        onOpenReminder,
        onConnect,
        onShare = { state.plan?.let { onShare(subject, it, state.notes) } },
        viewModel::retry,
        onClose,
        modifier,
    )
}

@Composable
internal fun ReadyScreen(
    state: ReadyUiState,
    onStudy: () -> Unit,
    onOpenNotebook: () -> Unit,
    onOpenReminder: (sessionId: Long) -> Unit,
    onConnect: () -> Unit,
    onShare: () -> Unit,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(if (state.status == PlanStatus.SENDING) R.string.ready_uploading else R.string.ready_title)
    KairosFormScreen(
        title = title,
        save = when (state.status) {
            PlanStatus.UNCONNECTED -> stringResource(R.string.ready_connect)
            PlanStatus.FAILED -> stringResource(R.string.notes_retry)
            // Solo queda esperar.
            PlanStatus.WAITING -> null
            PlanStatus.SENDING, PlanStatus.READY -> stringResource(R.string.ready_start)
        },
        ready = true,
        changed = false,
        onSave = when (state.status) {
            PlanStatus.UNCONNECTED -> onConnect
            PlanStatus.FAILED -> onRetry
            else -> onStudy
        },
        onClose = onClose,
        // TalkBack avisa cuando termina de subir.
        modifier = modifier.semantics { paneTitle = title },
        working = state.status == PlanStatus.SENDING,
        onBack = onClose,
        below = {
            Column {
                if (state.status == PlanStatus.UNCONNECTED) KairosTextButton(stringResource(R.string.notes_share), onShare, Modifier.fillMaxWidth())
                KairosTextButton(stringResource(R.string.fab_close), onClose, Modifier.fillMaxWidth())
            }
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (state.status) {
                PlanStatus.UNCONNECTED -> Invitation(R.drawable.ic_file, stringResource(R.string.ready_saved), stringResource(R.string.ready_saved_text))
                PlanStatus.WAITING -> Invitation(
                    R.drawable.ic_clock,
                    stringResource(if (state.wifiOnly) R.string.ready_offline_wifi else R.string.ready_offline),
                    stringResource(R.string.ready_offline_text),
                )
                PlanStatus.FAILED -> Invitation(R.drawable.ic_alert, stringResource(R.string.notes_plan_failed), state.plan?.reason())
                PlanStatus.SENDING, PlanStatus.READY -> Invitation(
                    R.drawable.ic_check,
                    stringResource(R.string.ready_write, stringResource(R.string.study_word)),
                    stringResource(R.string.ready_text),
                )
            }
            state.notebook?.let {
                // «Parcial 1»: de qué materia es ya se sabe.
                KairosRow(stringResource(R.string.ready_notebook), it.name.removePrefix("${state.subject?.name} · "), onClick = onOpenNotebook)
            }
            state.reminder?.let {
                KairosRow(stringResource(R.string.ready_reminder), momentText(it.date.atTime(it.start), state.today)) { onOpenReminder(it.id) }
            }
        }
    }
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ReadyPreview() = KairosTheme { ReadyPreview(PlanStatus.READY) }

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ReadyFailedPreview() = KairosTheme(light = true) { ReadyPreview(PlanStatus.FAILED) }

@Preview(widthDp = 360, heightDp = 1200, fontScale = 2f)
@Composable
private fun ReadyLargeFontPreview() = KairosTheme { ReadyPreview(PlanStatus.UNCONNECTED) }

@Composable
private fun ReadyPreview(status: PlanStatus) {
    val today = LocalDate.of(2027, 1, 14)
    val subject = Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE)
    val plan = Note(1, 1, NoteKind.PLAN, today, "", NoteType.TEXT, "Mi plan", UploadState.FAILED, problem = UploadProblem("403", unreadable = false))
    val notebook = SubjectNotebook(1, "", 5, "Informática forense · Parcial 1")
    val reminder = PlannedSession(1, subject, today, LocalTime.of(18, 0), 1)
    ReadyScreen(ReadyUiState(subject, plan, emptyList(), notebook, status, false, reminder, today), {}, {}, {}, {}, {}, {}, {})
}
