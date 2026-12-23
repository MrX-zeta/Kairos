package com.luis.kairos.feature.home

import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.timer.TimerEngineTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    private val networks = Subject(5, "Redes", "Re", SubjectColor.entries[1])
    private val ethics = Subject(6, "Ética", "Et", SubjectColor.entries[2])

    private fun onHome(test: suspend TestScope.(TimerEngineTest.Phone, HomeViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val phone = TimerEngineTest.Phone(this)
        test(phone, HomeViewModel(phone.engine, Settings(), emptyFlow(), emptyFlow()))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `cambiar de materia en plena fase se avisa y se deshace`() = onHome { phone, home ->
        phone.engine.selectSubject(networks.id)
        phone.engine.start()
        home.selectSubject(ethics)
        runCurrent()
        assertEquals(SubjectChange(ethics, networks.id), home.changed.value)
        assertEquals(ethics.id, phone.engine.state.value.subjectId)

        home.undo()
        runCurrent()
        assertNull(home.changed.value)
        assertEquals(networks.id, phone.engine.state.value.subjectId)
    }

    @Test
    fun `quitar la materia deja la fase sin ninguna y se deshace`() = onHome { phone, home ->
        phone.engine.selectSubject(networks.id)
        phone.engine.start()
        home.selectSubject(null)
        runCurrent()
        assertEquals(SubjectChange(null, networks.id), home.changed.value)
        assertNull(phone.engine.state.value.subjectId)

        home.undo()
        runCurrent()
        phone.ringAlarm()
        assertEquals(networks.id, phone.dao.rows.single().subjectId)
    }

    @Test
    fun `elegir materia antes de empezar no avisa`() = onHome { phone, home ->
        home.selectSubject(networks)
        runCurrent()
        assertNull(home.changed.value)
        assertEquals(networks.id, phone.engine.state.value.subjectId)
    }
}
