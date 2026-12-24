package com.luis.kairos.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `lo guardado se lee igual`() = runTest {
        val repository = SettingsRepository(store())
        assertEquals(Settings(), repository.settings.first())
        val changed = Settings(
            focusMinutes = 50,
            shortBreakMinutes = 10,
            longBreakMinutes = 30,
            autoStartBreaks = false,
            keepScreenOn = true,
            timerInNotification = false,
            notifyPhaseChange = false,
            sound = false,
            vibrate = false,
            examWeekNotice = false,
            examDayNotice = false,
            theme = AppTheme.PALE_GOLD,
            mode = AppMode.LIGHT,
            onboardingSeen = true,
        )
        repository.update { changed }
        assertEquals(changed, repository.settings.first())
    }

    @Test
    fun `un valor desconocido vuelve al inicial`() = runTest {
        val store = store()
        store.edit {
            it[intPreferencesKey("focus_minutes")] = 7
            it[stringPreferencesKey("theme")] = "NEON"
            it[stringPreferencesKey("mode")] = "SEPIA"
        }
        assertEquals(Settings(), SettingsRepository(store).settings.first())
    }

    private fun kotlinx.coroutines.test.TestScope.store() =
        PreferenceDataStoreFactory.create(scope = backgroundScope) { folder.newFile("t.preferences_pb").also { it.delete() } }
}
