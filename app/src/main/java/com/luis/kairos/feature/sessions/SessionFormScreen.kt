package com.luis.kairos.feature.sessions

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.SESSION_COUNT_RANGE
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.FittedText
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosAddCard
import com.luis.kairos.core.designsystem.KairosCalendar
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosPickerField
import com.luis.kairos.core.designsystem.KairosSwitchRow
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.KairosTimeDialog
import com.luis.kairos.core.designsystem.Touch
import com.luis.kairos.core.designsystem.container
import com.luis.kairos.core.designsystem.dayText
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.onSubject
import com.luis.kairos.core.designsystem.pressable
import com.luis.kairos.core.designsystem.rememberTimeFormat
import com.luis.kairos.core.designsystem.toneIndication
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.launch

private enum class Picker { DAY, HOUR }

/** Al guardar o borrar llama a [onDone] con el aviso que toca mostrar. */
@Composable
fun SessionFormScreen(
    viewModel: SessionFormViewModel,
    onAddSubject: () -> Unit,
    onClose: () -> Unit,
    onDone: (message: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val state = current ?: return
    state.result?.let { result ->
        val message = stringResource(
            if (result == SessionFormResult.SAVED) R.string.session_saved else R.string.session_deleted,
            state.subject?.name.orEmpty(),
        )
        LaunchedEffect(result) { onDone(message) }
    }
    SessionFormScreen(state, viewModel::change, viewModel::save, viewModel::delete, onAddSubject, onClose, modifier)
}

@Composable
internal fun SessionFormScreen(
    state: SessionFormUiState,
    onChange: (SessionForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onAddSubject: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val form = state.form
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var deleting by rememberSaveable { mutableStateOf(false) }
    KairosFormScreen(
        title = stringResource(if (state.isNew) R.string.session_new_title else R.string.session_edit_title),
        save = stringResource(R.string.session_save),
        ready = state.session != null,
        changed = state.changed,
        onSave = {
            onSave()
            // Lo que puede faltar, la materia y la hora, está arriba.
            if (state.session == null) scope.launch { scroll.animateScrollTo(0) }
        },
        onClose = onClose,
        modifier = modifier,
        scroll = scroll,
        actions = {
            if (!state.isNew) KairosIconButton(R.drawable.ic_trash, stringResource(R.string.session_delete), { deleting = true })
        },
    ) {
        if (state.subjects.isEmpty()) {
            KairosAddCard(stringResource(R.string.home_empty_title), stringResource(R.string.session_needs_subject), onAddSubject)
        } else {
            SubjectTiles(
                state.subjects,
                state.subject,
                { onChange(form.copy(subjectId = it.id)) },
                missing = state.showErrors && state.subject == null,
            )
        }
        When(state, onChange)
        Count(state) { onChange(form.copy(count = it)) }
        Box(
            Modifier
                .elevated(KairosTheme.shapes.card, KairosTheme.colors.surface)
                .padding(start = 18.dp, top = 5.dp, end = 16.dp, bottom = 5.dp),
        ) {
            KairosSwitchRow(stringResource(R.string.session_notify), form.notify, { onChange(form.copy(notify = it)) })
        }
    }
    if (deleting) {
        KairosDialog(
            stringResource(R.string.session_delete_title, state.subject?.name.orEmpty()),
            stringResource(R.string.session_delete_text),
            stringResource(R.string.swipe_delete),
            onConfirm = { deleting = false; onDelete() },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun SubjectTiles(subjects: List<Subject>, selected: Subject?, onSelect: (Subject) -> Unit, missing: Boolean) {
    val colors = KairosTheme.colors
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val columns = if (KairosTheme.largeFont) 2 else 4
    Column(verticalArrangement = gap) {
        Text(stringResource(R.string.fab_subject), color = colors.onSurfaceVariant, style = KairosTheme.type.data)
        Column(Modifier.selectableGroup(), verticalArrangement = gap) {
            subjects.chunked(columns).forEach { row ->
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = gap) {
                    row.forEach { subject ->
                        key(subject.id) {
                            SubjectTile(
                                subject,
                                subject.id == selected?.id,
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            ) { onSelect(subject) }
                        }
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (missing) ErrorText(stringResource(R.string.session_subject_missing))
    }
}

@Composable
private fun SubjectTile(subject: Subject, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = KairosTheme.shapes.card
    Column(
        modifier
            .heightIn(min = 92.dp)
            .clip(shape)
            .background(subject.color.container)
            .then(if (selected) Modifier.border(FocusBorder, subject.color.ink, shape) else Modifier)
            .selectable(selected, null, toneIndication(), role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        FittedText(
            subject.symbol,
            KairosTheme.type.symbol.copy(fontSize = 32.sp, lineHeight = 36.sp),
            subject.color.ink,
            Modifier.clearAndSetSemantics {},
        )
        Text(
            subject.name,
            color = KairosTheme.colors.onSubject,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            maxLines = 2,
            style = KairosTheme.type.label.copy(lineHeight = 16.sp, hyphens = Hyphens.Auto),
        )
    }
}

@Composable
private fun When(state: SessionFormUiState, onChange: (SessionForm) -> Unit) {
    val form = state.form
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    var picking by rememberSaveable { mutableStateOf<Picker?>(null) }
    val dayLabel = stringResource(R.string.session_day)
    val hourLabel = stringResource(R.string.exam_hour)
    val fields = @Composable { modifier: Modifier ->
        KairosPickerField(dayLabel, dayText(state.date, state.today), R.drawable.ic_calendar, { picking = Picker.DAY }, modifier)
        KairosPickerField(
            hourLabel,
            form.start?.let(rememberTimeFormat()).orEmpty(),
            R.drawable.ic_clock,
            { picking = Picker.HOUR },
            modifier,
            error = when {
                state.inPast -> stringResource(R.string.session_past)
                state.showErrors && form.start == null -> stringResource(R.string.form_hour_missing)
                else -> null
            },
            placeholder = stringResource(R.string.subject_hour_hint),
        )
    }
    if (KairosTheme.largeFont) {
        Column(verticalArrangement = gap) { fields(Modifier.fillMaxWidth()) }
    } else {
        Row(horizontalArrangement = gap) { fields(Modifier.weight(1f)) }
    }
    when (picking) {
        Picker.DAY -> Dialog({ picking = null }) {
            KairosCalendar(
                state.date,
                { picking = null; onChange(form.copy(date = it)) },
                state.today..state.today.plusYears(1),
                Modifier.semantics { paneTitle = dayLabel },
            )
        }
        Picker.HOUR -> KairosTimeDialog(
            hourLabel,
            initial = form.start ?: LocalTime.NOON,
            onConfirm = { picking = null; onChange(form.copy(start = it)) },
            onDismiss = { picking = null },
        )
        null -> Unit
    }
}

@Composable
private fun Count(state: SessionFormUiState, onChange: (Int) -> Unit) {
    val colors = KairosTheme.colors
    val type = KairosTheme.type
    val count = state.form.count
    val text = @Composable { modifier: Modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                stringResource(R.string.session_length, state.focusMinutes),
                color = colors.onSurface,
                style = type.body.copy(fontWeight = FontWeight.SemiBold),
            )
            Text(
                state.end?.let { stringResource(R.string.session_ends, rememberTimeFormat()(it)) }
                    ?: stringResource(R.string.session_ends_unknown),
                color = colors.onSurfaceVariant,
                style = type.data.copy(fontWeight = FontWeight.Normal),
            )
        }
    }
    val stepper = @Composable {
        val spoken = pluralStringResource(R.plurals.session_count, count, count)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            StepButton(R.drawable.ic_minus, stringResource(R.string.session_fewer), count > SESSION_COUNT_RANGE.first) { onChange(count - 1) }
            Box(
                Modifier
                    .size(KairosTheme.spacing.minTouch)
                    .clearAndSetSemantics {
                        contentDescription = spoken
                        liveRegion = LiveRegionMode.Polite
                    },
                contentAlignment = Alignment.Center,
            ) {
                FittedText("$count", type.symbol.copy(fontSize = 26.sp, lineHeight = 32.sp), colors.onSurface)
            }
            StepButton(R.drawable.ic_plus, stringResource(R.string.session_more), count < SESSION_COUNT_RANGE.last) { onChange(count + 1) }
        }
    }
    val card = Modifier
        .fillMaxWidth()
        .elevated(KairosTheme.shapes.card, colors.surface)
        .heightIn(min = 88.dp)
        .padding(start = 18.dp, top = 16.dp, end = 12.dp, bottom = 16.dp)
    if (KairosTheme.largeFont) {
        Column(card, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            text(Modifier)
            stepper()
        }
    } else {
        Row(card, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            text(Modifier.weight(1f))
            stepper()
        }
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .size(KairosTheme.spacing.minTouch)
            .then(
                if (enabled) {
                    Modifier.pressable(KairosTheme.shapes.control, colors.surfaceContainerHigh, Touch.RIPPLE, flat = true, onClick = onClick)
                } else {
                    Modifier
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painterResource(icon),
            // En el tope ya no es un botón.
            description.takeIf { enabled },
            Modifier.size(20.dp),
            tint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.5f),
        )
    }
}

@Composable
private fun ErrorText(text: String) = Text(
    text,
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    color = KairosTheme.colors.onSurface,
    style = KairosTheme.type.label,
)

@Preview(widthDp = 412, heightDp = 873)
@Composable
private fun SessionFormPreview() = SessionFormPreview(SessionForm(subjectId = 1, start = LocalTime.of(18, 0)))

@Preview(widthDp = 412, heightDp = 1200, fontScale = 2f)
@Composable
private fun SessionFormErrorsPreview() = SessionFormPreview(SessionForm(count = 1), showErrors = true)

@Composable
private fun SessionFormPreview(form: SessionForm, showErrors: Boolean = false) = KairosTheme {
    val subjects = listOf("Redes", "Bases de datos", "Administración de servidores", "Cálculo", "Ética")
        .mapIndexed { index, name -> Subject(index + 1L, name, name.take(2), SubjectColor.entries[index]) }
    SessionFormScreen(
        sessionFormUiState(form, original = null, subjects, Settings(), LocalDateTime.of(LocalDate.of(2026, 12, 23), LocalTime.of(9, 30)))
            .copy(showErrors = showErrors),
        {}, {}, {}, {}, {},
    )
}
