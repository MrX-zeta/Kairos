package com.luis.kairos.feature.onboarding

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.KairosTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Con la letra al doble. */
class OnboardingTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var step by mutableStateOf(OnboardingStep.PAGES)
    private var finished = false

    @Before
    fun show() = rule.setContent {
        KairosTheme {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                OnboardingScreen(
                    step,
                    onPagesDone = { step = OnboardingStep.ASK_NOTICES },
                    onAllow = {},
                    onDeny = { step = OnboardingStep.NO_NOTICES },
                    onFinish = { finished = true },
                )
            }
        }
    }

    @Test
    fun recorreLasPaginasYSigueAunqueSeNieguenLosAvisos() {
        rule.onRoot().performTouchInput { swipeLeft() }
        shown(R.string.onboarding_subjects)
        Espresso.pressBack()
        shown(R.string.onboarding_time)
        tap(R.string.onboarding_next)
        tap(R.string.onboarding_next)
        shown(R.string.onboarding_exams)
        rule.onNodeWithContentDescription(context.getString(R.string.onboarding_step, 3, 3)).assertIsDisplayed()
        tap(R.string.onboarding_start)
        shown(R.string.onboarding_notices_text)
        tap(R.string.onboarding_notices_deny)
        shown(R.string.onboarding_no_notices)
        tap(R.string.onboarding_start)
        assertTrue(finished)
    }

    /** Ni la entrada ni el cambio de página hacen esperar a un segundo toque. */
    @Test
    fun losBotonesRespondenAMediaAnimacion() {
        rule.mainClock.autoAdvance = false
        repeat(2) {
            tap(R.string.onboarding_next)
            rule.mainClock.advanceTimeBy(64)
        }
        rule.onNodeWithText(context.getString(R.string.onboarding_start)).assertExists()
        tap(R.string.onboarding_skip)
        assertEquals(OnboardingStep.ASK_NOTICES, step)
    }

    private fun tap(text: Int) = rule.onNodeWithText(context.getString(text)).performClick()

    private fun shown(text: Int) = rule.onNodeWithText(context.getString(text)).assertIsDisplayed()
}
