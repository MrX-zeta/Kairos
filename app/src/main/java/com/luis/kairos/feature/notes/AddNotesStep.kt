package com.luis.kairos.feature.notes

import android.text.format.Formatter
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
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
import com.luis.kairos.R
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosCalendar
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosMenu
import com.luis.kairos.core.designsystem.KairosMenuItem
import com.luis.kairos.core.designsystem.KairosRow
import com.luis.kairos.core.designsystem.KairosSubjectField
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.SubjectMenu
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.dateText
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.shown
import com.luis.kairos.core.designsystem.weekText
import com.luis.kairos.core.notes.MAX_FILES
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.Refusal
import com.luis.kairos.core.notes.RefusedFile
import java.time.LocalDate

/** Paso 1: lo que se agrega, de qué materia es y dónde se guarda. Ya guardado, solo se ve. */
@Composable
internal fun AddNotesStep(
    state: NewNotesUiState,
    files: NoteFiles?,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onChooseFile: () -> Unit,
    onRemove: (NewNote) -> Unit,
    onChange: ((NewNotesForm) -> NewNotesForm) -> Unit,
    onAddSubject: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (photos, documents) = state.files.partition { it.type == NoteType.PHOTO }
    val remove = if (state.saved) null else onRemove
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (documents.isNotEmpty()) {
            Text(
                pluralStringResource(R.plurals.notes_files, documents.size, documents.size),
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = KairosTheme.colors.onSurface,
                style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
            )
            documents.forEach { key(it.file) { FileRow(it, remove) } }
        }
        if (photos.isNotEmpty()) Photos(photos, files, remove)
        RefusedFiles(state.refused)
        if (!state.saved && (photos.isNotEmpty() || state.files.isEmpty() && !state.working)) {
            Row(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
                if (photos.isEmpty()) {
                    MoreButton(stringResource(R.string.notes_take_photo), onCamera, Modifier.weight(1f))
                    MoreButton(stringResource(R.string.notes_choose_file), onChooseFile, Modifier.weight(1f))
                } else {
                    MoreButton(stringResource(R.string.notes_photo_another), onCamera, Modifier.weight(1f))
                    MoreButton(stringResource(R.string.notes_photo_gallery), onGallery, Modifier.weight(1f))
                }
            }
        }
        SubjectChoice(state, onSelect = { subject -> onChange { it.copy(subjectId = subject.id) } }, onAddSubject)
        when {
            state.saved -> Text(
                stringResource(R.string.notes_saved_in, shown(placeText(state))),
                color = KairosTheme.colors.onSurfaceVariant,
                style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal),
            )
            state.unsaved -> SaveIn(state) { date, kind -> onChange { it.copy(date = date, kind = kind) } }
        }
    }
}

