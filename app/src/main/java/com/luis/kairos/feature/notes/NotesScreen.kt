package com.luis.kairos.feature.notes

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosMenu
import com.luis.kairos.core.designsystem.KairosMenuItem
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosRow
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.designsystem.tertiaryText
import com.luis.kairos.core.designsystem.weekText
import com.luis.kairos.core.notes.NoteFiles
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Los apuntes de una materia. [onOpen] abre una foto en Kairos o un documento en el visor del teléfono. */
@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    files: NoteFiles,
    onCamera: (NoteKind) -> Unit,
    onFiles: (List<Uri>, NoteKind) -> Unit,
    onOpen: (Note) -> Unit,
    onOpenNotebook: (SubjectNotebook) -> Unit,
    onShare: (Subject, List<Note>) -> Unit,
    onReconnect: () -> Unit,
    onPrepare: () -> Unit,
    onNotice: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Al abrir y al volver de Gemini Notebook.
    LifecycleResumeEffect(viewModel) {
        viewModel.check()
        onPauseOrDispose {}
    }
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    // Android puede cerrar Kairos con el selector abierto: al volver, ya no se sabría para qué era.
    var kind by rememberSaveable { mutableStateOf(NoteKind.CLASS) }
    val chooseFiles = rememberFilePicker({ onFiles(it, kind) }, onNotice)
    val state = current ?: return
    val gone = state.subject == null
    LaunchedEffect(gone) { if (gone) onBack() }
    NotesScreen(
        state,
        files,
        onCamera,
        onChooseFile = { kind = it; chooseFiles() },
        onOpen,
        viewModel::delete,
        onPrepare,
        onBack,
        modifier,
    ) { strip ->
        val sent = viewModel.sent.collectAsStateWithLifecycle()
        NotebookStripRow(
            strip,
            sent::value,
            onOpen = state.notebook?.let { { onOpenNotebook(it) } },
            onShare = { state.subject?.let { onShare(it, state.syllabus + state.classes.values.flatten()) } },
            onReconnect,
            onRetry = viewModel::retry,
            onUploadAgain = viewModel::uploadAgain,
        )
    }
}

@Composable
internal fun NotesScreen(
    state: NotesUiState,
    files: NoteFiles?,
    onCamera: (NoteKind) -> Unit,
    onChooseFile: (NoteKind) -> Unit,
    onOpen: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    onPrepare: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    strip: @Composable (NotebookStrip) -> Unit = { NotebookStripRow(it, { null }, {}, {}, {}, {}, {}) },
) {
    val subject = state.subject ?: return
    val margin = KairosTheme.spacing.screenMargin
    val gap = KairosTheme.spacing.betweenCards
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    var listed by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(stringResource(R.string.notes_title), onBack, back = true)
        LazyVerticalGrid(
            GridCells.Fixed(noteColumns()),
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = margin, top = 4.dp, end = margin, bottom = margin),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            val cells = { notes: List<Note> ->
                itemsIndexed(notes, key = { _, note -> note.id }, contentType = { _, note -> note.type == NoteType.PHOTO }) { index, note ->
                    NoteCell(note, index + 1, files, { onOpen(note) }, { deleting = note.id }, Modifier.cellMotion(this))
                }
            }
            wide("subject") { SubjectBar(subject, subject.classTimes.takeIf { it.isNotEmpty() }?.let { weekText(it) }) }
            state.strip?.let { wide("notebook") { strip(it) } }
            wide("syllabus") {
                SyllabusRow(
                    state.syllabus,
                    listed,
                    onList = { listed = !listed },
                    onCamera = { onCamera(NoteKind.SYLLABUS) },
                    onChooseFile = { onChooseFile(NoteKind.SYLLABUS) },
                    onOpen,
                    onDelete = { deleting = it.id },
                )
            }
            if (listed && state.syllabus.size > 1) cells(state.syllabus)
            if (state.classes.isEmpty()) {
                wide("empty") {
                    Invitation(R.drawable.ic_camera, stringResource(R.string.notes_empty_title), stringResource(R.string.notes_empty_text))
                }
            }
            state.classes.forEach { (date, notes) ->
                wide(date.toEpochDay().toString()) {
                    Text(
                        dayText(date, state.today),
                        Modifier
                            .padding(top = 4.dp)
                            .semantics { heading() },
                        color = KairosTheme.colors.onSurface,
                        style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                cells(notes)
            }
        }
        Column(Modifier.padding(start = margin, end = margin, bottom = gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            if (state.classes.isEmpty()) {
                KairosButton(stringResource(R.string.notes_take_photo), { onCamera(NoteKind.CLASS) })
                KairosButton(stringResource(R.string.notes_choose_file), { onChooseFile(NoteKind.CLASS) }, secondary = true)
                // Sin apuntes también se repasa: con lo que se recuerda.
                KairosTextButton(stringResource(R.string.study_title), onPrepare, Modifier.fillMaxWidth())
            } else {
                NotesActions({ onCamera(NoteKind.CLASS) }, { onChooseFile(NoteKind.CLASS) }, onPrepare)
            }
        }
    }
    state.notes.find { it.id == deleting }?.let { note ->
        DeleteDialog(onConfirm = { deleting = null; onDelete(note) }, onDismiss = { deleting = null })
    }
}

@Composable
internal fun DeleteDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) = KairosDialog(
    stringResource(R.string.notes_delete_title),
    stringResource(R.string.notes_delete_text),
    stringResource(R.string.swipe_delete),
    onConfirm,
    onDismiss,
)

