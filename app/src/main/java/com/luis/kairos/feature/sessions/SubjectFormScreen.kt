package com.luis.kairos.feature.sessions

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.MAX_TEXT_LENGTH
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosDayChips
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosPickerField
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosTextField
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.KairosTimeDialog
import com.luis.kairos.core.designsystem.SubjectCard
import com.luis.kairos.core.designsystem.container
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.rememberTimeFormat
import java.time.DayOfWeek
import java.time.LocalTime
import kotlinx.coroutines.launch

/** Con menos alto que esto, como con el teclado en horizontal, el botón de guardar se desplaza con lo demás. */
private val MinFixedButtonHeight = 240.dp

private enum class Question { DISCARD, DELETE }

private enum class Hour { START, END }

/** Al guardar o borrar llama a [onDone] con el aviso que toca mostrar. */
@Composable
fun SubjectFormScreen(
    viewModel: SubjectFormViewModel,
    onClose: () -> Unit,
    onDone: (message: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val state = current ?: return
    state.result?.let { result ->
        val message = stringResource(
            if (result == SubjectFormResult.SAVED) R.string.subject_saved else R.string.subject_deleted,
            state.subject.name,
        )
        LaunchedEffect(result) { onDone(message) }
    }
    SubjectFormScreen(state, viewModel::change, viewModel::save, viewModel::delete, onClose, modifier)
}

@Composable
internal fun SubjectFormScreen(
    state: SubjectFormUiState,
    onChange: (SubjectForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val margin = KairosTheme.spacing.screenMargin
    var question by rememberSaveable { mutableStateOf<Question?>(null) }
    BackHandler(state.changed) { question = Question.DISCARD }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val save = @Composable {
        KairosButton(
            stringResource(R.string.subject_save),
            {
                onSave()
                if (!state.isValid) {
                    // Lo que falta puede estar fuera de la vista: el nombre arriba o la hora abajo.
                    val onlyHours = state.errors.all { it == InputError.CLASS_TIME_ORDER }
                    scope.launch {
                        // El texto del error ya tiene su lugar al segundo cuadro.
                        repeat(2) { withFrameNanos {} }
                        scroll.animateScrollTo(if (onlyHours) scroll.maxValue else 0)
                    }
                }
            },
            ready = state.subject.name.isNotEmpty(),
        )
    }
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(
            stringResource(if (state.isNew) R.string.subject_new_title else R.string.subject_edit_title),
            onClose = { if (state.changed) question = Question.DISCARD else onClose() },
        ) {
            if (!state.isNew) {
                KairosIconButton(R.drawable.ic_trash, stringResource(R.string.subject_delete), { question = Question.DELETE })
            }
        }
        BoxWithConstraints {
            val fixedButton = maxHeight >= MinFixedButtonHeight
            Column {
                Column(
                    Modifier
                        .weight(1f)
                        .verticalScroll(scroll)
                        .padding(start = margin, top = 4.dp, end = margin, bottom = margin),
                    verticalArrangement = Arrangement.spacedBy(margin),
                ) {
                    Fields(state, onChange)
                    if (!fixedButton) save()
                }
                if (fixedButton) Box(Modifier.padding(start = margin, end = margin, bottom = margin)) { save() }
            }
        }
    }
    when (question) {
        Question.DISCARD -> KairosDialog(
            stringResource(R.string.subject_discard_title),
            stringResource(R.string.subject_discard_text),
            stringResource(R.string.subject_discard),
            onConfirm = { question = null; onClose() },
            onDismiss = { question = null },
        )
        Question.DELETE -> KairosDialog(
            stringResource(R.string.subject_delete_title, state.subject.name),
            stringResource(R.string.subject_delete_text),
            stringResource(R.string.swipe_delete),
            onConfirm = { question = null; onDelete() },
            onDismiss = { question = null },
        )
        null -> Unit
    }
}

@Composable
private fun Fields(state: SubjectFormUiState, onChange: (SubjectForm) -> Unit) {
    val form = state.form
    val shown = if (state.showErrors) state.errors else emptySet()
    val tooLong = stringResource(R.string.subject_text_too_long, MAX_TEXT_LENGTH)
    val words = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next)

    val nameFocus = remember { FocusRequester() }
    var opened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Solo al abrir una nueva: al girar el teléfono no vuelve a subir el teclado.
        if (state.isNew && !opened) nameFocus.requestFocus()
        opened = true
    }

    if (state.subject.name.isEmpty()) {
        EmptyPreview()
    } else {
        SubjectCard(
            state.subject.copy(symbol = state.subject.symbol.take(2)),
            weekText(state.subject.classTimes),
            Modifier.fillMaxWidth(),
        )
    }
    KairosTextField(
        stringResource(R.string.subject_name),
        form.name,
        { onChange(form.copy(name = it)) },
        Modifier
            .fillMaxWidth()
            .focusRequester(nameFocus),
        error = when {
            InputError.NAME_EMPTY in shown -> stringResource(R.string.subject_name_empty)
            InputError.NAME_TOO_LONG in shown -> tooLong
            else -> null
        },
        placeholder = stringResource(R.string.subject_name_hint),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
    )
    KairosTextField(
        stringResource(R.string.subject_teacher),
        form.teacher,
        { onChange(form.copy(teacher = it)) },
        Modifier.fillMaxWidth(),
        error = tooLong.takeIf { InputError.TEACHER_TOO_LONG in shown },
        placeholder = stringResource(R.string.subject_teacher_hint),
        keyboardOptions = words,
    )
    KairosTextField(
        stringResource(R.string.subject_symbol),
        form.symbol ?: state.subject.symbol,
        { onChange(form.copy(symbol = it)) },
        Modifier.fillMaxWidth(),
        error = stringResource(R.string.subject_symbol_invalid).takeIf { InputError.SYMBOL_INVALID in shown },
        placeholder = stringResource(R.string.subject_symbol_hint),
        keyboardOptions = words.copy(imeAction = ImeAction.Done),
    )
    ColorField(
        // Sin nombre todavía no hay nada que sugerir.
        selected = form.color ?: state.subject.color.takeIf { state.subject.name.isNotEmpty() },
        keyword = state.keyword,
        onSelect = { onChange(form.copy(color = it)) },
    )
    Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
        Label(stringResource(R.string.subject_days))
        KairosDayChips(form.days, { onChange(form.copy(days = if (it in form.days) form.days - it else form.days + it)) })
        if (form.days.isEmpty() && (form.start != null || form.end != null)) Note(stringResource(R.string.subject_days_missing))
    }
    Hours(state, onChange)
}

