package com.luis.kairos.feature.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
    private var added = 0

    private fun show(fontScale: Float = 1f) = rule.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
            KairosTheme {
                HomeScreen(
                    homeUiState(timer, Settings(), emptyList()),
                    remainingMs = { timer.durationMs },
                    onAction = { actions += it },
                    onSelectSubject = {},
                    onSettings = {},
                    onAddSubject = { added++ },
                )
            }
        }
    }

    private fun tap(id: Int) {
        val text = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)
        rule.onNodeWithText(text).performScrollTo().assertIsDisplayed().performClick()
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
    fun conLetraAl200SeLlegaATodo() {
        show(fontScale = 2f)
        tap(R.string.timer_start)
        tap(R.string.timer_rest)
        tap(R.string.home_empty_title)

        assertEquals(listOf(SessionAction.START, SessionAction.BREAK), actions)
        assertEquals(1, added)
    }
}
