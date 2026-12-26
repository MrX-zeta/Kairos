package com.luis.kairos.feature.settings

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luis.kairos.R
import com.luis.kairos.core.classroom.Course
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.MAX_TEXT_LENGTH
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.designsystem.FocusBorder
import com.luis.kairos.core.designsystem.KairosButton
import com.luis.kairos.core.designsystem.KairosFormScreen
import com.luis.kairos.core.designsystem.KairosMotion
import com.luis.kairos.core.designsystem.KairosSkeleton
import com.luis.kairos.core.designsystem.KairosSubjectField
import com.luis.kairos.core.designsystem.KairosSubscreenHeader
import com.luis.kairos.core.designsystem.KairosTextField
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.Text
import com.luis.kairos.core.designsystem.elevated
import com.luis.kairos.core.designsystem.rememberSkeleton

/** Qué cursos de Classroom se agregan y a qué materia va cada uno. */
@Composable
fun CoursesScreen(viewModel: CoursesViewModel, onClose: () -> Unit, onDone: (String) -> Unit, modifier: Modifier = Modifier) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val saved = stringResource(R.string.courses_saved)
    val closed = state as? CoursesUiState.Closed
    LaunchedEffect(closed) { if (closed != null) if (closed.saved) onDone(saved) else onClose() }
    CoursesScreen(state, viewModel::change, viewModel::load, viewModel::save, onClose, modifier)
}

@Composable
internal fun CoursesScreen(
    state: CoursesUiState,
    onChange: (String, CourseChoice) -> Unit,
    onRetry: () -> Unit,
    onSave: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(R.string.classroom_courses)
    // Al cerrarse sigue lo que se veía.
    var last by remember { mutableStateOf(state) }
    if (state !is CoursesUiState.Closed) last = state
    val skeleton = rememberSkeleton(last == CoursesUiState.Loading)
    AnimatedContent(
        if (skeleton) CoursesUiState.Loading else last,
        modifier.fillMaxSize(),
        transitionSpec = { KairosMotion.dissolve },
        contentKey = { it::class },
    ) { shown ->
        val page = Modifier.background(KairosTheme.colors.background)
        when {
            shown == CoursesUiState.Loading -> Loading(title, skeleton, onClose, page)
            shown is CoursesUiState.Ready && shown.items.isNotEmpty() -> KairosFormScreen(
                title,
                stringResource(R.string.courses_save),
                ready = shown.changed && shown.isValid,
                changed = shown.changed,
                onSave,
                onClose,
                page,
            ) {
                Text(stringResource(R.string.courses_hint), color = KairosTheme.colors.onSurfaceVariant, style = KairosTheme.type.body)
                shown.items.forEach { item -> key(item.course.id) { CourseCard(item) { onChange(item.course.id, it) } } }
            }
            else -> Message(title, shown as? CoursesUiState.Failed, onRetry, onClose, page)
        }
    }
}

/** Filas con el lugar y la altura de las que vienen. Antes de [visible], solo el título. */
@Composable
private fun Loading(title: String, visible: Boolean, onClose: () -> Unit, modifier: Modifier) {
    val colors = KairosTheme.colors
    val loading = stringResource(R.string.loading)
    // Una vez visible sigue debajo mientras la lista aparece encima.
    var seen by remember { mutableStateOf(visible) }
    if (visible) seen = true
    KairosFormScreen(title, save = null, ready = false, changed = false, onSave = {}, onClose, modifier) {
        if (!seen) return@KairosFormScreen
        Column(
            Modifier.clearAndSetSemantics {
                contentDescription = loading
                liveRegion = LiveRegionMode.Polite
            },
            verticalArrangement = Arrangement.spacedBy(KairosTheme.spacing.screenMargin),
        ) {
            Box {
                // Reserva los renglones del texto que lo reemplaza.
                Text(stringResource(R.string.courses_hint), Modifier.alpha(0f), style = KairosTheme.type.body)
                Text(stringResource(R.string.courses_loading), color = colors.onSurfaceVariant, style = KairosTheme.type.body)
            }
            SkeletonWidths.forEach { width ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .elevated(KairosTheme.shapes.card, colors.surface)
                        .courseRow(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        KairosSkeleton(
                            Modifier
                                .fillMaxWidth(width)
                                .height(14.dp),
                        )
                    }
                    KairosSkeleton(Modifier.size(24.dp))
                }
            }
        }
    }
}

private val SkeletonWidths = listOf(0.7f, 0.5f, 0.8f, 0.6f, 0.4f, 0.65f)

