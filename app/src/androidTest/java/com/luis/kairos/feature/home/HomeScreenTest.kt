package com.luis.kairos.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectOverview
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.SessionAction
import com.luis.kairos.core.timer.TimerState
import com.luis.kairos.core.timer.TimerStatus
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private var timer by mutableStateOf(TimerState())
    private val actions = mutableListOf<SessionAction>()
    private val selected = mutableListOf<Long?>()
    private var subjects = emptyList<SubjectOverview>()
    private var ended = 0
    private var added = 0

    private fun show(fontScale: Float = 1f) = rule.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
            KairosTheme {
                HomeScreen(
                    homeUiState(timer, Settings(), subjects),
                    remainingMs = { timer.durationMs },
                    onAction = { actions += it },
                    onEnd = { ended++ },
                    onSelectSubject = { selected += it?.id },
                    onSettings = {},
                    onAddSubject = { added++ },
                )
            }
        }
    }

    private fun text(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun tap(id: Int) {
        rule.onNodeWithText(text(id)).performScrollTo().assertIsDisplayed().performClick()
    }

    @Test
    fun cadaEstadoMuestraSusDosBotones() {
        show()
        tap(R.string.timer_start)
        tap(R.string.timer_rest)
        timer = TimerState(status = TimerStatus.RUNNING)
        tap(R.string.timer_pause)
        timer = TimerState(Phase.SHORT_BREAK, TimerStatus.PAUSED, session = 2)
        tap(R.string.timer_resume)
        tap(R.string.timer_concentrate)

        assertEquals(
            listOf(SessionAction.START, SessionAction.BREAK, SessionAction.PAUSE, SessionAction.RESUME, SessionAction.FOCUS),
            actions,
        )
    }

    @Test
    fun enPausaSePuedeTerminarConfirmando() {
        timer = TimerState(Phase.SHORT_BREAK, TimerStatus.PAUSED, session = 2)
        show()
        tap(R.string.timer_end)
        rule.onNodeWithText(text(R.string.home_end_cancel)).performClick()
        rule.onNodeWithText(text(R.string.home_end_title)).assertDoesNotExist()
        assertEquals(0, ended)

        tap(R.string.timer_end)
        rule.onNodeWithText(text(R.string.home_end_confirm)).performClick()
        assertEquals(1, ended)

        timer = TimerState(status = TimerStatus.RUNNING)
        rule.onNodeWithText(text(R.string.timer_end)).assertDoesNotExist()
    }

    @Test
    fun laMateriaEnCursoSeQuitaYTalkBackLoDice() {
        subjects = listOf(1L, 2L).map { SubjectOverview(Subject(it, "Materia $it", "M$it", SubjectColor.entries[0]), 1, 0, null) }
        timer = TimerState(subjectId = 1)
        show()
        assertEquals(listOf(R.string.home_clear_subject, R.string.home_select_subject).map(::text), listOf(1, 2).map { id ->
            val card = rule.onNodeWithText("Materia $id").performScrollTo().performClick()
            card.fetchSemanticsNode().config[SemanticsActions.OnClick].label
        })
        assertEquals(listOf(null, 2L), selected)
    }

    @Test
    fun conLetraAl200SeLlegaATodo() {
        show(fontScale = 2f)
        tap(R.string.timer_start)
        tap(R.string.timer_rest)
        tap(R.string.home_empty_title)

        assertEquals(listOf(SessionAction.START, SessionAction.BREAK), actions)
        assertEquals(1, added)
    }
}
