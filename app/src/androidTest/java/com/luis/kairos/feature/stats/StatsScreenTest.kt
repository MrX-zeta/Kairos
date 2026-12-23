package com.luis.kairos.feature.stats

import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test

class StatsScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 23)
    private val clock = Clock.fixed(today.atTime(20, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC)
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val log = SessionLogRepository(database.sessionLog(), clock)

    @After
    fun close() = database.close()

    /** Concentraciones completas de 25 minutos, desde las 9:00. */
    private suspend fun study(day: LocalDate, sessions: Int) = repeat(sessions) {
        val start = day.atTime(9, 0).plusMinutes(it * 30L).toInstant(ZoneOffset.UTC)
        val length = Duration.ofMinutes(25)
        log.record(SessionRecord(null, Phase.FOCUS, start, start + length, length.toMillis(), length.toMillis(), completed = true))
    }

    @Test
    fun muestraElDiaTocadoYSumaElFinDeSemana() {
        runBlocking {
            study(today.minusDays(7), sessions = 8)
            // Domingo: no sale en el mapa, pero sí en el resumen.
            study(LocalDate.of(2026, 12, 20), sessions = 1)
        }
        val viewModel = StatsViewModel(log, clock)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { StatsScreen(viewModel) }
            }
        }
        val focus = context.getString(R.string.duration_hours_minutes, 3, 45)
        rule.waitUntil { rule.onAllNodesWithText(focus).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText(context.getString(R.string.stats_active_days_value, 2, 18)).assertExists()

        val sessions = context.resources.getQuantityString(R.plurals.session_count, 8, 8)
        val detail = context.getString(R.string.stats_day_detail, sessions, context.getString(R.string.duration_hours_minutes, 3, 20))
        rule.onNodeWithText(detail).assertDoesNotExist()
        val day = rule.onNode(isSelectable() and hasContentDescription(detail, substring = true))
        day.performClick()
        day.assertIsSelected()
        rule.onNodeWithText(detail).assertExists()
        // Otro toque lo suelta.
        day.performClick()
        rule.onNodeWithText(detail).assertDoesNotExist()
    }
}
