package com.luis.kairos.feature.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class NotesScreensTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val today = LocalDate.of(2027, 1, 14)
    private val subject = Subject(1, "Redes", "Re", SubjectColor.BLUE)

    @Test
    fun tocar_abre_y_mantener_pregunta_antes_de_borrar() {
        val note = Note(7, 1, NoteKind.CLASS, today, "a.pdf", NoteType.PDF, "Unidad 2", UploadState.WAITING)
        val calls = mutableListOf<String>()
        rule.setContent {
            KairosTheme {
                NotesScreen(NotesUiState(subject, listOf(note), today), null, {}, {}, { calls += "abrir" }, { calls += "borrar" }, {}, {})
            }
        }
        rule.onNodeWithText("Unidad 2").performClick()
        rule.onNodeWithText("Unidad 2").performTouchInput { longClick() }
        rule.onNodeWithText(context.getString(R.string.notes_delete_title)).assertIsDisplayed()
        assertEquals(listOf("abrir"), calls)
        rule.onNodeWithText(context.getString(R.string.swipe_delete)).performClick()
        assertEquals(listOf("abrir", "borrar"), calls)
    }

    @Test
    fun lo_que_quito_del_cuaderno_se_ve_y_se_puede_volver_a_subir() {
        val notes = listOf(UploadState.READY, UploadState.REMOVED).mapIndexed { index, state ->
            Note(index + 1L, 1, NoteKind.CLASS, today, "$index.pdf", NoteType.PDF, "Unidad ${index + 1}", state)
        }
        var again = 0
        rule.setContent {
            KairosTheme {
                NotesScreen(NotesUiState(subject, notes, today, strip = NotebookStrip.Ready(1, null, removed = 1)), null, {}, {}, {}, {}, {}, {}) {
                    NotebookStripRow(it, { null }, {}, {}, {}, {}, { again++ })
                }
            }
        }
        val onlyPhone = hasStateDescription(context.getString(R.string.notes_only_phone))
        rule.onNodeWithText("Unidad 2").assert(onlyPhone)
        rule.onNodeWithText("Unidad 1").assert(!onlyPhone)
        rule.onNodeWithText(context.resources.getQuantityString(R.plurals.notes_upload_ready, 2, 1, 2)).assertIsDisplayed()
        press(R.string.notes_upload_again)
        assertEquals(1, again)
    }

    @Test
    fun el_temario_se_agrega_se_abre_o_se_lista_segun_cuantos_haya() {
        var state by mutableStateOf(NotesUiState(subject, emptyList(), today))
        val calls = mutableListOf<String>()
        rule.setContent {
            KairosTheme { NotesScreen(state, null, { calls += "foto $it" }, { calls += "archivo $it" }, { calls += "abrir ${it.id}" }, {}, {}, {}) }
        }
        val row = rule.onNodeWithText(context.getString(R.string.notes_syllabus))
        // Los botones de abajo dicen lo mismo, pero son para una clase.
        listOf(R.string.notes_take_photo, R.string.notes_choose_file).forEach { option ->
            row.performClick()
            rule.onNode(hasText(context.getString(option)) and hasAnyAncestor(isPopup())).performClick()
            press(option)
        }
        assertEquals(listOf("foto SYLLABUS", "foto CLASS", "archivo SYLLABUS", "archivo CLASS"), calls)
        calls.clear()

        val notes = (1L..2L).map { Note(it, 1, NoteKind.SYLLABUS, today, "$it.pdf", NoteType.PDF, "Unidad $it", UploadState.READY) }
        state = NotesUiState(subject, notes.take(1), today)
        rule.onNodeWithText("Unidad 1.pdf").performClick()
        assertEquals(listOf("abrir 1"), calls)

        state = NotesUiState(subject, notes, today)
        rule.onNodeWithText("Unidad 2").assertDoesNotExist()
        row.performClick()
        rule.onNodeWithText("Unidad 2").performClick()
        assertEquals(listOf("abrir 1", "abrir 2"), calls)
        row.performClick()
        rule.onNodeWithText("Unidad 2").assertDoesNotExist()
    }

    @Test
    fun la_pestana_empieza_por_la_ultima_clase_y_sigue_con_todas() {
        val now = today.atTime(18, 0)
        val time = ClassTime(DayOfWeek.THURSDAY, LocalTime.of(10, 0), LocalTime.of(12, 0))
        val subjects = listOf(SubjectNotes(subject.copy(id = 2, name = "Bases"), 0, false, null), SubjectNotes(subject.copy(classTimes = listOf(time)), 3, true, 5))
        var state by mutableStateOf(AllNotesUiState(emptyList(), now))
        val calls = mutableListOf<String>()
        rule.setContent {
            KairosTheme { AllNotesScreen(state, { calls += "crear" }, { calls += "abrir $it" }, { calls += "foto $it" }, { calls += "archivo $it" }, { calls += "repasar $it" }) }
        }
        press(R.string.subject_new_title)

        // Sin horario no hay de qué clase venir.
        state = AllNotesUiState(subjects.take(1), now)
        rule.onNodeWithText(context.getString(R.string.notes_last_class)).assertDoesNotExist()
        rule.onNodeWithText(context.getString(R.string.notes_none)).assertIsDisplayed()
        rule.onNodeWithText(context.getString(R.string.notes_no_syllabus)).assertIsDisplayed()

        state = AllNotesUiState(subjects, now)
        rule.onNodeWithText(context.getString(R.string.notes_last_class)).assertIsDisplayed()
        // Arriba y en la lista, con lo suyo.
        rule.onAllNodesWithText("Redes").assertCountEquals(2)[0].performClick()
        rule.onNodeWithContentDescription(context.getString(R.string.notes_take_photo)).performClick()
        rule.onNodeWithContentDescription(context.getString(R.string.notes_choose_file)).performClick()
        press(R.string.study_title)
        rule.onNodeWithText(context.resources.getQuantityString(R.plurals.notes_exam_in_days, 5, 5)).performScrollTo().performClick()
        rule.onNodeWithText("Bases").performScrollTo().performClick()
        assertEquals(listOf("crear", "abrir 1", "foto 1", "archivo 1", "repasar 1", "abrir 1", "abrir 2"), calls)
    }

    private fun press(text: Int) {
        rule.onNodeWithText(context.getString(text)).performClick()
    }
}
