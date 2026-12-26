package com.luis.kairos.feature.exams

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestion
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.data.shortDate
import com.luis.kairos.core.database.ExamEntity
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.reminders.remindersFor
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test

class ExamsTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val clock = Clock.systemDefaultZone()
    private val subjects = SubjectRepository(database.subjects(), clock)
    private val exams = ExamRepository(database.exams(), clock)
    private val suggestions = ExamSuggestionRepository(database.suggestions(), clock)
    private val networks = Subject(1, "Redes", "Re", SubjectColor.BLUE)
    private val tomorrow = LocalDate.now(clock).plusDays(1)
    private val settings = MutableStateFlow(Settings())
    private val reminders = exams.exams.combine(settings) { exams, settings -> remindersFor(exams, emptyList(), settings, clock.zone) }

    @After
    fun close() = database.close()

    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun saved() = runBlocking { exams.exams.first() }

    private fun waitFor(text: String) =
        rule.waitUntil { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    private fun waitUntilGone(text: String) =
        rule.waitUntil { rule.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

    private fun SemanticsNodeInteraction.runAction(label: String) {
        val actions = fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        rule.runOnIdle { actions.single { it.label == label }.action() }
    }

    @Test
    fun creaUnExamenEnElCalendarioConLetraAl200() {
        runBlocking { subjects.save(networks.copy(id = 0)) }
        val messages = mutableListOf<String>()
        val viewModel = ExamFormViewModel(0, SavedStateHandle(), exams, subjects.subjects, flowOf(Settings(examDayNotice = false)), clock)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { ExamFormScreen(viewModel, onAddSubject = {}, onClose = {}, onDone = { message, _ -> messages += message }) }
            }
        }
        val save = text(R.string.exam_save)
        waitFor(save)
        rule.onNodeWithText(text(R.string.exam_remind_off)).assertExists()
        rule.onNodeWithText(save).assertIsDisplayed().performClick()
        rule.onNodeWithText(text(R.string.exam_date_missing)).assertExists()

        if (tomorrow.dayOfMonth == 1) rule.onNodeWithContentDescription(text(R.string.calendar_next)).performClick()
        val locale = context.resources.configuration.locales[0]
        val day = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(tomorrow)
        rule.onNodeWithContentDescription(day).performScrollTo().assertHeightIsAtLeast(48.dp).performClick()
        rule.onNodeWithText(save).performClick()

        rule.waitUntil { messages.isNotEmpty() }
        assertEquals(listOf(text(R.string.exam_saved, "Redes")), messages)
        assertEquals(listOf(Exam(1, networks, tomorrow)), saved())
    }

    @Test
    fun unaSugerenciaSeAgregaConSusAvisosSeDeshaceYSeDescarta() {
        val opened = mutableListOf<String>()
        runBlocking {
            subjects.save(networks.copy(id = 0))
        }
        val viewModel = ExamsViewModel(exams, reminders, suggestions)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { ExamsTab(viewModel, onAdd = {}, onEdit = {}, onEditSuggestion = { opened += it }, onPrevious = {}) }
            }
        }
        val title = text(R.string.suggestion_title, "Redes")
        waitFor(text(R.string.exams_empty_title))
        runBlocking { suggestions.record("c/1", 1, LocalDate.now(clock), tomorrow, "Examen mañana") }
        waitFor(title)
        // Llega con la lista abierta y se ve sin desplazarse.
        rule.onNodeWithText(title).assertIsDisplayed()
        rule.onNodeWithText(context.resources.shortDate(tomorrow), useUnmergedTree = true).assertExists()
        rule.onNodeWithText(title).performClick()
        assertEquals(listOf("c/1"), opened)

        rule.onNodeWithText(text(R.string.suggestion_add)).performScrollTo().performClick()
        waitUntilGone(title)
        waitFor("Redes")
        assertEquals(listOf(Exam(1, networks, tomorrow)), saved())
        rule.runOnIdle { viewModel.undo() }
        waitFor(title)
        assertEquals(emptyList<Exam>(), saved())

        rule.onNodeWithText(text(R.string.suggestion_dismiss)).performScrollTo().performClick()
        waitFor(text(R.string.exams_empty_title))
        // Ni aunque otro anuncio lo repita.
        assertFalse(runBlocking { suggestions.record("c/2", 1, LocalDate.now(clock), tomorrow, "Recuerden el examen") })
        assertEquals(emptyList<ExamSuggestion>(), runBlocking { suggestions.pending.first() })
    }

    @Test
    fun corregirLaFechaDeUnaSugerenciaLaAceptaAlGuardar() {
        runBlocking {
            subjects.save(networks.copy(id = 0))
            subjects.save(networks.copy(id = 0, name = "Cálculo"))
            suggestions.record("c/1", 1, LocalDate.now(clock), tomorrow, "Examen mañana")
        }
        val viewModel = ExamFormViewModel(
            0, SavedStateHandle(), exams, subjects.subjects, flowOf(Settings()), clock, "c/1", suggestions,
        )
        rule.setContent { KairosTheme { ExamFormScreen(viewModel, onAddSubject = {}, onClose = {}, onDone = { _, _ -> }) } }
        rule.waitUntil { viewModel.uiState.value != null }
        val state = checkNotNull(viewModel.uiState.value)
        assertEquals(ExamForm(subjectId = 1, date = tomorrow), state.form)
        assertFalse(state.changed)

        rule.runOnIdle { viewModel.change(state.form.copy(date = tomorrow.plusDays(1))) }
        rule.waitUntil { viewModel.uiState.value?.exam?.date == tomorrow.plusDays(1) }
        rule.runOnIdle { viewModel.save() }
        rule.waitUntil { viewModel.uiState.value?.saved == true }
        assertEquals(listOf(Exam(1, networks, tomorrow.plusDays(1))), saved())
        assertEquals(emptyList<ExamSuggestion>(), runBlocking { suggestions.pending.first() })
    }

    @Test
    fun archivaYEliminaConLasAccionesDeTalkBackYDeshace() {
        runBlocking {
            subjects.save(networks.copy(id = 0))
            exams.save(Exam(subject = networks, date = tomorrow, remindWeek = false))
        }
        val exam = Exam(1, networks, tomorrow, remindWeek = false)
        val viewModel = ExamsViewModel(exams, reminders, suggestions)
        rule.setContent { KairosTheme { ExamsTab(viewModel, onAdd = {}, onEdit = {}, onEditSuggestion = {}, onPrevious = {}) } }
        val empty = text(R.string.exams_empty_title)

        waitFor("Redes")
        rule.onNodeWithText("Redes").runAction(text(R.string.swipe_archive))
        waitFor(empty)
        assertEquals(RemovedExam(exam, archived = true), viewModel.removed.value)
        rule.runOnIdle { viewModel.undo() }
        waitFor("Redes")

        rule.onNodeWithText("Redes").runAction(text(R.string.swipe_delete))
        rule.onNodeWithText(text(R.string.exam_delete_title, "Redes")).assertExists()
        rule.onNodeWithText(text(R.string.swipe_delete)).performClick()
        waitFor(empty)
        assertEquals(emptyList<Exam>(), saved())
        rule.runOnIdle { viewModel.undo() }
        waitFor("Redes")
        assertEquals(listOf(exam), saved())
    }

    @Test
    fun laCampanaSeOcultaSiAjustesApagaSusAvisosYElAnoSoloSaleSiNoEsElActual() {
        val nextYear = LocalDate.of(LocalDate.now(clock).year + 1, 1, 1)
        runBlocking {
            subjects.save(networks.copy(id = 0))
            exams.save(Exam(subject = networks, date = nextYear, remindWeek = false))
        }
        val viewModel = ExamsViewModel(exams, reminders, suggestions)
        rule.setContent { KairosTheme { ExamsTab(viewModel, onAdd = {}, onEdit = {}, onEditSuggestion = {}, onPrevious = {}) } }
        val bell = text(R.string.exam_with_reminders)
        waitFor("Redes")
        rule.onNodeWithContentDescription(bell, useUnmergedTree = true).assertExists()
        rule.onNodeWithText("${nextYear.year}", substring = true).assertExists()
        // El aviso de una semana sigue encendido, pero este examen no lo pidió.
        settings.value = Settings(examDayNotice = false)
        rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription(bell, useUnmergedTree = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun recuperaUnArchivadoYEliminaUnoQueYaPaso() {
        val yesterday = tomorrow.minusDays(2)
        runBlocking {
            subjects.save(networks.copy(id = 0))
            exams.save(Exam(subject = networks, date = tomorrow))
            exams.setArchived(1, true)
            database.exams().upsert(ExamEntity(2, 1, yesterday.toEpochDay(), null, true, true, null, 0))
        }
        val viewModel = ExamsViewModel(exams, reminders, suggestions)
        var previous by mutableStateOf(false)
        val notices = mutableListOf<String>()
        rule.setContent {
            KairosTheme {
                if (previous) {
                    PreviousExamsScreen(viewModel, onBack = { previous = false }, onNotice = { message, _ -> notices += message })
                } else {
                    ExamsTab(viewModel, onAdd = {}, onEdit = {}, onEditSuggestion = {}, onPrevious = { previous = true })
                }
            }
        }
        waitFor(text(R.string.exams_previous))
        rule.onNodeWithText(text(R.string.exams_previous)).performClick()
        // Solo el archivado se puede recuperar.
        rule.onNodeWithText(text(R.string.exam_recover)).performClick()
        rule.waitUntil { saved().any { it.id == 1L } }
        waitUntilGone(text(R.string.exam_recover))

        rule.onNodeWithContentDescription(text(R.string.swipe_delete)).performClick()
        assertEquals(2, saved().size)
        rule.onNodeWithText(text(R.string.swipe_delete)).performClick()
        // Sin anteriores, vuelve a la lista y la fila ya no está.
        waitFor("Redes")
        rule.waitUntil { !previous }
        waitUntilGone(text(R.string.exams_previous))
        assertEquals(listOf(1L), saved().map { it.id })
        assertEquals(listOf(R.string.exam_recovered, R.string.exam_deleted).map { text(it, "Redes") }, notices)
    }

    @Test
    fun losDiasQueFaltanNoSePartenEnAlemanConLetraAl200() {
        rule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.Locales(LocaleList("de")) then DeviceConfigurationOverride.FontScale(2f),
            ) {
                KairosTheme { ExamsTab(listOf(ExamItem(UpcomingExam(Exam(1, networks, tomorrow), 6), 0)), false, {}, {}, {}, {}, {}) }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Tage", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
    }
}
