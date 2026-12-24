package com.luis.kairos.feature.notes

import android.text.format.Formatter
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosCalendar
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosSegmented
import com.luis.kairos.core.designsystem.KairosSubjectField
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.notes.MAX_FILES
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.Refusal
import com.luis.kairos.core.notes.RefusedFile
import java.time.LocalDate

/** Los archivos elegidos en Kairos o que llegan por «Compartir». Nada se guarda hasta tocar «Guardar». */
@Composable
fun SaveNotesScreen(
    viewModel: NewNotesViewModel,
    onAddSubject: () -> Unit,
    onSaved: (subjectId: Long, kind: NoteKind) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val state = current ?: return
    state.savedTo?.let { LaunchedEffect(it) { onSaved(it, state.kind) } }
    SaveNotesScreen(
        state,
        viewModel::change,
        viewModel::remove,
        viewModel::save,
        onAddSubject,
        onClose = { viewModel.discard(); onClose() },
        modifier,
    )
}

@Composable
internal fun SaveNotesScreen(
    state: NewNotesUiState,
    onChange: ((NewNotesForm) -> NewNotesForm) -> Unit,
    onRemove: (NewNote) -> Unit,
    onSave: () -> Unit,
    onAddSubject: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    KairosFormScreen(
        title = stringResource(R.string.notes_save_title),
        save = stringResource(R.string.notes_save),
        ready = state.ready,
        changed = state.files.isNotEmpty() || state.working,
        onSave = onSave,
        onClose = onClose,
        modifier = modifier,
        working = state.working,
        discard = stringResource(R.string.notes_discard_text),
    ) {
        Text(
            pluralStringResource(R.plurals.notes_files, state.files.size, state.files.size),
            Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = KairosTheme.colors.onSurface,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
        )
        if (state.files.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
                state.files.forEach { key(it.file) { FileRow(it, onRemove = { onRemove(it) }) } }
            }
        }
        RefusedFiles(state.refused)
        if (state.subjects.isEmpty()) {
            KairosAddCard(stringResource(R.string.home_empty_title), stringResource(R.string.notes_needs_subject), onAddSubject)
        } else {
            KairosSubjectField(
                state.subjects,
                state.subject,
                { subject -> onChange { it.copy(subjectId = subject.id) } },
                error = if (state.showErrors && state.subject == null) stringResource(R.string.subject_field_missing) else null,
            )
        }
        // El temario es de todo el curso: no lleva fecha.
        if (state.kind == NoteKind.CLASS) ClassRow(state) { date -> onChange { it.copy(date = date) } }
        KairosSegmented(
            listOf(stringResource(R.string.notes_classes), stringResource(R.string.notes_syllabus)),
            state.kind.ordinal,
            onSelect = { index -> onChange { it.copy(kind = NoteKind.entries[index]) } },
        )
        NotesNotice(stringResource(R.string.notes_save_notice))
    }
}

@Composable
private fun FileRow(note: NewNote, onRemove: () -> Unit) {
    val colors = KairosTheme.colors
    val name = (note.name ?: stringResource(R.string.notes_unnamed)).let {
        if (note.type == NoteType.PHOTO) it else "$it.${note.type.name.lowercase()}"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .elevated(KairosTheme.shapes.card, colors.surface)
            .padding(start = 18.dp, end = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            name,
            Modifier
                .weight(1f)
                .padding(vertical = 8.dp),
            color = colors.onSurface,
            overflow = TextOverflow.Ellipsis,
            maxLines = if (KairosTheme.largeFont) 2 else 1,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
        )
        Text(
            Formatter.formatShortFileSize(LocalContext.current, note.size),
            color = colors.onSurfaceVariant,
            style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal),
        )
        KairosIconButton(R.drawable.ic_close, stringResource(R.string.notes_remove_named, name), onRemove, size = 20.dp)
    }
}

@Composable
private fun ClassRow(state: NewNotesUiState, onSelect: (LocalDate) -> Unit) {
    val colors = KairosTheme.colors
    val label = stringResource(R.string.notes_class)
    var picking by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(KairosTheme.shapes.card, colors.surface, Touch.TONE) { picking = true }
            .padding(horizontal = 18.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f), color = colors.onSurface, style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium))
        Text(dayText(state.date, state.today), color = colors.onSurfaceVariant, style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal))
        Icon(painterResource(R.drawable.ic_right), contentDescription = null, Modifier.size(20.dp), tint = colors.onSurfaceVariant)
    }
    if (picking) {
        Dialog({ picking = false }) {
            KairosCalendar(
                state.date,
                { picking = false; onSelect(it) },
                // Las diapositivas a veces llegan antes que la clase.
                state.today.minusYears(1)..state.today.plusMonths(1),
                Modifier.semantics { paneTitle = label },
            )
        }
    }
}

/** Lo que conviene revisar antes de guardar. */
@Composable
internal fun NotesNotice(text: String, modifier: Modifier = Modifier) = Row(
    modifier
        .fillMaxWidth()
        .elevated(KairosTheme.shapes.card, KairosTheme.colors.surfaceContainerHigh)
        .padding(18.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val colors = KairosTheme.colors
    Icon(painterResource(R.drawable.ic_alert), contentDescription = null, Modifier.size(22.dp), tint = colors.primaryText)
    Text(text, color = colors.onSurface, style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal))
}

/** Los que no se agregaron, y por qué. */
@Composable
internal fun RefusedFiles(refused: List<RefusedFile>) {
    if (refused.isEmpty()) return
    val lines = refused.map { file ->
        val name = file.name ?: stringResource(R.string.notes_unnamed)
        when (file.cause) {
            Refusal.TOO_BIG -> stringResource(R.string.notes_too_big, name)
            Refusal.NOT_SUPPORTED -> stringResource(R.string.notes_not_supported, name)
            Refusal.UNREADABLE -> stringResource(R.string.notes_unreadable, name)
            Refusal.BAD_PHOTO -> stringResource(R.string.notes_photo_failed)
            Refusal.TOO_MANY -> stringResource(R.string.notes_too_many, MAX_FILES)
        }
    }
    NotesNotice(lines.joinToString("\n"), Modifier.semantics { liveRegion = LiveRegionMode.Polite })
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun SaveNotesPreview() = KairosTheme { SaveNotesScreen(previewState, {}, {}, {}, {}, {}) }

@Preview(widthDp = 360, heightDp = 800, fontScale = 2f)
@Composable
private fun SaveNotesLargeFontPreview() = KairosTheme(light = true) { SaveNotesScreen(previewState, {}, {}, {}, {}, {}) }

private val previewState = Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE).let { subject ->
    NewNotesUiState(
        files = listOf(
            NewNote("a", NoteType.PDF, "Unidad 2, evidencia digital", 4_200_000),
            NewNote("b", NoteType.PPTX, "Cadena de custodia", 11_800_000),
        ),
        refused = listOf(RefusedFile("Tarea.docx", Refusal.NOT_SUPPORTED)),
        working = false,
        subjects = listOf(subject),
        subject = subject,
        date = LocalDate.of(2027, 1, 14),
        today = LocalDate.of(2027, 1, 14),
        kind = NoteKind.CLASS,
    )
}
