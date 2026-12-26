package com.luis.kairos.feature.sessions

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.designsystem.LocalArrival
import com.luis.kairos.core.google.GoogleResult
import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.TextStyle
import kotlinx.coroutines.flow.flowOf
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SessionsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()

    /** El miércoles 23 de diciembre de 2026. */
    private var now = Instant.parse("2026-12-23T10:00:00Z")
    private val clock = object : Clock() {
        override fun instant() = now
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }
    private val viewModel = SessionsViewModel(
        flowOf(listOf(Subject(1, "Redes", "Re", SubjectColor.BLUE))),
        PlannedSessionRepository(database.plannedSessions(), clock),
        clock,
    ) { GoogleResult.Success(0) }

    private val owner = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this)
    }
    private var visible by mutableStateOf(true)
    private var tab by mutableStateOf(SessionsTab.SCHEDULE)
    private var arrival by mutableIntStateOf(1)

    @After
    fun close() = database.close()

    private fun show() {
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        rule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner, LocalArrival provides arrival) {
                KairosTheme {
                    if (visible) SessionsScreen(viewModel, tab, { tab = it }, {}, {}, {}, {}, {}, onClassroom = null, canSync = false, onSynced = {})
                }
            }
        }
        rule.waitForIdle()
    }

    private fun day(day: DayOfWeek) =
        rule.onNodeWithContentDescription(day.getDisplayName(TextStyle.FULL_STANDALONE, context.resources.configuration.locales[0]))

    /** El color del indicador, a un lado de las letras. */
    private fun fill(day: DayOfWeek) = day(day).captureToImage().toPixelMap().let { it[it.width / 2, it.height / 6] }

    /** En el siguiente cuadro, [day] ya está elegido y su indicador ya llegó. */
    private fun checkNextFrame(expected: DayOfWeek, change: () -> Unit) {
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread(change)
        rule.mainClock.advanceTimeByFrame()
        day(expected).assertIsSelected()
        val first = fill(expected)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        day(expected).assertIsSelected()
        assertEquals(fill(expected), first)
    }

    private fun nextDay() {
        now = now.plusSeconds(24 * 60 * 60)
    }

    @Test
    fun alVolverAEntrarOtroDiaAbreEnHoyDesdeElPrimerCuadro() {
        show()
        day(DayOfWeek.WEDNESDAY).assertIsSelected()
        rule.runOnIdle { visible = false }
        rule.waitForIdle()
        nextDay()
        checkNextFrame(DayOfWeek.THURSDAY) { visible = true; arrival = 2 }
    }

    @Test
    fun alVolverALaAppOtroDiaAbreEnHoySinQueElIndicadorViaje() {
        show()
        day(DayOfWeek.MONDAY).performClick().assertIsSelected()
        rule.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        nextDay()
        checkNextFrame(DayOfWeek.THURSDAY) { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
    }

    @Test
    fun elDiaElegidoSeConservaHastaSalirAOtroDestino() {
        show()
        day(DayOfWeek.FRIDAY).performClick().assertIsSelected()
        rule.runOnIdle { tab = SessionsTab.SUBJECTS }
        rule.waitForIdle()
        rule.runOnIdle { tab = SessionsTab.SCHEDULE }
        day(DayOfWeek.FRIDAY).assertIsSelected()

        // Como al editar una materia o al girar: se vuelve a componer, pero no se entró desde la barra.
        rule.runOnIdle { visible = false }
        rule.waitForIdle()
        checkNextFrame(DayOfWeek.FRIDAY) { visible = true }

        rule.runOnIdle { visible = false }
        rule.waitForIdle()
        checkNextFrame(DayOfWeek.WEDNESDAY) { visible = true; arrival = 2 }
    }
}
