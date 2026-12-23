package com.luis.kairos.feature.exams

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.Locales
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.then
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.intl.LocaleList
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.data.UpcomingExam
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
    private val networks = Subject(1, "Redes", "Re", SubjectColor.BLUE)
    private val tomorrow = LocalDate.now(clock).plusDays(1)

    @After
    fun close() = database.close()

    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun saved() = runBlocking { exams.exams.first() }

    private fun waitFor(text: String) =
        rule.waitUntil { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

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
                KairosTheme { ExamFormScreen(viewModel, onAddSubject = {}, onClose = {}, onDone = { messages += it }) }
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
        rule.onNodeWithContentDescription(day).performScrollTo().performClick()
        rule.onNodeWithText(save).performClick()

        rule.waitUntil { messages.isNotEmpty() }
        assertEquals(listOf(text(R.string.exam_saved, "Redes")), messages)
        assertEquals(listOf(Exam(1, networks, tomorrow)), saved())
    }

    @Test
    fun archivaYEliminaConLasAccionesDeTalkBackYDeshace() {
        runBlocking {
            subjects.save(networks.copy(id = 0))
            exams.save(Exam(subject = networks, date = tomorrow, remindWeek = false))
        }
        val exam = Exam(1, networks, tomorrow, remindWeek = false)
        val viewModel = ExamsViewModel(exams)
        rule.setContent { KairosTheme { ExamsTab(viewModel, onAdd = {}, onEdit = {}) } }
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
    fun losDiasQueFaltanNoSePartenEnAlemanConLetraAl200() {
        rule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.Locales(LocaleList("de")) then DeviceConfigurationOverride.FontScale(2f),
            ) {
                KairosTheme { ExamsTab(listOf(UpcomingExam(Exam(1, networks, tomorrow), 6)), {}, {}, {}, {}) }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        rule.onNodeWithText("Tage", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        assertEquals(1, layouts.single().lineCount)
    }
}
