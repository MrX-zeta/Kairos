package com.luis.kairos.feature.notes

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.luis.kairos.R
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosOrb
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.tertiaryText
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notebook.MAX_SOURCES
import com.luis.kairos.core.notebook.UploadProgress
import com.luis.kairos.core.notebook.refusal
import java.math.RoundingMode
import java.text.NumberFormat
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull

/** Cuando quedan estos lugares, se avisa que habrá otro cuaderno. */
private const val FEW_LEFT = 5

/** Cómo van los apuntes de una materia en su cuaderno. */
sealed interface NotebookStrip {
    /** Sin cuenta: se mandan a mano. */
    data object Unconnected : NotebookStrip
    data object Reconnect : NotebookStrip

    /** De la tanda que se está mandando. */
    data class Sending(val current: Int, val total: Int) : NotebookStrip

    /** Google ya los tiene, pero no dice cuánto le falta para leerlos. */
    data class Reading(val count: Int) : NotebookStrip

    /** [first] explica el motivo. */
    data class Failed(val count: Int, val first: Note) : NotebookStrip
    data class Waiting(val count: Int, val wifiOnly: Boolean) : NotebookStrip

    /** De los que se subieron, [removed] ya no están en el cuaderno. [left] solo si quedan pocos lugares. */
    data class Ready(val count: Int, val left: Int?, val removed: Int = 0) : NotebookStrip
}

/**
 * Nula si no hay nada que decir. Cuenta lo que está en el cuaderno de ahora y lo que falta, no lo de parciales pasados.
 * [progress] es nulo si todavía no le toca a esta materia; de lo mandado solo importa si ya fue todo.
 */
internal fun notebookStrip(
    notes: List<Note>,
    notebook: SubjectNotebook?,
    account: GoogleState,
    uploading: Boolean,
    progress: UploadProgress? = null,
): NotebookStrip? {
    if (notes.isEmpty()) return null
    val inNotebook = notes.count { it.upload == UploadState.READY && it.notebookId == notebook?.id }
    val failed = notes.filter { it.upload == UploadState.FAILED }
    val left = notes.count { it.upload == UploadState.WAITING || it.upload == UploadState.SENDING }
    val reading = notes.count { it.upload == UploadState.PROCESSING }
    val removed = notes.count { it.upload == UploadState.REMOVED && (it.notebookId == null || it.notebookId == notebook?.id) }
    return when {
        account.status == GoogleStatus.RECONNECT -> NotebookStrip.Reconnect
        account.status != GoogleStatus.CONNECTED -> NotebookStrip.Unconnected
        uploading && left > 0 && progress?.sent == 1f -> NotebookStrip.Reading(left + reading)
        uploading && left > 0 -> NotebookStrip.Sending(progress?.current ?: 1, progress?.total ?: left)
        failed.isNotEmpty() -> NotebookStrip.Failed(failed.size, failed.first())
        left > 0 -> NotebookStrip.Waiting(left, account.wifiOnly)
        reading > 0 -> NotebookStrip.Reading(reading)
        inNotebook + removed == 0 -> null
        else -> NotebookStrip.Ready(inNotebook, notebook?.run { (MAX_SOURCES - sources).coerceAtLeast(0) }?.takeIf { it <= FEW_LEFT }, removed)
    }
}

/** La franja del cuaderno. [sent] es cuánto va, de 0 a 1, y [onOpen] es nulo si todavía no hay cuaderno. */
@Composable
internal fun NotebookStripRow(
    strip: NotebookStrip,
    sent: () -> Float?,
    onOpen: (() -> Unit)?,
    onShare: () -> Unit,
    onReconnect: () -> Unit,
    onRetry: () -> Unit,
    onUploadAgain: () -> Unit,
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
        is NotebookStrip.Sending -> SendingStrip(stringResource(R.string.notes_upload_sending, strip.current, strip.total), sent, modifier)
        is NotebookStrip.Reading -> Strip(
            icon = null,
            pluralStringResource(R.plurals.notes_upload_reading, strip.count),
            action = null,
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
            if (strip.count > 0) R.drawable.ic_check else R.drawable.ic_cloud_off,
            (strip.count + strip.removed).let { pluralStringResource(R.plurals.notes_upload_ready, it, strip.count, it) },
            open,
            modifier,
            strip.left?.let { pluralStringResource(R.plurals.notes_upload_left, it, it) },
            below = if (strip.removed == 0) {
                null
            } else {
                pluralStringResource(R.plurals.notes_upload_removed, strip.removed, strip.removed) to
                    StripAction(stringResource(R.string.notes_upload_again), onUploadAgain)
            },
        )
    }
}

