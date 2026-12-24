package com.luis.kairos.feature.notes

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.DraftRepository
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.data.shortDateInside
import com.luis.kairos.core.data.withLocale
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.NoteRepository
import com.luis.kairos.feature.exams.ExamsViewModel
import java.time.Clock
import java.time.LocalDate
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StudyScreensTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val clock = Clock.systemDefaultZone()
    private val today = LocalDate.now(clock)
    private val notes = NoteRepository(database.notes(), database.notebooks(), NoteFiles(context), clock)
    private val subjects = SubjectRepository(database.subjects(), clock, notes::deleteFilesOf)
    private val exams = ExamRepository(database.exams(), clock)
    private val drafts = DraftRepository(database.drafts())
    private val store = ViewModelStore()
    private val saving = SupervisorJob()

    @After
    fun close() = database.close()

    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun day(date: LocalDate) = context.resources.shortDateInside(date, today)
    private fun shows(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun dates() = runBlocking { exams.exams.first() }.map { it.date }

    @Test
    fun el_mensaje_lleva_la_fecha_registrada_y_el_texto_tal_cual() {
        val spanish = context.withLocale(Locale.forLanguageTag("es-MX")).resources
        val date = LocalDate.of(2027, 1, 14)
        assertEquals("Repasa la clase del jueves 14 de enero siguiendo «Cómo repasar».", spanish.reviewMessage(date, " "))
        assertEquals(
            "Repasa la clase del jueves 14 de enero siguiendo «Cómo repasar».\n\nLo que recuerdo: 100 % de\nla RAM",
            spanish.reviewMessage(date, "100 % de\nla RAM"),
        )
        assertEquals(
            "Prepárame para el examen de Redes siguiendo «Cómo preparar un examen». El examen es el jueves 14 de enero. " +
                "Tengo 6 sesiones de 25 minutos para estudiar.\n\nParto de cero.",
            spanish.examMessage("Redes", date, 6, 25, ""),
        )
        // Sin confirmar la fecha, solo la dice el texto.
        assertEquals(
            "Prepárame para el examen de Redes siguiendo «Cómo preparar un examen». Tengo 1 sesión de 50 minutos para estudiar.\n\n" +
                "Así llego: el examen es el 4 de febrero",
            spanish.examMessage("Redes", null, 1, 50, "el examen es el 4 de febrero"),
        )
        listOf("en", "fr", "de", "zh").map { context.withLocale(Locale.forLanguageTag(it)).resources }.forEach { resources ->
            val message = resources.examMessage("Redes", date, 6, 25, "RAM")
            listOf("Redes", "14", "6", "25", "RAM", resources.getString(R.string.notebook_how_to_prepare)).forEach { assertTrue(message, it in message) }
        }
    }

    @Test
    fun la_fecha_del_texto_se_agrega_se_cambia_y_se_deshace_solo_al_tocarla() {
        runBlocking { subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE)) }
        val examsModel = ExamsViewModel(exams, flowOf(emptyList()), ExamSuggestionRepository(database.suggestions(), clock))
        val messages = mutableListOf<String>()
        val viewModel = prepareViewModel()
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { PrepareExamScreen(viewModel, {}, examsModel::schedule, {}, { message, _ -> messages += message }, {}) }
            }
        }
        rule.waitUntil { shows(text(R.string.prepare_no_date)) }

        // Sin nada escrito ni guardado, avisa antes de abrir.
        rule.onNodeWithText(text(R.string.notes_open_notebook)).performClick()
        rule.onNodeWithText(text(R.string.prepare_empty_title)).assertIsDisplayed()
        assertEquals(emptyList<String>(), messages)
        rule.onNodeWithText(text(R.string.prepare_empty_open)).performClick()
        assertEquals(1, messages.size)

        val first = today.plusDays(20)
        val second = today.plusDays(27)
        write("el examen es el ${written(first)}. ese lunes falté")
        rule.waitUntil(5_000) { shows(text(R.string.prepare_found, day(first))) }
        assertEquals(emptyList<LocalDate>(), dates())
        press(R.string.suggestion_add)
        rule.waitUntil(5_000) { dates() == listOf(first) }
        rule.waitUntil { !shows(text(R.string.prepare_no_date)) }

        write("cambiaron el examen al ${written(second)}")
        rule.waitUntil(5_000) { shows(text(R.string.prepare_change_question, day(second))) }
        press(R.string.prepare_change)
        rule.waitUntil(5_000) { dates() == listOf(second) }
        rule.runOnIdle { examsModel.undo() }
        rule.waitUntil(5_000) { dates() == listOf(first) }

        // Al salir, lo último queda guardado para ese examen.
        write("ese lunes falté")
        rule.runOnIdle { store.clear() }
        runBlocking {
            saving.children.forEach { it.join() }
            assertEquals("ese lunes falté", drafts.ofExam(1, exams.exams.first().single().id))
        }
    }

    @Test
    fun el_campo_crece_y_el_cursor_queda_a_la_vista() {
        var text by mutableStateOf("")
        val state = prepareExamUiState(Subject(1, "Redes", "Re", SubjectColor.BLUE), emptyList(), today, emptyList(), null, GoogleState(), Settings(), 6, null)
        rule.setContent { KairosTheme { PrepareExamScreen(state, text, { text = it }, {}, {}, {}, {}, {}, {}) } }
        val field = rule.onNode(hasSetTextAction())
        val before = field.fetchSemanticsNode().size.height
        write("renglón\n".repeat(80))
        val size = field.fetchSemanticsNode().size.height
        assertTrue("$before -> $size", size > before * 4)
        // Nada recorta el texto: lo de abajo se alcanza desplazando.
        rule.onNodeWithText(text(R.string.prepare_sessions)).performScrollTo().assertIsDisplayed()
        write("a".repeat(5_000))
        assertEquals(4_000, text.length)
        rule.onNodeWithText(text(R.string.form_text_full, 4_000)).assertExists()
    }

    @Test
    fun cambiar_la_fecha_no_pisa_lo_escrito_para_otro_examen() {
        val (moved, other) = runBlocking {
            subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE))
            val subject = subjects.subjects.first().single()
            listOf(10L, 20L).map { (exams.save(Exam(subject = subject, date = today.plusDays(it))) as SaveResult.Saved).id }
        }
        runBlocking { drafts.saveOfExam(1, other, "del otro") }
        val viewModel = prepareViewModel()
        rule.setContent { KairosTheme { PrepareExamScreen(viewModel, {}, { _, _, _ -> }, {}, { _, _ -> }, {}) } }
        rule.waitUntil(5_000) { shows(text(R.string.prepare_question)) }
        write("de este")
        runBlocking { exams.save(exams.exams.first().first { it.id == moved }.copy(date = today.plusDays(30))) }
        rule.runOnIdle { store.clear() }
        runBlocking {
            saving.children.forEach { it.join() }
            assertEquals(listOf("de este", "del otro"), listOf(drafts.ofExam(1, moved), drafts.ofExam(1, other)))
        }
    }

    private fun prepareViewModel(): PrepareExamViewModel {
        val factory = viewModelFactory {
            initializer {
                val scope = CoroutineScope(Dispatchers.Default + saving)
                PrepareExamViewModel(1, SavedStateHandle(), subjects.subjects, exams, notes, drafts, flowOf(Settings()), flowOf(GoogleState()), clock, scope) {}
            }
        }
        return ViewModelProvider.create(store, factory)[PrepareExamViewModel::class]
    }

    private fun written(date: LocalDate) = "${date.dayOfMonth} de ${MONTHS[date.monthValue - 1]}"

    private fun write(text: String) = rule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement(text)

    private fun press(@StringRes id: Int) = rule.onNodeWithText(text(id)).performScrollTo().performClick()

    private companion object {
        val MONTHS = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
        )
    }
}
