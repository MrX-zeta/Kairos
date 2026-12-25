package com.luis.kairos.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notebook.NotebookNotice
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Con la letra al doble: todo se alcanza desplazando. */
class NotebookScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun cadaEstadoTieneSusBotonesYElErrorDiceSuCodigo() {
        var state by mutableStateOf(NotebookUiState())
        val calls = mutableListOf<String>()
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme {
                    NotebookScreen(state, { calls += "conectar" }, { calls += "desconectar" }, { calls += "wifi=$it" }, { calls += "subir" }, { calls += "atras" })
                }
            }
        }
        press(R.string.classroom_connect)
        press(R.string.notebook_skip)

        state = NotebookUiState(notice = NotebookNotice(NotebookNotice.Cause.SCHOOL_ACCOUNT, "403 CAUSA"))
        rule.onNodeWithText(context.getString(R.string.notebook_school_account, "403 CAUSA")).performScrollTo().assertIsDisplayed()

        state = NotebookUiState(GoogleState(GoogleStatus.CONNECTED, "personal", Instant.now()))
        rule.onNodeWithText(context.getString(R.string.notebook_wifi_only)).performScrollTo().assertIsOff().performClick()
        press(R.string.classroom_reconnect)
        press(R.string.classroom_disconnect)

        // Solo si falta algo.
        rule.onNodeWithText(context.getString(R.string.notebook_send_pending)).assertDoesNotExist()
        state = state.copy(waiting = 2)
        rule.onNodeWithText(context.resources.getQuantityString(R.plurals.notebook_waiting, 2, 2)).performScrollTo().assertIsDisplayed()
        press(R.string.notebook_send_pending)

        state = NotebookUiState(GoogleState(GoogleStatus.RECONNECT, "personal"))
        press(R.string.classroom_reconnect)
        assertEquals(listOf("conectar", "atras", "wifi=true", "conectar", "desconectar", "subir", "conectar"), calls)
    }

    private fun press(text: Int) {
        rule.onNodeWithText(context.getString(text)).performScrollTo().performClick()
    }
}
