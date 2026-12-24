package com.luis.kairos.feature.notes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.tertiaryText
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notebook.MAX_SOURCES
import com.luis.kairos.core.notebook.refusal

/** Cuando quedan estos lugares, se avisa que habrá otro cuaderno. */
private const val FEW_LEFT = 5

/** Cómo van los apuntes de una materia en su cuaderno. */
sealed interface NotebookStrip {
    /** Sin cuenta: se mandan a mano. */
    data object Unconnected : NotebookStrip
    data object Reconnect : NotebookStrip
    data class Sending(val current: Int, val total: Int) : NotebookStrip

    /** [first] explica el motivo. */
    data class Failed(val count: Int, val first: Note) : NotebookStrip
    data class Waiting(val count: Int, val wifiOnly: Boolean) : NotebookStrip

    /** [left] solo si quedan pocos lugares. */
    data class Ready(val count: Int, val left: Int?) : NotebookStrip
}

/** Nula si no hay nada que decir. Cuenta lo que está en el cuaderno de ahora y lo que falta, no lo de parciales pasados. */
internal fun notebookStrip(notes: List<Note>, notebook: SubjectNotebook?, account: GoogleState, uploading: Boolean): NotebookStrip? {
    if (notes.isEmpty()) return null
    val (ready, pending) = notes.partition { it.upload == UploadState.READY }
    val inNotebook = ready.count { it.notebookId == notebook?.id }
    val failed = pending.filter { it.upload == UploadState.FAILED }
    val left = pending.size - failed.size
    return when {
        account.status == GoogleStatus.RECONNECT -> NotebookStrip.Reconnect
        account.status != GoogleStatus.CONNECTED -> NotebookStrip.Unconnected
        uploading && left > 0 -> {
            // Google ya los tiene; falta que termine de leerlos.
            val received = inNotebook + pending.count { it.upload == UploadState.PROCESSING }
            NotebookStrip.Sending((received + 1).coerceAtMost(inNotebook + left), inNotebook + left)
        }
        failed.isNotEmpty() -> NotebookStrip.Failed(failed.size, failed.first())
        left > 0 -> NotebookStrip.Waiting(left, account.wifiOnly)
        notebook == null || inNotebook == 0 -> null
        else -> NotebookStrip.Ready(inNotebook, (MAX_SOURCES - notebook.sources).coerceAtLeast(0).takeIf { it <= FEW_LEFT })
    }
}

/** La franja bajo las pestañas. [onOpen] es nulo si todavía no hay cuaderno. */
@Composable
internal fun NotebookStripRow(
    strip: NotebookStrip,
    onOpen: (() -> Unit)?,
    onShare: () -> Unit,
    onReconnect: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val open = onOpen?.let { StripAction(stringResource(R.string.notes_open), it, stringResource(R.string.notes_open_notebook)) }
    when (strip) {
        NotebookStrip.Unconnected -> Strip(
            R.drawable.ic_file,
            stringResource(R.string.notes_upload_unconnected),
            StripAction(stringResource(R.string.notes_share), onShare),
            modifier,
        )
        NotebookStrip.Reconnect -> Strip(
            R.drawable.ic_alert,
            stringResource(R.string.notes_upload_reconnect),
            StripAction(stringResource(R.string.classroom_reconnect), onReconnect),
            modifier,
            alert = true,
        )
        is NotebookStrip.Sending -> Strip(
            R.drawable.ic_sync,
            stringResource(R.string.notes_upload_sending, strip.current, strip.total),
            open,
            modifier,
        )
        is NotebookStrip.Failed -> Strip(
            R.drawable.ic_alert,
            pluralStringResource(R.plurals.notes_upload_failed, strip.count, strip.count),
            StripAction(stringResource(R.string.notes_retry), onRetry),
            modifier,
            strip.first.reason(),
            alert = true,
        )
        is NotebookStrip.Waiting -> Strip(
            R.drawable.ic_clock,
            pluralStringResource(if (strip.wifiOnly) R.plurals.notebook_waiting_wifi else R.plurals.notebook_waiting, strip.count, strip.count),
            open,
            modifier,
        )
        is NotebookStrip.Ready -> Strip(
            R.drawable.ic_check,
            stringResource(R.string.notes_upload_ready, strip.count, strip.count),
            open,
            modifier,
            strip.left?.let { pluralStringResource(R.plurals.notes_upload_left, it, it) },
        )
    }
}

/** La causa y el código, sin datos de la cuenta. */
@Composable
private fun Note.reason(): String {
    val problem = problem ?: return ""
    return when {
        !problem.unreadable -> refusal(problem.code).let { stringResource(it.cause.text, it.code) }
        type == NoteType.PHOTO -> stringResource(R.string.notes_upload_unreadable_photo, problem.code)
        else -> stringResource(R.string.notes_upload_unreadable_file, name ?: stringResource(R.string.notes_unnamed), problem.code)
    }
}

internal class StripAction(val text: String, val run: () -> Unit, val description: String = text)

@Composable
internal fun Strip(
    @DrawableRes icon: Int,
    text: String,
    action: StripAction?,
    modifier: Modifier = Modifier,
    detail: String? = null,
    alert: Boolean = false,
) {
    val colors = KairosTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerHigh, KairosTheme.shapes.group)
            .heightIn(min = 60.dp)
            .padding(start = 16.dp, top = 6.dp, end = if (action == null) 16.dp else 8.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = if (alert) colors.tertiaryText else colors.primaryText)
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(text, color = colors.onSurface, style = KairosTheme.type.support.copy(fontWeight = FontWeight.Medium))
            if (detail != null) Text(detail, color = colors.onSurfaceVariant, style = KairosTheme.type.data)
        }
        if (action != null) KairosTextButton(action.text, action.run, color = colors.primaryText, description = action.description)
    }
}

@Preview(widthDp = 380)
@Composable
private fun NotebookStripPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(NotebookStrip.Ready(5, null), NotebookStrip.Ready(43, 5), NotebookStrip.Sending(2, 5), NotebookStrip.Waiting(3, true), NotebookStrip.Unconnected)
            .forEach { NotebookStripRow(it, {}, {}, {}, {}) }
    }
}