@Composable
private fun Photos(photos: List<NewNote>, files: NoteFiles?, onRemove: ((NewNote) -> Unit)?) {
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val columns = noteColumns()
    Column(verticalArrangement = gap) {
        photos.withIndex().chunked(columns).forEach { row ->
            Row(horizontalArrangement = gap) {
                row.forEach { (index, photo) ->
                    key(photo.file) {
                        val name = stringResource(R.string.notes_photo, index + 1)
                        Column(Modifier.weight(1f)) {
                            PhotoCell(photo.file, files, name)
                            if (onRemove != null) {
                                KairosTextButton(
                                    stringResource(R.string.notes_remove),
                                    { onRemove(photo) },
                                    Modifier.fillMaxWidth(),
                                    description = stringResource(R.string.notes_remove_named, name),
                                )
                            }
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FileRow(note: NewNote, onRemove: ((NewNote) -> Unit)?) {
    val colors = KairosTheme.colors
    val name = fileName(note.name, note.type)
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .elevated(KairosTheme.shapes.card, colors.surface)
            .padding(start = 18.dp, end = if (onRemove == null) 18.dp else 8.dp),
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
            asWritten = note.name != null,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
        )
        Text(
            Formatter.formatShortFileSize(LocalContext.current, note.size),
            color = colors.onSurfaceVariant,
            style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal),
        )
        if (onRemove != null) {
            KairosIconButton(R.drawable.ic_close, stringResource(R.string.notes_remove_named, name), { onRemove(note) }, size = 20.dp)
        }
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

@Composable
private fun SubjectChoice(state: NewNotesUiState, onSelect: (Subject) -> Unit, onAddSubject: () -> Unit) {
    val subject = state.subject
    if (state.subjects.isEmpty()) {
        KairosAddCard(stringResource(R.string.home_empty_title), stringResource(R.string.notes_needs_subject), onAddSubject)
    } else if (subject == null) {
        KairosSubjectField(
            state.subjects,
            selected = null,
            onSelect,
            error = if (state.showErrors) stringResource(R.string.subject_field_missing) else null,
        )
    } else {
        var open by rememberSaveable { mutableStateOf(false) }
        val schedule = subject.classTimes.takeIf { it.isNotEmpty() }?.let { weekText(it) }
        Box {
            if (state.saved) {
                SubjectBar(subject, schedule)
            } else {
                SubjectBar(subject, schedule, stringResource(R.string.fab_subject), R.drawable.ic_down) { open = true }
            }
            SubjectMenu(open, { open = false }, state.subjects, onSelect)
        }
    }
}

/** La clase que se propone, otra fecha o el temario. */
@Composable
private fun SaveIn(state: NewNotesUiState, onSelect: (LocalDate?, NoteKind) -> Unit) {
    val otherDate = stringResource(R.string.notes_other_date)
    var open by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    Box {
        KairosRow(stringResource(R.string.notes_save_in), placeText(state)) { open = true }
        KairosMenu(open, { open = false }) {
            KairosMenuItem(classText(state.proposed, state.today), { open = false; onSelect(null, NoteKind.CLASS) }) { MenuIcon(R.drawable.ic_book) }
            KairosMenuItem(otherDate, { open = false; picking = true }) { MenuIcon(R.drawable.ic_calendar) }
            KairosMenuItem(stringResource(R.string.notes_syllabus), { open = false; onSelect(null, NoteKind.SYLLABUS) }) { MenuIcon(R.drawable.ic_file) }
        }
    }
    if (picking) {
        Dialog({ picking = false }) {
            KairosCalendar(
                state.date,
                { picking = false; onSelect(it, NoteKind.CLASS) },
                // Las diapositivas a veces llegan antes que la clase.
                state.today.minusYears(1)..state.today.plusMonths(1),
                Modifier.semantics { paneTitle = otherDate },
            )
        }
    }
}

@Composable
private fun MenuIcon(@DrawableRes icon: Int) = Icon(painterResource(icon), contentDescription = null, Modifier.size(20.dp), tint = KairosTheme.colors.onSurface)

@Composable
private fun placeText(state: NewNotesUiState): String =
    if (state.kind == NoteKind.SYLLABUS) stringResource(R.string.notes_syllabus) else classText(state.date, state.today)

/** «Clase de hoy» o «Clase del jue 14 ene» */
@Composable
private fun classText(date: LocalDate, today: LocalDate): String =
    if (date == today) stringResource(R.string.notes_class_today) else stringResource(R.string.notes_class_of, dateText(date))

/** Los que no se agregaron, y por qué. */
@Composable
private fun RefusedFiles(refused: List<RefusedFile>) {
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
    val colors = KairosTheme.colors
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .elevated(KairosTheme.shapes.card, colors.surfaceContainerHigh)
            .padding(18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_alert), contentDescription = null, Modifier.size(22.dp), tint = colors.primaryText)
        Text(lines.joinToString("\n"), color = colors.onSurface, style = KairosTheme.type.support.copy(fontWeight = FontWeight.Normal))
    }
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun AddFilesPreview() = KairosTheme { AddNotesPreview(previewNotes) }

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun AddPhotosPreview() = KairosTheme(light = true) {
    AddNotesPreview(previewNotes.copy(files = List(3) { NewNote("$it", NoteType.PHOTO, null, 0) }, refused = emptyList()))
}

@Preview(widthDp = 360, heightDp = 1200, fontScale = 2f)
@Composable
private fun AddNotesLargeFontPreview() = KairosTheme { AddNotesPreview(previewNotes) }

@Composable
private fun AddNotesPreview(state: NewNotesUiState) =
    StudySteps(0, {}, stringResource(R.string.notes_save_continue), {}, {}) { AddNotesStep(state, null, {}, {}, {}, {}, {}, {}) }

private val previewNotes = Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE).let { subject ->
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
        proposed = LocalDate.of(2027, 1, 14),
        today = LocalDate.of(2027, 1, 15),
        kind = NoteKind.CLASS,
    )
}
