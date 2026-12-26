package com.luis.kairos.feature.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.PreviousExam
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.examDate
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.primaryText
import com.luis.kairos.core.designsystem.rowMotion
import java.time.LocalDate
import java.time.LocalTime

/** Los exámenes archivados y los que ya pasaron. Al quedarse sin ninguno, se cierra. */
@Composable
fun PreviousExamsScreen(viewModel: ExamsViewModel, onBack: () -> Unit, onNotice: (message: String, name: String) -> Unit, modifier: Modifier = Modifier) {
    val exams by viewModel.previous.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val empty = exams?.isEmpty() == true
    LaunchedEffect(empty) { if (empty) onBack() }
    PreviousExamsScreen(
        exams.orEmpty(),
        onRecover = { viewModel.recover(it); onNotice(resources.getString(R.string.exam_recovered, it.subject.name), it.subject.name) },
        onDelete = { viewModel.deletePrevious(it); onNotice(resources.getString(R.string.exam_deleted, it.subject.name), it.subject.name) },
        onBack,
        modifier,
    )
}

@Composable
internal fun PreviousExamsScreen(
    exams: List<PreviousExam>,
    onRecover: (Exam) -> Unit,
    onDelete: (Exam) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = KairosTheme.spacing.screenMargin
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(stringResource(R.string.exams_previous), onBack, back = true)
        LazyColumn(
            contentPadding = PaddingValues(start = margin, top = 8.dp, end = margin, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
        ) {
            items(exams, key = { it.exam.id }) { (exam, recoverable) ->
                PreviousExamRow(
                    exam,
                    onRecover = { onRecover(exam) }.takeIf { recoverable },
                    onDelete = { deleting = exam.id },
                    Modifier.rowMotion(this),
                )
            }
        }
    }
    exams.find { it.exam.id == deleting }?.exam?.let { exam ->
        KairosDialog(
            stringResource(R.string.exam_delete_title, exam.subject.name),
            stringResource(R.string.exam_delete_text_silent),
            stringResource(R.string.swipe_delete),
            onConfirm = { deleting = null; onDelete(exam) },
            onDismiss = { deleting = null },
            names = listOf(exam.subject.name),
        )
    }
}

@Composable
private fun PreviousExamRow(exam: Exam, onRecover: (() -> Unit)?, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    Row(
        modifier
            .fillMaxWidth()
            .elevated(KairosTheme.shapes.card, colors.surface)
            .padding(start = 18.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // El botón ya trae su propio margen abajo.
        Column(Modifier.weight(1f).padding(top = 14.dp, bottom = if (onRecover == null) 14.dp else 0.dp)) {
            Text(exam.subject.name, color = colors.onSurface, asWritten = true, style = type.body.copy(fontWeight = FontWeight.SemiBold))
            Text(
                examDate(exam),
                Modifier.padding(top = 3.dp),
                color = colors.onSurfaceVariant,
                style = type.data.copy(fontWeight = FontWeight.Normal),
            )
            if (onRecover != null) {
                Box(
                    Modifier
                        .heightIn(min = KairosTheme.spacing.minTouch)
                        .pressable(KairosTheme.shapes.control, Color.Transparent, Touch.RIPPLE, flat = true, onClick = onRecover),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        stringResource(R.string.exam_recover),
                        color = colors.primaryText,
                        style = type.support.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
        KairosIconButton(R.drawable.ic_trash, stringResource(R.string.swipe_delete), onDelete, size = 20.dp, tint = colors.onSurfaceVariant)
    }
}

@Preview(widthDp = 412, heightDp = 420)
@Composable
private fun PreviousExamsPreview() = KairosTheme { PreviousExamsScreen(previewExams, {}, {}, {}) }

@Preview(widthDp = 360, heightDp = 700, fontScale = 2f)
@Composable
private fun PreviousExamsLargeFontPreview() = KairosTheme { PreviousExamsScreen(previewExams, {}, {}, {}) }

private val previewExams = listOf("Redes" to true, "Administración de servidores" to false).mapIndexed { index, (name, recoverable) ->
    val subject = Subject(name = name, symbol = name.take(2), color = SubjectColor.GREEN)
    PreviousExam(Exam(index + 1L, subject, LocalDate.of(2026, 12, 29).minusDays(index * 9L), LocalTime.of(9, 0)), recoverable)
}
