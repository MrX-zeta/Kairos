package com.luis.kairos.feature.notes

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments
import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSegmented
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosTextButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.container
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.onSubject
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.tertiaryText
import com.luis.kairos.core.designsystem.weekText
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.PICKER_TYPES
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Los apuntes de una materia. [onOpen] abre una foto en Kairos o un documento en el visor del teléfono. */
@Composable
fun NotesScreen(
    viewModel: NotesViewModel,
    files: NoteFiles,
    kind: NoteKind,
    onSelectKind: (NoteKind) -> Unit,
    onEdit: () -> Unit,
    onCamera: () -> Unit,
    onFiles: (List<Uri>) -> Unit,
    onOpen: (Note) -> Unit,
    onOpenNotebook: (SubjectNotebook) -> Unit,
    onShare: (Subject, List<Note>) -> Unit,
    onReconnect: () -> Unit,
    onReview: () -> Unit,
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
    val state = current ?: return
    // Se borró desde el lápiz.
    val gone = state.subject == null
    LaunchedEffect(gone) { if (gone) onBack() }
    val resources = LocalResources.current
    val picker = rememberLauncherForActivityResult(OpenMultipleDocuments()) { if (it.isNotEmpty()) onFiles(it) }
    NotesScreen(
        state,
        files,
        kind,
        onSelectKind,
        onEdit,
        onCamera,
        onChooseFile = {
            try {
                picker.launch(PICKER_TYPES)
            } catch (_: ActivityNotFoundException) {
                onNotice(resources.getString(R.string.notes_no_app))
            }
        },
        onOpen,
        viewModel::delete,
        onReview,
        onPrepare,
        onBack,
        modifier,
    ) { strip ->
        val sent = viewModel.sent.collectAsStateWithLifecycle()
        NotebookStripRow(
            strip,
            sent::value,
            onOpen = state.notebook?.let { { onOpenNotebook(it) } },
            onShare = { state.subject?.let { onShare(it, state.shown(kind)) } },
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
    kind: NoteKind,
    onSelectKind: (NoteKind) -> Unit,
    onEdit: () -> Unit,
    onCamera: () -> Unit,
    onChooseFile: () -> Unit,
    onOpen: (Note) -> Unit,
    onDelete: (Note) -> Unit,
    onReview: () -> Unit,
    onPrepare: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    strip: @Composable (NotebookStrip) -> Unit = { NotebookStripRow(it, { null }, {}, {}, {}, {}, {}) },
) {
    val subject = state.subject ?: return
    val margin = KairosTheme.spacing.screenMargin
    val gap = KairosTheme.spacing.betweenCards
    val empty = state.shown(kind).isEmpty()
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(stringResource(R.string.notes_title), onBack, back = true) {
            KairosIconButton(R.drawable.ic_edit, stringResource(R.string.subject_edit_title), onEdit, size = 22.dp)
        }
        LazyVerticalGrid(
            GridCells.Fixed(noteColumns()),
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = margin, top = 4.dp, end = margin, bottom = margin),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            wide("subject") { SubjectBar(subject) }
            wide("kinds") {
                KairosSegmented(
                    listOf(stringResource(R.string.notes_classes), stringResource(R.string.notes_syllabus)),
                    kind.ordinal,
                    onSelect = { onSelectKind(NoteKind.entries[it]) },
                    Modifier.padding(vertical = gap),
                )
            }
            // Sin conectar se comparte lo que se ve: en una pestaña vacía no hay nada.
            state.strip?.takeUnless { empty && it == NotebookStrip.Unconnected }?.let { wide("notebook") { Box(Modifier.cellMotion(this).padding(bottom = if (kind == NoteKind.SYLLABUS) gap else 0.dp)) { strip(it) } } }
            val cells: LazyGridScope.(List<Note>) -> Unit = { notes ->
                itemsIndexed(notes, key = { _, note -> note.id }, contentType = { _, note -> note.type == NoteType.PHOTO }) { index, note ->
                    NoteCell(note, index + 1, files, { onOpen(note) }, { deleting = note.id }, Modifier.cellMotion(this))
                }
            }
            when {
                empty -> wide("empty $kind") { EmptyNotes(kind, Modifier.cellMotion(this)) }
                kind == NoteKind.SYLLABUS -> cells(state.syllabus)
                else -> state.classes.forEach { (date, notes) ->
                    wide(date.toEpochDay().toString()) {
                        Text(
                            dayText(date, state.today),
                            Modifier
                                .cellMotion(this)
                                .padding(top = gap)
                                .semantics { heading() },
                            color = KairosTheme.colors.onSurface,
                            style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    cells(notes)
                }
            }
        }
        Column(Modifier.padding(start = margin, end = margin, bottom = gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            val review = stringResource(R.string.review_title)
            val prepare = stringResource(R.string.prepare_title)
            if (empty) {
                KairosButton(stringResource(R.string.notes_take_photo), onCamera)
                KairosButton(stringResource(R.string.notes_choose_file), onChooseFile, secondary = true)
                // Sin apuntes también se repasa: con lo que se recuerda.
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    KairosTextButton(review, onReview, Modifier.weight(1f))
                    KairosTextButton(prepare, onPrepare, Modifier.weight(1f))
                }
            } else {
                // Con letra grande no cabe al lado: partía las palabras.
                val below = KairosTheme.largeFont
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    AddButton(R.drawable.ic_camera, stringResource(R.string.notes_take_photo), onCamera)
                    AddButton(R.drawable.ic_file, stringResource(R.string.notes_choose_file), onChooseFile)
                    if (!below) KairosButton(review, onReview, Modifier.weight(1f))
                }
                if (below) KairosButton(review, onReview)
                KairosTextButton(prepare, onPrepare, Modifier.fillMaxWidth())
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

private fun LazyGridScope.wide(key: String, content: @Composable LazyGridItemScope.() -> Unit) =
    item(key, span = { GridItemSpan(maxLineSpan) }, contentType = "wide", content = content)

/** Al cambiar de pestaña o borrar, igual que las filas de una lista. */
@Composable
private fun Modifier.cellMotion(scope: LazyGridItemScope): Modifier = with(scope) {
    animateItem(
        fadeInSpec = KairosMotion.itemEnter,
        placementSpec = KairosMotion.travel(),
        fadeOutSpec = KairosMotion.itemExit,
    )
}

@Composable
private fun SubjectBar(subject: Subject) {
    val ink = subject.color.ink
    val type = KairosTheme.type
    Row(
        Modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, subject.color.container)
            .padding(KairosTheme.spacing.screenMargin),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // El símbolo repite el nombre: TalkBack no lo lee.
        Text(subject.symbol, Modifier.clearAndSetSemantics {}, color = ink, softWrap = false, style = type.symbol)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(subject.name, color = KairosTheme.colors.onSubject, style = type.title)
            if (subject.classTimes.isNotEmpty()) Text(weekText(subject.classTimes), color = ink, style = type.data)
        }
    }
}

@Composable
private fun NoteCell(note: Note, number: Int, files: NoteFiles?, onOpen: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val delete = stringResource(R.string.swipe_delete)
    val failed = note.upload == UploadState.FAILED
    val mark = when (note.upload) {
        UploadState.FAILED -> R.string.notes_not_uploaded
        UploadState.REMOVED -> R.string.notes_only_phone
        else -> null
    }?.let { stringResource(it) }
    Box(modifier) {
        val cell = if (mark != null) Modifier.semantics { stateDescription = mark } else Modifier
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
                    painterResource(if (failed) R.drawable.ic_alert else R.drawable.ic_cloud_off),
                    contentDescription = null,
                    Modifier.size(18.dp),
                    tint = if (failed) KairosTheme.colors.tertiaryText else KairosTheme.colors.onSurface,
                )
            }
        }
    }
}