private fun Modifier.courseRow() = heightIn(min = 64.dp).padding(horizontal = 18.dp, vertical = 12.dp)

/** Sin cursos, o por qué no se pudieron leer. */
@Composable
private fun Message(title: String, failed: CoursesUiState.Failed?, onRetry: () -> Unit, onClose: () -> Unit, modifier: Modifier) {
    Column(modifier.fillMaxSize()) {
        KairosSubscreenHeader(title, onClose)
        Column(
            Modifier
                .fillMaxSize()
                .padding(KairosTheme.spacing.screenMargin)
                .semantics { liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(KairosTheme.spacing.screenMargin, Alignment.CenterVertically),
            Alignment.CenterHorizontally,
        ) {
            Text(
                stringResource(
                    when {
                        failed == null -> R.string.courses_empty
                        failed.offline -> R.string.classroom_offline
                        else -> R.string.courses_down
                    },
                ),
                color = KairosTheme.colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = KairosTheme.type.body,
            )
            if (failed != null) KairosButton(stringResource(R.string.classroom_retry), onRetry, secondary = true)
        }
    }
}

/** El nombre como está en Classroom; al marcarlo, cómo se llamará y a qué materia va. */
@Composable
private fun CourseCard(item: CourseItem, onChange: (CourseChoice) -> Unit) {
    val colors = KairosTheme.colors
    val shape = KairosTheme.shapes.card
    val choice = CourseChoice(item.marked, item.name, item.subject.id)
    Column(
        Modifier
            .fillMaxWidth()
            // Marcada sube de tono, y sus campos se distinguen.
            .elevated(shape, if (item.marked) colors.surfaceContainerHigh else colors.surface)
            .clip(shape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .toggleable(item.marked, role = Role.Checkbox) { onChange(choice.copy(marked = it)) }
                .courseRow(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                // Sin nombre no habría qué leer.
                item.course.name.ifBlank { stringResource(R.string.courses_new_subject) },
                Modifier.weight(1f),
                color = colors.onSurface,
                asWritten = item.course.name.isNotBlank(),
                style = KairosTheme.type.body.copy(fontWeight = FontWeight.Medium),
            )
            if (item.marked) {
                ChosenMark()
            } else {
                Spacer(
                    Modifier
                        .size(24.dp)
                        .border(FocusBorder, colors.onSurfaceVariant, KairosTheme.shapes.circle),
                )
            }
        }
        if (item.marked) {
            val isNew = item.subject.id == 0L
            Column(
                Modifier.padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (isNew) {
                    KairosTextField(
                        stringResource(R.string.subject_name),
                        item.name,
                        { onChange(choice.copy(name = it)) },
                        error = item.errors.text(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    )
                }
                val new = item.newSubject().copy(name = stringResource(R.string.courses_new_subject))
                KairosSubjectField(
                    listOf(new) + item.options,
                    if (isNew) new else item.subject,
                    { onChange(choice.copy(subjectId = it.id)) },
                )
            }
        }
    }
}

/** Con el símbolo y el color que tendría. */
private fun CourseItem.newSubject() = if (subject.id == 0L) subject else Subject(name = "", symbol = "+", color = subject.color)

@Composable
private fun Set<InputError>.text(): String? = when {
    InputError.NAME_EMPTY in this -> stringResource(R.string.subject_name_empty)
    InputError.NAME_TOO_LONG in this -> stringResource(R.string.subject_text_too_long, MAX_TEXT_LENGTH)
    InputError.NAME_TAKEN in this -> stringResource(R.string.courses_name_taken)
    InputError.SYMBOL_INVALID in this -> stringResource(R.string.courses_name_letters)
    else -> null
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun CoursesPreview() = KairosTheme {
    val networks = Subject(1, "Redes", "Re", SubjectColor.TURQUOISE)
    val courses = listOf(Course("2", "7A-REDES"), Course("1", "7A-BASES DE DATOS"), Course("0", "MAT-101"))
    CoursesScreen(
        coursesUiState(courses, listOf(networks), mapOf("2" to 1), mapOf("1" to CourseChoice(true, "Bases de datos", 0))),
        { _, _ -> },
        {},
        {},
        {},
    )
}

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun CoursesLoadingPreview() = KairosTheme { Loading("Elegir materias", visible = true, {}, Modifier) }

@Preview(widthDp = 412, heightDp = 917)
@Composable
private fun CoursesOfflinePreview() = KairosTheme { CoursesScreen(CoursesUiState.Failed(offline = true), { _, _ -> }, {}, {}, {}) }