/** La causa y el código, sin datos de la cuenta. */
@Composable
internal fun Note.reason(): String {
    val problem = problem ?: return ""
    return when {
        !problem.unreadable -> refusal(problem.code).let { stringResource(it.cause.text, it.code) }
        type == NoteType.PHOTO -> stringResource(R.string.notes_upload_unreadable_photo, problem.code)
        else -> stringResource(R.string.notes_upload_unreadable_file, name ?: stringResource(R.string.notes_unnamed), problem.code)
    }
}

/** El porcentaje se redibuja solo, sin el resto de la pantalla, y la línea se anima al dibujarla. */
@Composable
private fun SendingStrip(text: String, sent: () -> Float?, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val style = KairosTheme.type.support.copy(fontWeight = FontWeight.Medium)
    val track = colors.onSurfaceVariant.copy(alpha = 0.3f)
    val percent = NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).apply { roundingMode = RoundingMode.DOWN }
    var shown by remember { mutableStateOf<Float?>(null) }
    val line = remember { Animatable(0f) }
    // TalkBack lo dice al empezar. Después solo si se lo piden: ni cada archivo ni cada porcentaje.
    val start = remember { text }
    LaunchedEffect(sent) {
        snapshotFlow(sent).filterNotNull().collectLatest {
            // Al abrir la pantalla ya va donde va, y otra tanda empieza de cero.
            val jump = shown == null || it < line.value
            shown = it
            if (jump) line.snapTo(it) else line.animateTo(it, KairosMotion.travel())
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            .semantics { paneTitle = start }
            .background(colors.surfaceContainerHigh, KairosTheme.shapes.group)
            .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(text, Modifier.weight(1f), color = colors.onSurface, style = style)
            shown?.let { Text(percent.format(it), color = colors.onSurfaceVariant, style = style) }
        }
        val fill = colors.primaryText
        Canvas(Modifier.fillMaxWidth().height(4.dp)) {
            val radius = CornerRadius(size.height / 2)
            drawRoundRect(track, cornerRadius = radius)
            val width = size.width * line.value
            drawRoundRect(fill, Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f, 0f), Size(width, size.height), radius)
        }
    }
}

internal class StripAction(val text: String, val run: () -> Unit, val description: String = text)

/** Sin [icon], lleva el orbe: Gemini está leyendo. [below] es otra línea con su propia acción. */
@Composable
internal fun Strip(
    @DrawableRes icon: Int?,
    text: String,
    action: StripAction?,
    modifier: Modifier = Modifier,
    detail: String? = null,
    alert: Boolean = false,
    below: Pair<String, StripAction>? = null,
) {
    val colors = KairosTheme.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surfaceContainerHigh, KairosTheme.shapes.group)
            .padding(start = 16.dp, top = 6.dp, end = if (action == null && below == null) 16.dp else 8.dp, bottom = 6.dp),
    ) {
        StripLine(action) {
            if (icon == null) {
                KairosOrb()
            } else {
                Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = if (alert) colors.tertiaryText else colors.primaryText)
            }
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
        }
        if (below != null) {
            StripLine(below.second) {
                Text(
                    below.first,
                    Modifier
                        .weight(1f)
                        .padding(start = 32.dp),
                    color = colors.onSurfaceVariant,
                    style = KairosTheme.type.support.copy(fontWeight = FontWeight.Medium),
                )
            }
        }
    }
}

/** Con letra grande la acción va debajo: al lado, el texto se partiría letra por letra. */
@Composable
private fun StripLine(action: StripAction?, content: @Composable RowScope.() -> Unit) = Column {
    val below = KairosTheme.largeFont
    val button = @Composable { modifier: Modifier ->
        if (action != null) KairosTextButton(action.text, action.run, modifier, KairosTheme.colors.primaryText, action.description)
    }
    Row(
        Modifier.heightIn(min = KairosTheme.spacing.minTouch),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        if (!below) button(Modifier)
    }
    if (below) button(Modifier.align(Alignment.End))
}

@Preview(widthDp = 380)
@Composable
private fun NotebookStripPreview() = KairosTheme {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(
            NotebookStrip.Ready(5, null),
            NotebookStrip.Ready(43, 5),
            NotebookStrip.Ready(1, null, removed = 2),
            NotebookStrip.Sending(2, 3),
            NotebookStrip.Reading(3),
            NotebookStrip.Waiting(3, true),
            NotebookStrip.Unconnected,
        ).forEach { NotebookStripRow(it, { 0.64f }, {}, {}, {}, {}, {}) }
    }
}
