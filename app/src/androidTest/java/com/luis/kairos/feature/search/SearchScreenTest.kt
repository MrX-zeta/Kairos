package com.luis.kairos.feature.search

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.SearchRepository
import com.luis.kairos.core.data.SearchResult
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SearchScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val clock = Clock.systemUTC()
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val subjects = SubjectRepository(database.subjects(), clock)
    private val exams = ExamRepository(database.exams(), clock)
    private val search = SearchRepository(subjects.subjects, exams.upcoming(), database.searchRecents(), clock) {
        context.getString(R.string.search_exam, it)
    }

    @After
    fun close() = database.close()

    @Test
    fun abreLoElegidoYLoRecuerda() {
        runBlocking {
            subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE, teacher = "Mtra. Elena Ríos"))
            exams.save(Exam(subject = subjects.subjects.first().single(), date = LocalDate.now(clock).plusDays(6)))
        }
        val opened = mutableListOf<String>()
        val viewModel = SearchViewModel(SavedStateHandle(), search)
        rule.setContent {
            KairosTheme { SearchScreen(viewModel, { opened += "materia $it" }, { opened += "examen $it" }, onBack = {}) }
        }
        fun find(query: String, result: String) {
            rule.onNode(hasSetTextAction()).performTextInput(query)
            rule.waitUntil { rule.onAllNodesWithText(result).fetchSemanticsNodes().isNotEmpty() }
            rule.onNodeWithText(result).performClick()
            rule.onNodeWithContentDescription(context.getString(R.string.search_clear)).performClick()
        }

        val exam = context.getString(R.string.search_exam, "Redes")
        find("red", exam)
        // Se encontró por quien la da: eso se recuerda.
        find("rios", "Redes")
        assertEquals(listOf("examen 1", "materia 1"), opened)
        rule.waitUntil { rule.onAllNodesWithText("Mtra. Elena Ríos").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(listOf("Mtra. Elena Ríos", exam), runBlocking { search.recents.first() })

        rule.onNodeWithContentDescription(context.getString(R.string.search_recent_forget, exam)).performClick()
        rule.waitUntil { rule.onAllNodesWithText(exam).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Mtra. Elena Ríos").performClick()
        rule.waitUntil { rule.onAllNodesWithText("Redes").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun losResultadosSeVenDesdeElPrimero() {
        val recents = listOf("Redes", "Cálculo")
        var state by mutableStateOf(SearchUiState("", recents = recents))
        rule.setContent { KairosTheme { SearchScreen(state.query, state, {}, {}, {}, {}, {}) } }
        rule.onNodeWithText("Cálculo").assertIsDisplayed()
        val results = List(20) { SearchResult.OfSubject(Subject(id = it.toLong(), name = "Materia $it", symbol = "Ma", color = SubjectColor.BLUE)) }
        rule.runOnIdle { state = SearchUiState("ma", results, recents) }
        rule.onNodeWithText("Materia 0").assertIsDisplayed()
    }
}
