package com.luis.kairos.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.AppMode
import com.luis.kairos.core.data.AppTheme
import com.luis.kairos.core.data.SessionLogRepository
import com.luis.kairos.core.data.SessionRecord
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.SettingsRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.timer.TimerClock
import com.luis.kairos.core.timer.TimerEffects
import com.luis.kairos.core.timer.TimerEngine
import com.luis.kairos.core.timer.TimerState
import com.luis.kairos.core.timer.TimerStore
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Con la letra al doble y sin tocar los datos de la app. */
class SettingsTest {
    @get:Rule
    val rule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val repository by lazy { SettingsRepository(store("settings")) }
    private val timer by lazy {
        TimerEngine(TimerStore(store("timer")), repository, SessionLogRepository(database.sessionLog(), Clock.systemUTC()), StillClock, NoEffects)
    }

    @After
    fun close() = database.close()

    private fun store(name: String) = PreferenceDataStoreFactory.create { folder.root.resolve("$name.preferences_pb") }

    @Test
    fun cambiaLosMinutosDelRelojYGuardaLosInterruptores() {
        val viewModel = SettingsViewModel(Settings(), repository, timer)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { SettingsScreen(viewModel, GoogleStatus.DISCONNECTED, GoogleStatus.DISCONNECTED, {}, {}, {}, {}, {}) }
            }
        }
        // El 10 de Concentración; el otro es de Descanso.
        val ten = context.resources.getQuantityString(R.plurals.settings_minutes, 10, 10)
        rule.onAllNodesWithContentDescription(ten).onFirst().performScrollTo().performClick()
        rule.waitUntil(WAIT_MS) { timer.state.value.durationMs == 600_000L }

        val sound = rule.onNodeWithText(context.getString(R.string.settings_sound))
        sound.performScrollTo().assertIsOn().performClick()
        rule.waitUntil(WAIT_MS) { runBlocking { !repository.settings.first().sound } }
        sound.assertIsOff()
        assertEquals(Settings(focusMinutes = 10, sound = false), runBlocking { repository.settings.first() })
    }

    @Test
    fun cambiaElEstiloSuColorYElModo() {
        val viewModel = SettingsViewModel(Settings(), repository, timer)
        rule.setContent {
            val settings by viewModel.uiState.collectAsStateWithLifecycle()
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme(settings.theme, light = settings.mode == AppMode.LIGHT) { AppearanceScreen(viewModel, {}) }
            }
        }
        fun choose(text: Int, theme: AppTheme) {
            val option = rule.onNode(isSelectable() and hasText(context.getString(text)))
            option.performScrollTo().performClick()
            rule.waitUntil(WAIT_MS) { viewModel.uiState.value.theme == theme }
            option.assertIsSelected()
        }
        choose(R.string.style_cesium, AppTheme.GROUPS)
        choose(R.string.theme_pale_gold, AppTheme.PALE_GOLD)
        // Tocar el estilo que ya está no regresa a su primer color.
        choose(R.string.style_cesium, AppTheme.PALE_GOLD)
        assertEquals(AppTheme.PALE_GOLD, runBlocking { repository.settings.first() }.theme)

        rule.onNodeWithText(context.getString(R.string.mode_dark)).performScrollTo().assertIsSelected()
        val light = rule.onNodeWithText(context.getString(R.string.mode_light))
        light.performClick()
        rule.waitUntil(WAIT_MS) { viewModel.uiState.value.mode == AppMode.LIGHT }
        light.assertIsSelected()
        assertEquals(AppMode.LIGHT, runBlocking { repository.settings.first() }.mode)
    }

    private companion object {
        /** En un emulador lento, guardar tarda más que el segundo de siempre. */
        const val WAIT_MS = 5_000L
    }

    private object StillClock : TimerClock {
        override fun elapsedMs() = 0L
        override fun wallMs() = 0L
        override fun bootCount() = 1
    }

    private object NoEffects : TimerEffects {
        override suspend fun apply(state: TimerState) = Unit
        override suspend fun onPhaseEnded(ended: SessionRecord, next: TimerState) = Unit
    }
}
