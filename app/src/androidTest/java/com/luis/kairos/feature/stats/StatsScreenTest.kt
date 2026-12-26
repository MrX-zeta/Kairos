package com.luis.kairos.feature.stats

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.then
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.MonthStats
import com.luis.kairos.core.data.Phase
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun lasCeldasNoSeEncimanYSeTocanIgualConNingunAncho() {
        var width by mutableStateOf(360.dp)
        var font by mutableStateOf(1f)
        var month by mutableStateOf(YearMonth.of(2026, 12))
        val state by derivedStateOf { statsUiState(month, MonthStats(emptyMap(), 0, 0, 0, 0, 17, emptyList()), month, month.atEndOfMonth(), null) }
        rule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(width, 800.dp)) then DeviceConfigurationOverride.FontScale(font),
            ) {
                KairosTheme { StatsScreen(state, {}, {}) }
            }
        }
        // Diciembre lleva cinco columnas y noviembre, que empieza en domingo, seis. El último es lo que medían cuadradas, con cinco.
        listOf(
            Cells(360.dp, 1f, 12, 47.2f, 41.3f, 47.2f),
            Cells(360.dp, 1f, 11, 38.3f, 41.2f, 47.2f),
            Cells(412.dp, 1f, 12, 48f, 42f, 48f),
            Cells(412.dp, 1f, 11, 47f, 42f, 48f),
            Cells(360.dp, 2f, 12, 41.9f, 36.6f, 41.9f),
            Cells(360.dp, 2f, 11, 33.9f, 35.9f, 41.9f),
        ).forEach { case ->
            rule.runOnIdle { width = case.screen; font = case.font; month = YearMonth.of(2026, case.month) }
            val days = rule.onAllNodes(isSelectable()).fetchSemanticsNodes().map { it.boundsInRoot }
            assertEquals("$case", month.lengthOfMonth(), days.size)
            val dp = rule.density.density
            days.forEach {
                assertEquals("$case", case.width, it.width / dp, 1f)
                assertEquals("$case", case.height, it.height / dp, 1f)
            }
            days.forEach { a -> days.forEach { b -> if (a !== b) assertFalse("$case", a.overlaps(b)) } }
            // Del centro de un día al del siguiente es lo que se toca.
            val touch = days.map { it.center.y }.distinct().sorted().zipWithNext { a, b -> (b - a) / dp }
            assertEquals("$case", 6, touch.size)
            assertTrue("$case $touch", touch.all { it >= case.before - 1f })
        }
    }

    private data class Cells(val screen: Dp, val font: Float, val month: Int, val width: Float, val height: Float, val before: Float)

    @Test
    fun muestraElDiaTocadoYTambienElFinDeSemana() {
        val saturday = LocalDate.of(2026, 12, 19)
        runBlocking {
            study(today.minusDays(7), sessions = 8)
            study(saturday, sessions = 1)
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

        // El sábado tiene su celda, y TalkBack dice su fecha.
        val date = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(context.resources.configuration.locales[0]).format(saturday)
        val one = context.resources.getQuantityString(R.plurals.session_count, 1, 1)
        val short = context.getString(R.string.stats_day_detail, one, context.getString(R.string.duration_minutes, 25))
        val weekend = rule.onNodeWithContentDescription(context.getString(R.string.stats_day_detail, date, short))
        weekend.performScrollTo().performClick()
        weekend.assertIsSelected()
        rule.onNodeWithText(short).assertExists()
    }
}
