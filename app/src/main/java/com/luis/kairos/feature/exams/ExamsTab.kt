package com.luis.kairos.feature.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamPriority
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.designsystem.ExamDays
import com.luis.kairos.core.designsystem.FabClearance
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosSwipeRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.examDate
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.rowMotion
import com.luis.kairos.core.designsystem.tertiaryText
import java.time.LocalDate
import java.time.LocalTime

/** La pestaña Exámenes de Sesiones. */
@Composable
fun ExamsTab(
    viewModel: ExamsViewModel,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onEditSuggestion: (String) -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val previous by viewModel.previous.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    ExamsTab(
        exams ?: return,
        hasPrevious = !previous.isNullOrEmpty(),
        viewModel::archive,
        viewModel::delete,
        onAdd,
        onEdit,
        onPrevious,
        modifier,
        suggestions ?: return,
        viewModel::add,
        viewModel::dismiss,
        { onEditSuggestion(it.announcementId) },
    )
}

@Composable
internal fun ExamsTab(
    exams: List<ExamItem>,
    hasPrevious: Boolean,
    onArchive: (Exam) -> Unit,
    onDelete: (Exam) -> Unit,
    onAdd: () -> Unit,
    onEdit: (Long) -> Unit,
    onPrevious: () -> Unit,
    modifier: Modifier = Modifier,
    suggestions: List<ExamSuggestion> = emptyList(),
    onAddSuggestion: (ExamSuggestion) -> Unit = {},
    onDismissSuggestion: (ExamSuggestion) -> Unit = {},
    onEditSuggestion: (ExamSuggestion) -> Unit = {},
) {
    val margin = KairosTheme.spacing.screenMargin
    var deleting by rememberSaveable { mutableStateOf<Long?>(null) }
    LazyColumn(
        modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = margin, top = 12.dp - KairosTheme.spacing.betweenCards, end = margin, bottom = FabClearance),
        verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards),
    ) {
        // La lista se ancla a su primera fila: sin esta, una sugerencia que llega queda escondida arriba.
        item(key = "top") {}
        items(suggestions, key = { it.announcementId }) { suggestion ->
            SuggestionCard(
                suggestion,
                onAdd = { onAddSuggestion(suggestion) },
                onDismiss = { onDismissSuggestion(suggestion) },
                onEdit = { onEditSuggestion(suggestion) },
                Modifier.rowMotion(this),
            )
        }
        if (exams.isEmpty() && suggestions.isEmpty()) {
            item { KairosAddCard(stringResource(R.string.exams_empty_title), stringResource(R.string.exams_empty_text), onAdd) }
        }
        items(exams, key = { it.upcoming.exam.id }) { item ->
            val exam = item.upcoming.exam
            ExamRow(
                item,
                onClick = { onEdit(exam.id) },
                onArchive = { onArchive(exam) },
                onDelete = { deleting = exam.id },
                Modifier.rowMotion(this),
            )
        }
        if (hasPrevious) item(key = "previous") { PreviousRow(onPrevious, Modifier.rowMotion(this)) }
    }
    exams.find { it.upcoming.exam.id == deleting }?.let { (upcoming, reminders) ->
        val exam = upcoming.exam
        KairosDialog(
            stringResource(R.string.exam_delete_title, exam.subject.name),
            if (reminders == 0) {
                stringResource(R.string.exam_delete_text_silent)
            } else {
                pluralStringResource(R.plurals.exam_delete_text, reminders)
            },
            stringResource(R.string.swipe_delete),
            onConfirm = { deleting = null; onDelete(exam) },
            onDismiss = { deleting = null },
            names = listOf(exam.subject.name),
        )
    }
}

@Composable
private fun PreviousRow(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KairosTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .pressable(KairosTheme.shapes.card, colors.surface, Touch.TONE, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.exams_previous),
            Modifier.weight(1f),
            color = colors.onSurface,
            style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
        )
        Icon(painterResource(R.drawable.ic_right), contentDescription = null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun ExamRow(
    item: ExamItem,
    onClick: () -> Unit,
    onArchive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = KairosTheme.colors
    val upcoming = item.upcoming
    val high = upcoming.priority == ExamPriority.HIGH
    KairosSwipeRow(
        when (upcoming.priority) {
            ExamPriority.HIGH -> colors.tertiary
            ExamPriority.MEDIUM -> colors.surfaceContainerHigh
            ExamPriority.NORMAL -> colors.surface
        },
        onClick,
        onArchive,
        onDelete,
        modifier,
        onClickLabel = stringResource(R.string.exam_edit),
    ) {
        val exam = upcoming.exam
        val text = if (high) colors.onTertiary else colors.onSurface
        val quiet = if (high) colors.onTertiary else colors.onSurfaceVariant
        ExamDays(
            upcoming.daysLeft,
            when (upcoming.priority) {
                ExamPriority.HIGH -> colors.onTertiary
                ExamPriority.MEDIUM -> colors.tertiaryText
                ExamPriority.NORMAL -> colors.onSurface
            },
            quiet,
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                exam.subject.name,
                color = text,
                overflow = TextOverflow.Ellipsis,
                maxLines = if (KairosTheme.largeFont) 3 else 1,
                asWritten = true,
                style = KairosTheme.type.body.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(examDate(exam), color = quiet, style = KairosTheme.type.data.copy(fontWeight = FontWeight.Normal))
        }
        if (item.reminders > 0) {
            Icon(
                painterResource(R.drawable.ic_bell),
                stringResource(R.string.exam_with_reminders),
                Modifier.size(20.dp),
                tint = quiet,
            )
        }
    }
}

@Preview(widthDp = 412, heightDp = 420)
@Composable
private fun ExamsTabPreview() = KairosTheme { ExamsTab(previewExams, true, {}, {}, {}, {}, {}) }

@Preview(widthDp = 412, heightDp = 160)
@Composable
private fun ExamsTabEmptyPreview() = KairosTheme { ExamsTab(emptyList(), false, {}, {}, {}, {}, {}) }

@Preview(widthDp = 412, heightDp = 700, fontScale = 2f)
@Composable
private fun ExamsTabLargeFontPreview() = KairosTheme { ExamsTab(previewExams, true, {}, {}, {}, {}, {}) }

private val previewExams = listOf("Redes" to 0, "Cálculo" to 15, "Administración de servidores" to 126)
    .mapIndexed { index, (name, days) ->
        val subject = Subject(name = name, symbol = name.take(2), color = SubjectColor.GREEN)
        val date = LocalDate.of(2026, 12, 29).plusDays(days.toLong())
        ExamItem(UpcomingExam(Exam(index + 1L, subject, date, LocalTime.of(9, 0)), days), reminders = index)
    }
