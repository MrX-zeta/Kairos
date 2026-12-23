package com.luis.kairos.core.classroom

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.luis.kairos.core.data.FakePreferences
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ClassroomStoreTest {
    @Test
    fun `empieza sin conectar, guarda todo y vence a los siete días`() = runTest {
        val preferences = FakePreferences()
        val store = ClassroomStore(preferences)
        assertEquals(ClassroomState(), store.state.first())

        val changed = ClassroomState(
            ClassroomStatus.CONNECTED,
            authorizedAt = Instant.parse("2026-12-23T15:30:00Z"),
            checkedAt = Instant.parse("2026-12-24T15:30:00Z"),
            detectExams = false,
        )
        store.update { changed }
        assertEquals(changed, store.state.first())
        assertEquals(Instant.parse("2026-12-30T15:30:00Z"), changed.expiresAt)

        store.update { ClassroomState() }
        assertEquals(ClassroomState(), store.state.first())

        preferences.edit { it[stringPreferencesKey("status")] = "OTRO" }
        assertEquals(ClassroomStatus.DISCONNECTED, store.state.first().status)
    }
}
