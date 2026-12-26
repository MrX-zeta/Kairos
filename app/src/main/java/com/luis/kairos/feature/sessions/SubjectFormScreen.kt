package com.luis.kairos.feature.sessions

import android.icu.text.ListFormatter
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.MAX_CLASSES_PER_DAY
import com.luis.kairos.core.data.MAX_TEXT_LENGTH
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.textLocale
import com.luis.kairos.core.designsystem.FieldError
import com.luis.kairos.core.designsystem.KairosDayChips
import com.luis.kairos.core.designsystem.KairosDialog
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosIconButton
import com.luis.kairos.core.designsystem.KairosPickerField
import com.luis.kairos.core.designsystem.KairosTextField
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.KairosTimeDialog
import com.luis.kairos.core.designsystem.SubjectCard
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.chosen
import com.luis.kairos.core.designsystem.container
import com.luis.kairos.core.designsystem.ink
import com.luis.kairos.core.designsystem.panel
import com.luis.kairos.core.designsystem.rememberTimeFormat
import com.luis.kairos.core.designsystem.fullWeekText
import com.luis.kairos.core.designsystem.weekText
import java.io.Serializable
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.TextStyle
import kotlinx.coroutines.launch

private enum class Hour { START, END }

/** La hora que se está eligiendo: de qué día, de cuál de sus clases y cuál de las dos. */
private data class Picking(val day: DayOfWeek, val index: Int, val hour: Hour) : Serializable

