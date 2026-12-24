package com.luis.kairos.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.classroom.ClassroomState
import com.luis.kairos.core.classroom.ClassroomStatus
import com.luis.kairos.core.data.longDate
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Con la letra al doble: todo se alcanza desplazando. */
class ClassroomScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private var state by mutableStateOf(ClassroomUiState())
    private val calls = mutableListOf<String>()

    @Test
    fun cadaEstadoTieneSusBotones() {
        show()
        press(R.string.classroom_connect)
        press(R.string.classroom_skip)
        assertEquals(listOf("conectar", "atras"), calls)

        become(ClassroomStatus.RECONNECT)
        press(R.string.classroom_reconnect)
        press(R.string.classroom_disconnect)
        assertEquals(listOf("conectar", "atras", "conectar", "desconectar"), calls)

        calls.clear()
        become(ClassroomStatus.BLOCKED)
        press(R.string.classroom_add_by_hand)
        press(R.string.classroom_retry)
        assertEquals(listOf("examen", "conectar"), calls)
    }

    @Test
    fun conectadoDiceCuandoTocaVolverAEntrar() {
        show()
        val entered = Instant.now()
        state = ClassroomUiState(ClassroomState(ClassroomStatus.CONNECTED, authorizedAt = entered))
        val date = entered.atZone(ZoneId.systemDefault()).toLocalDate().plusDays(7)
        rule.onNodeWithText(context.getString(R.string.classroom_expiry, context.resources.longDate(date)))
            .performScrollTo().assertIsDisplayed()
        press(R.string.classroom_reconnect)
        press(R.string.classroom_sync)
        val detect = rule.onNodeWithText(context.getString(R.string.classroom_detect))
        detect.performScrollTo().assertIsOn().performClick()
        press(R.string.classroom_courses)
        assertEquals(listOf("conectar", "buscar", "detectar=false", "elegir"), calls)
        state = state.copy(classroom = state.classroom.copy(detectExams = false))
        detect.assertIsOff()
        // Sin detectar no hay nada que buscar.
        rule.onNodeWithText(context.getString(R.string.classroom_sync)).assertDoesNotExist()
    }

    @Test
    fun explicaLoQueFalloYMientrasTrabajaNoResponde() {
        show()
        state = ClassroomUiState(notice = ClassroomNotice.OFFLINE)
        rule.onNodeWithText(context.getString(R.string.classroom_offline)).performScrollTo().assertIsDisplayed()
        state = ClassroomUiState(busy = ClassroomWork.CONNECT)
        press(R.string.classroom_connect)
        rule.onNodeWithText(context.getString(R.string.classroom_connect))
            .assert(hasStateDescription(context.getString(R.string.classroom_wait)))
        assertEquals(emptyList<String>(), calls)
    }

    private fun show() = rule.setContent {
        DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
            KairosTheme {
                ClassroomScreen(
                    state,
                    onConnect = { calls += "conectar" },
                    onSync = { calls += "buscar" },
                    onDisconnect = { calls += "desconectar" },
                    onDetectExams = { calls += "detectar=$it" },
                    onChooseCourses = { calls += "elegir" },
                    onAddExam = { calls += "examen" },
                    onBack = { calls += "atras" },
                )
            }
        }
    }

    private fun become(status: ClassroomStatus) {
        state = ClassroomUiState(ClassroomState(status))
    }

    private fun press(text: Int) {
        rule.onNodeWithText(context.getString(text)).performScrollTo().performClick()
    }
}
