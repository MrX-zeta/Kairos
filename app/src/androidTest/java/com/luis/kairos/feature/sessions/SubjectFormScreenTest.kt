package com.luis.kairos.feature.sessions

import androidx.annotation.StringRes
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import java.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SubjectFormScreenTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val subjects = SubjectRepository(database.subjects(), Clock.systemUTC())
    private val messages = mutableListOf<String>()

    @After
    fun close() = database.close()

    private fun node(@StringRes id: Int) = rule.onNodeWithText(context.getString(id))

    @Test
    fun creaUnaMateriaConLoSugeridoYLetraAl200() {
        val viewModel = SubjectFormViewModel(id = 0, SavedStateHandle(), subjects)
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { SubjectFormScreen(viewModel, onClose = {}, onDone = { messages += it }) }
            }
        }
        val save = context.getString(R.string.subject_save)
        rule.waitUntil { rule.onAllNodesWithText(save).fetchSemanticsNodes().isNotEmpty() }

        node(R.string.subject_save).assertIsDisplayed().performClick()
        node(R.string.subject_name_empty).assertExists()
        node(R.string.subject_name).performScrollTo().performTextInput("Redes")
        node(R.string.subject_name_empty).assertDoesNotExist()
        rule.onNodeWithContentDescription(context.getString(R.string.subject_color_turquoise)).performScrollTo().assertIsSelected()
        node(R.string.subject_save).performClick()

        rule.waitUntil { messages.isNotEmpty() }
        assertEquals(listOf(context.getString(R.string.subject_saved, "Redes")), messages)
        val saved = runBlocking { subjects.subjects.first() }
        assertEquals(listOf(Subject(id = 1, name = "Redes", symbol = "Re", color = SubjectColor.TURQUOISE)), saved)
    }
}