/** Al guardar o borrar llama a [onDone] con el aviso que toca mostrar. */
@Composable
fun SubjectFormScreen(
    viewModel: SubjectFormViewModel,
    onClose: () -> Unit,
    onDone: (message: String, name: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by viewModel.uiState.collectAsStateWithLifecycle()
    val state = current ?: return
    state.result?.let { result ->
        val message = stringResource(
            if (result == SubjectFormResult.SAVED) R.string.subject_saved else R.string.subject_deleted,
            state.subject.name,
        )
        LaunchedEffect(result) { onDone(message, state.subject.name) }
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
    var deleting by rememberSaveable { mutableStateOf(false) }
    var clashing by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val firstHourError = remember { BringIntoViewRequester() }
    KairosFormScreen(
        title = stringResource(if (state.isNew) R.string.subject_new_title else R.string.subject_edit_title),
        save = stringResource(R.string.subject_save),
        ready = state.subject.name.isNotEmpty(),
        changed = state.changed,
        onSave = {
            onSave()
            if (state.onlyClashes) {
                clashing = true
            } else if (!state.isValid) {
                // Lo que falta puede estar fuera de la vista: el nombre arriba o la hora abajo.
                val onlyHours = state.errors.all { it in HourErrors }
                scope.launch {
                    // El texto del error ya tiene su lugar al segundo cuadro.
                    repeat(2) { withFrameNanos {} }
                    if (onlyHours) firstHourError.bringIntoView() else scroll.animateScrollTo(0)
                }
            }
        },
        onClose = onClose,
        modifier = modifier,
        scroll = scroll,
        actions = {
            if (!state.isNew) KairosIconButton(R.drawable.ic_trash, stringResource(R.string.subject_delete), { deleting = true })
        },
    ) { Fields(state, onChange, firstHourError) }
    if (clashing && state.onlyClashes) {
        ClashDialog(state.clashes) {
            clashing = false
            scope.launch { firstHourError.bringIntoView() }
        }
    }
    if (deleting) {
        KairosDialog(
            stringResource(R.string.subject_delete_title, state.subject.name),
            stringResource(R.string.subject_delete_text),
            stringResource(R.string.swipe_delete),
            onConfirm = { deleting = false; onDelete() },
            onDismiss = { deleting = false },
            names = listOf(state.subject.name),
        )
    }
}

/** Atrás y tocar fuera también llevan a la hora: no hay otra forma de guardar. */
@Composable
private fun ClashDialog(clashes: Map<Subject, List<ClassTime>>, onChangeHour: () -> Unit) {
    val locale = LocalResources.current.textLocale
    val only = clashes.entries.singleOrNull()
    val times = clashes.map { (subject, times) ->
        val text = fullWeekText(times)
        if (only == null) stringResource(R.string.subject_clash_line, subject.name, text) else text.replaceFirstChar { it.titlecase(locale) }
    }
    KairosDialog(
        only?.let { stringResource(R.string.subject_clash_title, it.key.name) }
            ?: pluralStringResource(R.plurals.subject_clash_title_many, clashes.size, clashes.size),
        // «a. m.» ya trae su punto.
        only?.let { stringResource(R.string.subject_clash_text, times.single().removeSuffix(".")) }
            ?: stringResource(R.string.subject_clash_text_many, times.joinToString("\n")),
        stringResource(R.string.subject_clash_action),
        onConfirm = onChangeHour,
        onDismiss = onChangeHour,
        cancel = null,
        danger = false,
        names = clashes.keys.map { it.name },
    )
}

@Composable
private fun Fields(state: SubjectFormUiState, onChange: (SubjectForm) -> Unit, firstHourError: BringIntoViewRequester) {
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
            InputError.NAME_TAKEN in shown -> stringResource(R.string.subject_name_taken)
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
        KairosDayChips(form.days, { onChange(form.toggle(it)) })
    }
    if (form.days.isNotEmpty()) Hours(state, onChange, firstHourError)
}

/** Una fila por clase: cada día elegido con la suya, o con dos. */
@Composable
private fun Hours(state: SubjectFormUiState, onChange: (SubjectForm) -> Unit, firstError: BringIntoViewRequester) {
    val form = state.form
    var picking by rememberSaveable { mutableStateOf<Picking?>(null) }
    val focus = LocalFocusManager.current
    val locale = LocalResources.current.textLocale
    form.days.sorted().forEach { day ->
        key(day) {
            val classes = form.on(day)
            Column(verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)) {
                Text(
                    day.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) },
                    Modifier.semantics { heading() },
                    color = KairosTheme.colors.onSurface,
                    style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
                )
                classes.forEachIndexed { index, hours ->
                    ClassRow(
                        hours,
                        error = if (state.showErrors) state.hourErrors[day]?.get(index) else null,
                        clashes = state.clashesOf(day, index),
                        // Sin soltar el foco, el teclado volvería al cerrar el reloj.
                        onPick = { focus.clearFocus(); picking = Picking(day, index, it) },
                        modifier = if (state.firstHourError == day to index) Modifier.bringIntoViewRequester(firstError) else Modifier,
                    ) {
                        when {
                            index > 0 -> KairosIconButton(
                                R.drawable.ic_close,
                                stringResource(R.string.subject_hour_remove),
                                { onChange(form.with(day, classes - hours)) },
                            )
                            classes.size < MAX_CLASSES_PER_DAY -> KairosIconButton(
                                R.drawable.ic_plus,
                                stringResource(R.string.subject_hour_add),
                                { onChange(form.with(day, classes + ClassHours())) },
                            )
                            else -> Spacer(Modifier.size(KairosTheme.spacing.minTouch))
                        }
                    }
                }
            }
        }
    }
    picking?.let { (day, index, hour) ->
        val classes = form.on(day)
        val hours = classes[index]
        // Solo es dónde abre el reloj: el campo sigue vacío hasta elegir.
        val start = hours.start ?: state.startOn(day)
        KairosTimeDialog(
            stringResource(hour.label),
            initial = if (hour == Hour.START) start else hours.end ?: start.oneHourLater(),
            onConfirm = { time ->
                picking = null
                val changed = if (hour == Hour.START) hours.copy(start = time) else hours.copy(end = time)
                onChange(form.with(day, classes.toMutableList().also { it[index] = changed }))
            },
            onDismiss = { picking = null },
        )
    }
}