@Composable
private fun Hours(state: SubjectFormUiState, onChange: (SubjectForm) -> Unit) {
    val form = state.form
    var picking by rememberSaveable { mutableStateOf<Hour?>(null) }
    val focus = LocalFocusManager.current
    val time = rememberTimeFormat()
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val missing = stringResource(R.string.subject_hour_missing)
    val field = @Composable { hour: Hour, value: LocalTime?, error: String?, modifier: Modifier ->
        KairosPickerField(
            stringResource(hour.label),
            value?.let(time).orEmpty(),
            R.drawable.ic_clock,
            // Sin soltar el foco, el teclado volvería al cerrar el reloj.
            { focus.clearFocus(); picking = hour },
            modifier,
            error,
            stringResource(if (state.mixedHours) R.string.subject_hour_mixed else R.string.subject_hour_hint),
        )
    }
    val fields = @Composable { modifier: Modifier ->
        field(Hour.START, form.start, missing.takeIf { state.showErrors && state.missingStart }, modifier)
        val endError = when {
            !state.showErrors -> null
            state.missingEnd -> missing
            InputError.CLASS_TIME_ORDER in state.errors -> stringResource(R.string.subject_hour_order)
            else -> null
        }
        field(Hour.END, form.end, endError, modifier)
    }
    Column(verticalArrangement = gap) {
        if (KairosTheme.largeFont) {
            fields(Modifier.fillMaxWidth())
        } else {
            Row(horizontalArrangement = gap) { fields(Modifier.weight(1f)) }
        }
        if (state.mixedHours) Note(stringResource(R.string.subject_hour_mixed_note))
    }
    picking?.let { hour ->
        val (own, other) = if (hour == Hour.START) form.start to form.end else form.end to form.start
        KairosTimeDialog(
            stringResource(hour.label),
            initial = own ?: other ?: LocalTime.NOON,
            onConfirm = {
                picking = null
                onChange(if (hour == Hour.START) form.copy(start = it) else form.copy(end = it))
            },
            onDismiss = { picking = null },
        )
    }
}

