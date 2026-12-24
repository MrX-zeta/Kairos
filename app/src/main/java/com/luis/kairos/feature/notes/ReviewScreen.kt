package com.luis.kairos.feature.notes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.MAX_DRAFT_LENGTH
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.data.longDate
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTextArea
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.notes.NoteFiles
import java.time.LocalDate
import kotlinx.coroutines.launch

/** Caben tres fotos y el botón en 412 dp. */
private val PhotoWidth = 89.dp

/** Repasar la última clase con Gemini. [onOpen] recibe el mensaje y el cuaderno, si ya hay. */
@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    files: NoteFiles,
    onCamera: (LocalDate) -> Unit,
    onPhoto: (Note) -> Unit,
    onOpen: (message: String, notebook: SubjectNotebook?) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val text = viewModel.text
    val state = current ?: return
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    ReviewScreen(
        state,
        text,
        viewModel::write,
        files,
        onCamera = { onCamera(state.date) },
        onPhoto,
        onOpen = { focus ->
            scope.launch {
                // Antes de salir de Kairos: en segundo plano, Android no deja empezar el servicio.
                if (focus) viewModel.startFocus()
                onOpen(resources.reviewMessage(state.date, text), state.notebook)
            }
        },
        onClose,
        modifier,
    )
}

@Composable
internal fun ReviewScreen(
    state: ReviewUiState,
    text: String,
    onWrite: (String) -> Unit,
    files: NoteFiles?,
    onCamera: () -> Unit,
    onPhoto: (Note) -> Unit,
    onOpen: (focus: Boolean) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    var focus by rememberSaveable { mutableStateOf(true) }
    KairosFormScreen(
        title = stringResource(R.string.review_title),
        save = stringResource(R.string.notes_open_notebook),
        ready = true,
        changed = false,
        onSave = { onOpen(focus) },
        onClose = onClose,
        modifier = modifier,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (state.date == state.today) {
                    stringResource(R.string.review_photos_today)
                } else {
                    stringResource(R.string.review_photos_of, LocalResources.current.longDate(state.date))
                },
                color = colors.onSurfaceVariant,
                style = KairosTheme.type.data,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
                itemsIndexed(state.photos, key = { _, note -> note.id }) { index, note ->
                    PhotoCell(note.file, files, stringResource(R.string.notes_photo, index + 1), Modifier.width(PhotoWidth)) { onPhoto(note) }
                }
                item(key = "add") { AddPhoto(onCamera) }
            }
        }
        KairosTextArea(stringResource(R.string.review_remember), text, onWrite, MAX_DRAFT_LENGTH)
        Box(
            Modifier
                .elevated(KairosTheme.shapes.card, colors.surface)
                .padding(start = 18.dp, top = 5.dp, end = 16.dp, bottom = 5.dp),
        ) {
            KairosSwitchRow(stringResource(R.string.review_focus), focus, { focus = it })
        }
        PendingNotice(state.pending)
        NotesNotice(stringResource(R.string.review_copy_notice))
    }
}

/** Faltan apuntes por subir, pero se puede continuar. */
@Composable
internal fun PendingNotice(count: Int) {
    if (count > 0) NotesNotice(pluralStringResource(R.plurals.review_pending, count, count))
}

@Composable
private fun AddPhoto(onClick: () -> Unit) {
    val description = stringResource(R.string.notes_take_photo)
    val colors = KairosTheme.colors
    Box(
        Modifier
            .width(PhotoWidth)
            .aspectRatio(CELL_RATIO)
            .pressable(KairosTheme.shapes.tab, colors.surface, Touch.SHRINK, flat = true, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(22.dp), tint = colors.onSurfaceVariant)
    }
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun ReviewScreenPreview() = KairosTheme {
    ReviewScreen(previewReview(3), "Vimos qué es la cadena de custodia y por qué no se trabaja sobre la evidencia original.", {}, null, {}, {}, {}, {})
}

@Preview(widthDp = 360, heightDp = 1100, fontScale = 2f)
@Composable
private fun ReviewScreenLargeFontPreview() = KairosTheme(light = true) {
    ReviewScreen(previewReview(0).copy(pending = 2), "", {}, null, {}, {}, {}, {})
}

private fun previewReview(photos: Int) = LocalDate.of(2027, 1, 14).let { today ->
    ReviewUiState(
        Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE),
        today,
        today,
        List(photos) { Note(it.toLong(), 1, NoteKind.CLASS, today, "", NoteType.PHOTO, null, UploadState.READY) },
        pending = 0,
        notebook = null,
    )
}
