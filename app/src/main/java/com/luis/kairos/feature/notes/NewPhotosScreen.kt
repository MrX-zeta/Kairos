package com.luis.kairos.feature.notes

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.dateText
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.NoteFiles
import java.time.LocalDate

/** Abre la cámara al entrar. Si se sale de ella sin tomar ninguna, quedan «Tomar otra» y «Elegir fotos». */
@Composable
fun NewPhotosScreen(
    viewModel: NewNotesViewModel,
    files: NoteFiles,
    onNotice: (String) -> Unit,
    onSaved: (subjectId: Long, kind: NoteKind) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val camera = rememberLauncherForActivityResult(TakePicture(), viewModel::onPhoto)
    val gallery = rememberLauncherForActivityResult(PickMultipleVisualMedia()) { viewModel.add(it) }
    val takePhoto = {
        try {
            camera.launch(viewModel.newPhoto())
        } catch (_: ActivityNotFoundException) {
            viewModel.onPhoto(false)
            onNotice(resources.getString(R.string.notes_no_app))
        }
    }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!opened) {
            opened = true
            takePhoto()
        }
    }
    val state = current ?: return
    state.savedTo?.let { LaunchedEffect(it) { onSaved(it, state.kind) } }
    NewPhotosScreen(
        state,
        files,
        takePhoto,
        onChoose = { gallery.launch(PickVisualMediaRequest(ImageOnly)) },
        viewModel::remove,
        viewModel::save,
        onClose = { viewModel.discard(); onClose() },
        modifier,
    )
}

@Composable
internal fun NewPhotosScreen(
    state: NewNotesUiState,
    files: NoteFiles?,
    onTakeAnother: () -> Unit,
    onChoose: () -> Unit,
    onRemove: (NewNote) -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    KairosFormScreen(
        title = stringResource(R.string.notes_photos_title),
        save = stringResource(R.string.notes_photos_done),
        ready = state.ready,
        changed = state.files.isNotEmpty() || state.working,
        onSave = onSave,
        onClose = onClose,
        modifier = modifier,
        working = state.working,
        discard = stringResource(R.string.notes_discard_text),
    ) {
        Text(
            if (state.kind == NoteKind.CLASS) {
                stringResource(R.string.notes_photos_day, state.subject?.name.orEmpty(), dateText(state.date))
            } else {
                stringResource(R.string.notes_photos_syllabus, state.subject?.name.orEmpty())
            },
            color = KairosTheme.colors.onSurface,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
        )
        if (state.files.isNotEmpty()) {
            val columns = noteColumns()
            Column(verticalArrangement = gap) {
                state.files.withIndex().chunked(columns).forEach { row ->
                    Row(horizontalArrangement = gap) {
                        row.forEach { (index, photo) ->
                            key(photo.file) {
                                val name = stringResource(R.string.notes_photo, index + 1)
                                Column(Modifier.weight(1f)) {
                                    PhotoCell(photo.file, files, name)
                                    KairosTextButton(
                                        stringResource(R.string.notes_remove),
                                        { onRemove(photo) },
                                        Modifier.fillMaxWidth(),
                                        description = stringResource(R.string.notes_remove_named, name),
                                    )
                                }
                            }
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        RefusedFiles(state.refused)
        Row(horizontalArrangement = gap) {
            MoreButton(stringResource(R.string.notes_photo_another), onTakeAnother, Modifier.weight(1f))
            MoreButton(stringResource(R.string.notes_photo_gallery), onChoose, Modifier.weight(1f))
        }
        if (state.files.isNotEmpty()) NotesNotice(stringResource(R.string.notes_photos_notice))
    }
}

@Composable
private fun MoreButton(text: String, onClick: () -> Unit, modifier: Modifier) = Box(
    modifier
        .heightIn(min = 52.dp)
        .pressable(KairosTheme.shapes.control, KairosTheme.colors.surface, Touch.SHRINK, flat = true, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
) {
    FittedText(text, KairosTheme.type.support.copy(fontWeight = FontWeight.SemiBold), KairosTheme.colors.onSurface)
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun NewPhotosPreview() = KairosTheme { NewPhotosScreen(previewPhotos, null, {}, {}, {}, {}, {}) }

@Preview(widthDp = 360, heightDp = 800, fontScale = 2f)
@Composable
private fun NewPhotosLargeFontPreview() = KairosTheme(light = true) { NewPhotosScreen(previewPhotos, null, {}, {}, {}, {}, {}) }

private val previewPhotos = NewNotesUiState(
    files = List(3) { NewNote("$it", NoteType.PHOTO, null, 0) },
    refused = emptyList(),
    working = false,
    subjects = emptyList(),
    subject = Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE),
    date = LocalDate.of(2027, 1, 14),
    today = LocalDate.of(2027, 1, 14),
    kind = NoteKind.CLASS,
)
