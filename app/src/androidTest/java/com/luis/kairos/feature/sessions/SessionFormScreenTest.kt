package com.luis.kairos.feature.sessions

import androidx.annotation.StringRes
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SessionFormScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val clock = Clock.fixed(today.atTime(9, 30).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val subjects = SubjectRepository(database.subjects(), clock)
    private val sessions = PlannedSessionRepository(database.plannedSessions(), clock)

    @After
    fun close() = database.close()

    private fun node(@StringRes id: Int) = rule.onNodeWithText(context.getString(id))

    @Test
    fun programaUnaSesionConLetraAl200() {
        val networks = runBlocking {
            listOf("Redes", "Cálculo").forEach { subjects.save(Subject(name = it, symbol = "Aa", color = SubjectColor.BLUE)) }
            subjects.subjects.first().first { it.name == "Redes" }
        }
        val messages = mutableListOf<String>()
        val viewModel =
            SessionFormViewModel(id = 0, SavedStateHandle(), sessions, subjects.subjects, flowOf(Settings()), clock)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { SessionFormScreen(viewModel, onAddSubject = {}, onClose = {}, onDone = { message, _ -> messages += message }) }
            }
        }
        val save = context.getString(R.string.session_save)
        rule.waitUntil { rule.onAllNodesWithText(save).fetchSemanticsNodes().isNotEmpty() }

        node(R.string.session_save).performClick()
        node(R.string.session_subject_missing).assertExists()
        node(R.string.form_hour_missing).assertExists()
        rule.onNodeWithText("Redes").performScrollTo().performClick()
        node(R.string.session_subject_missing).assertDoesNotExist()
        // El reloj abre a mediodía.
        node(R.string.form_hour_missing).performScrollTo().performClick()
        node(R.string.time_confirm).performClick()
        rule.onNodeWithContentDescription(context.getString(R.string.session_fewer)).performScrollTo().performClick()
        node(R.string.session_save).performClick()

        rule.waitUntil { messages.isNotEmpty() }
        assertEquals(listOf(context.getString(R.string.session_saved, "Redes")), messages)
        val saved = runBlocking { sessions.observeFrom(today).first() }
        assertEquals(listOf(PlannedSession(1, networks, today, LocalTime.NOON, count = 3)), saved)
    }
}
