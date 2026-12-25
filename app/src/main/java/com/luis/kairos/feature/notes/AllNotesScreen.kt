package com.luis.kairos.feature.notes

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.CellGrid
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.SubjectCell
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.designsystem.hoursText
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime

/** La pestaña Apuntes: arriba, la clase de la que se viene; abajo, todas las materias. */
@Composable
fun AllNotesScreen(
    viewModel: AllNotesViewModel,
    onAddSubject: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onCamera: (Long) -> Unit,
    onFiles: (List<Uri>, Long) -> Unit,
    onPrepare: (Long) -> Unit,
    onNotice: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    // Mientras se elige puede empezar otra clase: el archivo es de la que se tocó.
    var choosingFor by rememberSaveable { mutableLongStateOf(0) }
    val chooseFiles = rememberFilePicker({ onFiles(it, choosingFor) }, onNotice)
    val state = current ?: return
    AllNotesScreen(state, onAddSubject, onOpenSubject, onCamera, { choosingFor = it; chooseFiles() }, onPrepare, modifier)
}

@Composable
internal fun AllNotesScreen(
    state: AllNotesUiState,
    onAddSubject: () -> Unit,
    onOpenSubject: (Long) -> Unit,
    onCamera: (Long) -> Unit,
    onChooseFile: (Long) -> Unit,
    onPrepare: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = KairosTheme.spacing.screenMargin
    val open = stringResource(R.string.notes_open_subject)
    Column(modifier.fillMaxSize()) {
        Box(Modifier.heightIn(min = 56.dp).padding(horizontal = margin), contentAlignment = Alignment.CenterStart) {
            Text(
                stringResource(R.string.notes_title),
                Modifier.semantics { heading() },
                color = KairosTheme.colors.onSurface,
                style = KairosTheme.type.screenTitle,
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = margin, top = 4.dp, end = margin, bottom = margin),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.subjects.isEmpty()) {
                Invitation(R.drawable.ic_book, stringResource(R.string.notes_first_subject)) {
                    KairosButton(stringResource(R.string.subject_new_title), onAddSubject, Modifier.padding(top = 10.dp))
                }
                return@Column
            }
            state.last?.let { last ->
                val id = last.subject.id
                Heading(stringResource(if (last.isAt(state.now)) R.string.notes_class_now else R.string.notes_last_class))
                SubjectBar(last.subject, lastClassText(last, state.now), open) { onOpenSubject(id) }
                NotesActions({ onCamera(id) }, { onChooseFile(id) }, { onPrepare(id) })
                Heading(stringResource(R.string.notes_all_subjects))
            }
            CellGrid(state.subjects, { it.subject.id }) { notes, modifier ->
                SubjectCell(
                    notes.subject,
                    if (notes.count == 0) stringResource(R.string.notes_none) else pluralStringResource(R.plurals.notes_count, notes.count, notes.count),
                    modifier,
                    foot = notes.foot(),
                    onClickLabel = open,
                    onClick = { onOpenSubject(notes.subject.id) },
                )
            }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(
    text,
    Modifier.semantics { heading() },
    color = KairosTheme.colors.onSurface,
    style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
)

/** «Hoy, 10:00 a 12:00» */
@Composable
private fun lastClassText(last: LastClass, now: LocalDateTime): String {
    val today = now.toLocalDate()
    val day = if (last.date == today) stringResource(R.string.home_exam_today) else dayText(last.date, today)
    return stringResource(R.string.sessions_days_hours, day, hoursText(last.time.start, last.time.end))
}

/** Lo más útil de la materia: su examen o que falta el temario. */
@Composable
private fun SubjectNotes.foot(): String? = when {
    examInDays == 0 -> stringResource(R.string.notes_exam_today)
    examInDays == 1 -> stringResource(R.string.notes_exam_tomorrow)
    examInDays != null -> pluralStringResource(R.plurals.notes_exam_in_days, examInDays, examInDays)
    !hasSyllabus -> stringResource(R.string.notes_no_syllabus)
    else -> null
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun AllNotesPreview() = KairosTheme { AllNotesScreen(previewAll, {}, {}, {}, {}, {}) }

@Preview(widthDp = 360, heightDp = 1400, fontScale = 2f)
@Composable
private fun AllNotesLargeFontPreview() = KairosTheme(light = true) { AllNotesScreen(previewAll, {}, {}, {}, {}, {}) }

@Preview(widthDp = 412, heightDp = 400)
@Composable
private fun AllNotesEmptyPreview() = KairosTheme { AllNotesScreen(previewAll.copy(subjects = emptyList()), {}, {}, {}, {}, {}) }

private val previewAll = AllNotesUiState(
    listOf("Administración de servidores", "Bases de datos", "Informática forense").mapIndexed { index, name ->
        val time = ClassTime(DayOfWeek.THURSDAY, LocalTime.of(8 + index, 0), LocalTime.of(9 + index, 0))
        SubjectNotes(Subject(index + 1L, name, name.take(2), SubjectColor.entries[index], classTimes = listOf(time)), index * 6, index == 1, 5.takeIf { index == 2 })
    },
    LocalDateTime.of(2027, 1, 14, 10, 30),
)
