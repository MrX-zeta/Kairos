package com.luis.kairos.core.google

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.luis.kairos.core.data.FakePreferences
import java.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleStoreTest {
    @Test
    fun `empieza sin conectar, guarda todo y vence a los siete días`() = runTest {
        val preferences = FakePreferences()
        val store = GoogleStore(preferences)
        assertEquals(GoogleState(), store.state.first())

        val changed = GoogleState(
            GoogleStatus.CONNECTED,
            account = "personal",
            authorizedAt = Instant.parse("2026-12-23T15:30:00Z"),
            checkedAt = Instant.parse("2026-12-24T15:30:00Z"),
            detectExams = false,
            wifiOnly = true,
        )
        store.update { changed }
        assertEquals(changed, store.state.first())
        assertEquals(Instant.parse("2026-12-30T15:30:00Z"), changed.expiresAt)

        store.update { GoogleState() }
        assertEquals(GoogleState(), store.state.first())

        preferences.edit { it[stringPreferencesKey("status")] = "OTRO" }
        assertEquals(GoogleStatus.DISCONNECTED, store.state.first().status)
    }

    @Test
    fun `una conexión sin cuenta guardada cuenta como cualquiera`() = runTest {
        val store = GoogleStore(FakePreferences())
        assertFalse(store.uses("escuela"))
        store.update { GoogleState(GoogleStatus.CONNECTED) }
        assertTrue(store.uses("escuela"))
        store.update { it.copy(account = "personal") }
        assertFalse(store.uses("escuela"))
        assertTrue(store.uses("personal"))
        assertTrue(store.uses(null))
    }
}