private val Hour.label: Int
    @StringRes get() = if (this == Hour.START) R.string.subject_start else R.string.subject_end

@Composable
private fun EmptyPreview() {
    val colors = KairosTheme.colors
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 116.dp)
            .border(1.5.dp, colors.surfaceContainerHigh, KairosTheme.shapes.card)
            .padding(KairosTheme.spacing.screenMargin),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            stringResource(R.string.subject_preview_empty),
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            style = KairosTheme.type.support,
        )
    }
}

@Composable
private fun ColorField(selected: SubjectColor?, keyword: String?, onSelect: (SubjectColor) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
            Label(stringResource(R.string.subject_color))
            if (selected != null && keyword != null) {
                Text(
                    stringResource(R.string.subject_color_suggested, keyword),
                    Modifier
                        .weight(1f)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                    color = selected.ink,
                    textAlign = TextAlign.End,
                    style = KairosTheme.type.data,
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            SubjectColor.entries.forEach { Swatch(it, it == selected) { onSelect(it) } }
        }
    }
}

@Composable
private fun RowScope.Swatch(color: SubjectColor, selected: Boolean, onClick: () -> Unit) {
    val name = stringResource(color.label)
    val shape = KairosTheme.shapes.tab
    Box(
        Modifier
            .weight(1f, fill = false)
            .widthIn(max = 40.dp)
            .aspectRatio(1f)
            .clip(shape)
            .background(color.container)
            .then(if (selected) Modifier.border(FocusBorder, color.ink, shape) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp), tint = color.ink)
        } else {
            Box(
                Modifier
                    .size(16.dp)
                    .background(color.ink, CircleShape),
            )
        }
    }
}

private val SubjectColor.label: Int
    @StringRes get() = when (this) {
        SubjectColor.GREEN -> R.string.subject_color_green
        SubjectColor.TURQUOISE -> R.string.subject_color_turquoise
        SubjectColor.BLUE -> R.string.subject_color_blue
        SubjectColor.VIOLET -> R.string.subject_color_violet
        SubjectColor.PINK -> R.string.subject_color_pink
        SubjectColor.CORAL -> R.string.subject_color_coral
        SubjectColor.AMBER -> R.string.subject_color_amber
        SubjectColor.OLIVE -> R.string.subject_color_olive
    }

@Composable
private fun Label(text: String) = Text(text, color = KairosTheme.colors.onSurfaceVariant, style = KairosTheme.type.data)

/** Algo que conviene saber, pero no impide guardar. */
@Composable
private fun Note(text: String) = Text(
    text,
    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    color = KairosTheme.colors.onSurface,
    style = KairosTheme.type.label,
)

@Preview(widthDp = 412, heightDp = 873)
@Composable
private fun SubjectFormEmptyPreview() = SubjectFormPreview(SubjectForm())

@Preview(widthDp = 412, heightDp = 873)
@Composable
private fun SubjectFormFilledPreview() = SubjectFormPreview(previewForm)

@Preview(widthDp = 412, heightDp = 1200)
@Composable
private fun SubjectFormErrorsPreview() =
    SubjectFormPreview(SubjectForm(symbol = "123", days = previewForm.days, start = LocalTime.of(9, 0)), showErrors = true)

@Preview(widthDp = 412, heightDp = 1600, fontScale = 2f)
@Composable
private fun SubjectFormLargeFontPreview() = SubjectFormPreview(previewForm)

@Composable
private fun SubjectFormPreview(form: SubjectForm, showErrors: Boolean = false) = KairosTheme {
    SubjectFormScreen(subjectFormUiState(form, original = null, taken = emptySet()).copy(showErrors = showErrors), {}, {}, {}, {})
}

private val previewForm = SubjectForm(
    name = "Administración de servidores",
    teacher = "Mtro. Iván Cruz",
    days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
    start = LocalTime.of(7, 0),
    end = LocalTime.of(9, 0),
)