/** A todo lo ancho, con 12 dp hasta lo que sigue: entre celdas hay 8. */
private fun LazyGridScope.wide(key: String, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key, span = { GridItemSpan(maxLineSpan) }, contentType = "wide") {
        Box(Modifier.cellMotion(this).padding(bottom = 4.dp)) { content() }
    }

/** Al agregar o borrar, igual que las filas de una lista. */
@Composable
private fun Modifier.cellMotion(scope: LazyGridItemScope): Modifier = with(scope) {
    animateItem(
        fadeInSpec = KairosMotion.itemEnter,
        placementSpec = KairosMotion.travel(),
        fadeOutSpec = KairosMotion.itemExit,
    )
}

/** Vacío ofrece agregarlo; con uno, lo abre; con varios, los muestra debajo. */
@Composable
private fun SyllabusRow(
    notes: List<Note>,
    listed: Boolean,
    onList: () -> Unit,
    onCamera: () -> Unit,
    onChooseFile: () -> Unit,
    onOpen: (Note) -> Unit,
    onDelete: (Note) -> Unit,
) {
    val label = stringResource(R.string.notes_syllabus)
    val only = notes.singleOrNull()
    if (notes.isEmpty()) {
        var choosing by rememberSaveable { mutableStateOf(false) }
        val icon = @Composable { id: Int -> Icon(painterResource(id), contentDescription = null, Modifier.size(20.dp), tint = KairosTheme.colors.onSurface) }
        KairosRow(label, stringResource(R.string.suggestion_add)) { choosing = true }
        KairosMenu(choosing, { choosing = false }) {
            KairosMenuItem(stringResource(R.string.notes_take_photo), { choosing = false; onCamera() }) { icon(R.drawable.ic_camera) }
            KairosMenuItem(stringResource(R.string.notes_choose_file), { choosing = false; onChooseFile() }) { icon(R.drawable.ic_file) }
        }
    } else if (only != null) {
        KairosRow(
            label,
            if (only.type == NoteType.PHOTO) stringResource(R.string.notes_photo, 1) else fileName(only.name, only.type),
            Modifier.describe(only.mark),
            only.mark?.icon ?: R.drawable.ic_right,
            onLongClickLabel = stringResource(R.string.swipe_delete),
            onLongClick = { onDelete(only) },
        ) { onOpen(only) }
    } else {
        KairosRow(
            label,
            pluralStringResource(R.plurals.notes_files, notes.size, notes.size),
            Modifier.semantics { if (listed) collapse { onList(); true } else expand { onList(); true } },
            if (listed) R.drawable.ic_down else R.drawable.ic_right,
        ) { onList() }
    }
}

/** Lo que hay que saber de un apunte que no está en el cuaderno. */
private enum class Mark(@param:StringRes val text: Int, @param:DrawableRes val icon: Int) {
    FAILED(R.string.notes_not_uploaded, R.drawable.ic_alert),
    REMOVED(R.string.notes_only_phone, R.drawable.ic_cloud_off),
}

private val Note.mark: Mark?
    get() = when (upload) {
        UploadState.FAILED -> Mark.FAILED
        UploadState.REMOVED -> Mark.REMOVED
        else -> null
    }

@Composable
private fun Modifier.describe(mark: Mark?): Modifier {
    val text = stringResource(mark?.text ?: return this)
    return semantics { stateDescription = text }
}

@Composable
private fun NoteCell(note: Note, number: Int, files: NoteFiles?, onOpen: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val delete = stringResource(R.string.swipe_delete)
    val mark = note.mark
    Box(modifier) {
        val cell = Modifier.describe(mark)
        if (note.type == NoteType.PHOTO) {
            PhotoCell(note.file, files, stringResource(R.string.notes_photo, number), cell, delete, onDelete, onOpen)
        } else {
            FileCell(note.type, note.name ?: stringResource(R.string.notes_unnamed), cell, delete, onDelete, onOpen)
        }
        if (mark != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(28.dp)
                    .background(KairosTheme.colors.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(mark.icon),
                    contentDescription = null,
                    Modifier.size(18.dp),
                    tint = if (mark == Mark.FAILED) KairosTheme.colors.tertiaryText else KairosTheme.colors.onSurface,
                )
            }
        }
    }
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun NotesScreenPreview() = KairosTheme { NotesScreen(previewNotes, null, {}, {}, {}, {}, {}, {}) }

@Preview(widthDp = 360, heightDp = 800, fontScale = 2f)
@Composable
private fun NotesScreenLargeFontPreview() = KairosTheme(light = true) {
    NotesScreen(NotesUiState(previewNotes.subject, emptyList(), previewNotes.today), null, {}, {}, {}, {}, {}, {})
}

private val previewNotes: NotesUiState = LocalDate.of(2027, 1, 14).let { today ->
    val times = listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY).map { ClassTime(it, LocalTime.of(10, 0), LocalTime.of(12, 0)) }
    val types = listOf(NoteType.PDF, NoteType.PHOTO, NoteType.PHOTO, NoteType.PHOTO)
    val syllabus = Note(9, 1, NoteKind.SYLLABUS, today, "", NoteType.PDF, "Unidades 1 a 4", UploadState.READY)
    NotesUiState(
        Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE, classTimes = times),
        types.mapIndexed { index, type ->
            Note(index.toLong(), 1, NoteKind.CLASS, today.minusDays(index / 3 * 2L), "", type, "Unidad 2, evidencia digital", UploadState.READY)
        } + syllabus,
        today,
        strip = NotebookStrip.Ready(5, null),
    )
}