/** Invita a agregar los primeros. */
@Composable
private fun EmptyNotes(kind: NoteKind, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val classes = kind == NoteKind.CLASS
    Column(
        modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surface)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(56.dp)
                .background(colors.surfaceContainerHigh, KairosTheme.shapes.group),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(24.dp), tint = colors.primaryText)
        }
        Text(
            stringResource(if (classes) R.string.notes_empty_classes_title else R.string.notes_empty_syllabus_title),
            Modifier.semantics { heading() },
            color = colors.onSurface,
            textAlign = TextAlign.Center,
            style = KairosTheme.type.dialogTitle,
        )
        Text(
            stringResource(if (classes) R.string.notes_empty_classes_text else R.string.notes_empty_syllabus_text),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = KairosTheme.type.body,
        )
    }
}

@Composable
private fun AddButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .size(64.dp)
            .pressable(KairosTheme.shapes.card, colors.surfaceContainerHigh, Touch.SHRINK, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = null, Modifier.size(22.dp), tint = colors.onSurface)
    }
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun NotesScreenPreview() = KairosTheme {
    NotesScreen(previewNotes, null, NoteKind.CLASS, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

@Preview(widthDp = 360, heightDp = 800, fontScale = 2f)
@Composable
private fun NotesScreenLargeFontPreview() = KairosTheme(light = true) {
    NotesScreen(previewNotes, null, NoteKind.SYLLABUS, {}, {}, {}, {}, {}, {}, {}, {}, {})
}

private val previewNotes: NotesUiState = LocalDate.of(2027, 1, 14).let { today ->
    val times = listOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY).map { ClassTime(it, LocalTime.of(10, 0), LocalTime.of(12, 0)) }
    val types = listOf(NoteType.PDF, NoteType.PHOTO, NoteType.PHOTO, NoteType.PHOTO)
    NotesUiState(
        Subject(1, "Informática forense", "If", SubjectColor.TURQUOISE, classTimes = times),
        types.mapIndexed { index, type ->
            Note(index.toLong(), 1, NoteKind.CLASS, today.minusDays(index / 3 * 2L), "", type, "Unidad 2, evidencia digital", UploadState.WAITING)
        },
        today,
    )
}