/** El error va debajo de los dos campos: en medio renglón no se leería. */
@Composable
private fun ClassRow(
    hours: ClassHours,
    error: InputError?,
    clashes: List<String>,
    onPick: (Hour) -> Unit,
    modifier: Modifier = Modifier,
    button: @Composable () -> Unit,
) {
    val time = rememberTimeFormat()
    val gap = Arrangement.spacedBy(KairosTheme.spacing.betweenCards)
    val locale = LocalResources.current.textLocale
    val message = error?.let {
        if (it != InputError.SUBJECT_OVERLAP) stringResource(it.hourMessage)
        else stringResource(R.string.subject_clash_title, ListFormatter.getInstance(locale).format(clashes))
    }
    val fields = @Composable { fieldModifier: Modifier ->
        Hour.entries.forEach { hour ->
            val value = if (hour == Hour.START) hours.start else hours.end
            KairosPickerField(
                stringResource(hour.label),
                value?.let(time).orEmpty(),
                icon = null,
                { onPick(hour) },
                fieldModifier,
                error = message.takeIf { error != InputError.CLASS_TIME_MISSING || value == null },
                placeholder = stringResource(R.string.subject_hour_hint),
                showError = false,
            )
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = gap, verticalAlignment = Alignment.Bottom) {
            if (KairosTheme.largeFont) {
                Column(Modifier.weight(1f), verticalArrangement = gap) { fields(Modifier.fillMaxWidth()) }
            } else {
                fields(Modifier.weight(1f))
            }
            // Centrado con la entrada, que mide 54.
            Box(Modifier.padding(bottom = 3.dp)) { button() }
        }
        if (message != null) FieldError(message, names = clashes)
    }
}

private val HourErrors = setOf(
    InputError.CLASS_TIME_ORDER,
    InputError.CLASS_TOO_LONG,
    InputError.CLASS_OVERLAP,
    InputError.SUBJECT_OVERLAP,
    InputError.TOO_MANY_CLASSES,
)

private val InputError.hourMessage: Int
    @StringRes get() = when (this) {
        InputError.CLASS_TIME_ORDER -> R.string.subject_hour_order
        InputError.CLASS_TOO_LONG -> R.string.subject_hour_too_long
        InputError.CLASS_OVERLAP -> R.string.subject_hour_overlap
        else -> R.string.form_hour_missing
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
            .panel(shape, color.container, edge = color.ink)
            .then(if (selected) Modifier.chosen(color.ink, shape) else Modifier)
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
                    .background(color.ink, KairosTheme.shapes.circle),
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

@Preview(widthDp = 412, heightDp = 873)
@Composable
private fun SubjectFormEmptyPreview() = SubjectFormPreview(SubjectForm())

@Preview(widthDp = 412, heightDp = 873)
@Composable
private fun SubjectFormFilledPreview() = SubjectFormPreview(previewForm)

@Preview(widthDp = 412, heightDp = 1200)
@Composable
private fun SubjectFormErrorsPreview() =
    SubjectFormPreview(previewForm.copy(name = "", symbol = "123", days = previewForm.days + DayOfWeek.FRIDAY), showErrors = true)

@Preview(widthDp = 412, heightDp = 1600, fontScale = 2f)
@Composable
private fun SubjectFormLargeFontPreview() = SubjectFormPreview(previewForm)

@Composable
private fun SubjectFormPreview(form: SubjectForm, showErrors: Boolean = false) = KairosTheme {
    SubjectFormScreen(subjectFormUiState(form, id = 0, saved = emptyList()).copy(showErrors = showErrors), {}, {}, {}, {})
}

private val previewForm = SubjectForm(
    name = "Administración de servidores",
    teacher = "Mtro. Iván Cruz",
    days = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
    hours = mapOf(
        DayOfWeek.MONDAY to listOf(ClassHours(LocalTime.of(7, 0), LocalTime.of(9, 0))),
        DayOfWeek.WEDNESDAY to listOf(
            ClassHours(LocalTime.of(10, 0), LocalTime.of(11, 0)),
            ClassHours(LocalTime.of(16, 0), LocalTime.of(17, 0)),
        ),
    ),
)
