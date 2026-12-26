package com.luis.kairos.feature.sessions

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.ClassTime
import com.luis.kairos.core.data.InputError
import com.luis.kairos.core.data.SaveResult
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SubjectFormScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val subjects = SubjectRepository(database.subjects(), Clock.systemUTC())
    private val messages = mutableListOf<String>()

    @After
    fun close() = database.close()

    private fun node(@StringRes id: Int) = rule.onNodeWithText(context.getString(id))

    @Test
    fun creaUnaMateriaConLoSugeridoYLetraAl200() {
        val viewModel = SubjectFormViewModel(id = 0, SavedStateHandle(), subjects)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { SubjectFormScreen(viewModel, onClose = {}, onDone = { message, _ -> messages += message }) }
            }
        }
        val save = context.getString(R.string.subject_save)
        rule.waitUntil(5_000) { rule.onAllNodesWithText(save).fetchSemanticsNodes().isNotEmpty() }

        node(R.string.subject_save).assertIsDisplayed().performClick()
        node(R.string.subject_name_empty).assertExists()
        node(R.string.subject_name).performScrollTo().performTextInput("Redes")
        node(R.string.subject_name_empty).assertDoesNotExist()
        rule.onNodeWithContentDescription(context.getString(R.string.subject_color_turquoise)).performScrollTo().assertIsSelected()
        node(R.string.subject_save).performClick()

        rule.waitUntil(5_000) { messages.isNotEmpty() }
        assertEquals(listOf(context.getString(R.string.subject_saved, "Redes")), messages)
        val saved = runBlocking { subjects.subjects.first() }
        assertEquals(listOf(Subject(id = 1, name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE)), saved)
    }

    @Test
    fun registraTresDiasConSuHoraEnUnaSolaMateria() {
        val saved = SavedStateHandle()
        var viewModel by mutableStateOf(SubjectFormViewModel(id = 0, saved, subjects))
        rule.setContent { KairosTheme { SubjectFormScreen(viewModel, onClose = {}, onDone = { message, _ -> messages += message }) } }
        val save = context.getString(R.string.subject_save)
        rule.waitUntil(5_000) { rule.onAllNodesWithText(save).fetchSemanticsNodes().isNotEmpty() }
        node(R.string.subject_name).performTextInput("Redes")
        val days = listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.FRIDAY)
        days.forEach { rule.onNode(hasContentDescription(name(it)) and isToggleable()).performScrollTo().performClick() }

        // Al guardar baja hasta el primer día sin hora.
        node(R.string.subject_save).performClick()
        rule.onAllNodesWithText(context.getString(R.string.form_hour_missing)).assertCountEquals(3)[0].assertIsDisplayed()

        // La segunda hora se agrega y se quita.
        rule.onAllNodesWithContentDescription(context.getString(R.string.subject_hour_add))[0].performClick()
        rule.onAllNodesWithText(context.getString(R.string.form_hour_missing)).assertCountEquals(4)
        rule.onNodeWithContentDescription(context.getString(R.string.subject_hour_remove)).performClick()

        // El reloj del fin abre en la hora del inicio: aceptarla sin girarlo no vale.
        repeat(2) {
            rule.onAllNodesWithText(context.getString(R.string.subject_hour_hint))[0].performClick()
            node(R.string.time_confirm).performClick()
        }
        node(R.string.subject_hour_order).assertIsDisplayed()

        // A medio llenar, Android cierra el proceso.
        rule.runOnIdle { viewModel = SubjectFormViewModel(id = 0, saved, subjects) }
        node(R.string.subject_hour_order).assertExists()
        fun hours(start: Int) = listOf(ClassHours(LocalTime.of(start, 0), LocalTime.of(start + 2, 0)))
        rule.runOnIdle {
            val form = viewModel.uiState.value!!.form
            viewModel.change(days.foldIndexed(form) { index, it, day -> it.with(day, hours(7 + index)) })
        }
        node(R.string.subject_save).performClick()

        rule.waitUntil(5_000) { messages.isNotEmpty() }
        val subject = runBlocking { subjects.subjects.first() }.single()
        assertEquals(days.mapIndexed { index, day -> ClassTime(day, LocalTime.of(7 + index, 0), LocalTime.of(9 + index, 0)) }, subject.classTimes)
        // Inicio lee esta lista; los selectores, la de arriba.
        assertEquals(listOf(subject), runBlocking { subjects.overviews().first() }.map { it.subject })
        days.forEach { day ->
            val state = sessionsUiState(listOf(subject), emptyList(), LocalDateTime.of(2026, 12, 23, 6, 0), PickedDay(day, LocalDate.of(2026, 12, 23)))
            assertEquals(1, state.schedule.size)
        }
    }

    @Test
    fun elRepositorioRechazaUnNombreRepetido() = runBlocking {
        val redes = Subject(name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE)
        assertEquals(SaveResult.Saved(1), subjects.save(redes))
        assertEquals(SaveResult.Invalid(setOf(InputError.NAME_TAKEN)), subjects.save(redes.copy(name = " RÉDES ")))
        assertEquals(SaveResult.Saved(1), subjects.save(redes.copy(id = 1, teacher = "Iván")))
        assertEquals(1, subjects.subjects.first().size)
    }

    private fun name(day: DayOfWeek) = day.getDisplayName(TextStyle.FULL_STANDALONE, context.resources.configuration.locales[0])
}
