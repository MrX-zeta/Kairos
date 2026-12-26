package com.luis.kairos.feature.exams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosCalendar
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosPickerField
import com.luis.kairos.core.designsystem.KairosSubjectField
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.KairosTimeDialog
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.rememberTimeFormat
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.launch

/** Al guardar llama a [onDone] con el aviso que toca mostrar. */
@Composable
fun ExamFormScreen(
    viewModel: ExamFormViewModel,
    onAddSubject: () -> Unit,
    onClose: () -> Unit,
    onDone: (message: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val state = current ?: return
    if (state.saved) {
        val name = state.subject?.name.orEmpty()
        val message = stringResource(R.string.exam_saved, name)
        LaunchedEffect(Unit) { onDone(message, name) }
    }
    ExamFormScreen(state, viewModel::change, viewModel::save, onAddSubject, onClose, modifier)
}

@Composable
internal fun ExamFormScreen(
    state: ExamFormUiState,
    onChange: (ExamForm) -> Unit,
    onSave: () -> Unit,
    onAddSubject: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    KairosFormScreen(
        title = stringResource(if (state.isNew) R.string.exam_new_title else R.string.exam_edit_title),
        save = stringResource(R.string.exam_save),
        ready = state.exam != null,
        changed = state.changed,
        onSave = {
            onSave()
            // Lo que puede faltar, la materia y el día, está arriba.
            if (state.exam == null) scope.launch { scroll.animateScrollTo(0) }
        },
        onClose = onClose,
        modifier = modifier,
        scroll = scroll,
    ) {
        if (state.subjects.isEmpty()) {
            KairosAddCard(stringResource(R.string.home_empty_title), stringResource(R.string.exam_needs_subject), onAddSubject)
        } else {
            KairosSubjectField(
                state.subjects,
                state.subject,
                { onChange(form.copy(subjectId = it.id)) },
                error = stringResource(R.string.subject_field_missing).takeIf { state.showErrors && state.subject == null },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val days = state.today..state.today.plusYears(1)
            KairosCalendar(form.date, { onChange(form.copy(date = it)) }, days)
            if (state.showErrors && (form.date == null || form.date !in days)) {
                Text(
                    stringResource(if (form.date == null) R.string.exam_date_missing else R.string.exam_date_past),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    color = KairosTheme.colors.onSurface,
                    style = KairosTheme.type.label,
                )
            }
        }
        Hour(form.start) { onChange(form.copy(start = it)) }
        Column(
            Modifier
                .fillMaxWidth()
                .elevated(KairosTheme.shapes.card, KairosTheme.colors.surface)
                .padding(start = 18.dp, top = 4.dp, end = 16.dp, bottom = 4.dp),
        ) {
            val off = stringResource(R.string.exam_remind_off)
            KairosSwitchRow(
                stringResource(R.string.exam_remind_week),
                form.remindWeek,
                { onChange(form.copy(remindWeek = it)) },
                note = off.takeUnless { state.settings.examWeekNotice },
            )
            KairosSwitchRow(
                stringResource(R.string.exam_remind_day),
                form.remindDay,
                { onChange(form.copy(remindDay = it)) },
                note = off.takeUnless { state.settings.examDayNotice },
            )
        }
    }
}

@Composable
private fun Hour(start: LocalTime?, onSelect: (LocalTime) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val label = stringResource(R.string.exam_hour)
    KairosPickerField(
        label,
        start?.let(rememberTimeFormat()).orEmpty(),
        R.drawable.ic_clock,
        { picking = true },
        Modifier.fillMaxWidth(),
        placeholder = stringResource(R.string.exam_hour_hint),
    )
    if (picking) {
        KairosTimeDialog(
            label,
            initial = start ?: LocalTime.NOON,
            onConfirm = { picking = false; onSelect(it) },
            onDismiss = { picking = false },
        )
    }
}

@Preview(widthDp = 412, heightDp = 873)
@Composable
private fun ExamFormPreview() =
    ExamFormPreview(ExamForm(subjectId = 1, date = LocalDate.of(2027, 1, 20), start = LocalTime.NOON))

@Preview(widthDp = 412, heightDp = 1100, fontScale = 2f)
@Composable
private fun ExamFormErrorsPreview() = ExamFormPreview(ExamForm(), showErrors = true)

@Composable
private fun ExamFormPreview(form: ExamForm, showErrors: Boolean = false) = KairosTheme {
    val subjects = listOf(
        Subject(1, "Programación para Inteligencia Artificial", "IA", SubjectColor.VIOLET),
        Subject(2, "Redes", "Re", SubjectColor.BLUE),
    )
    ExamFormScreen(
        examFormUiState(form, original = null, subjects, LocalDate.of(2026, 12, 23)).copy(showErrors = showErrors),
        {}, {}, {}, {},
    )
}
