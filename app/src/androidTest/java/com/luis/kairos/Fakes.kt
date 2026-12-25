package com.luis.kairos

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow

internal class MemoryPreferences : DataStore<Preferences> {
    override val data = MutableStateFlow(emptyPreferences())
    override suspend fun updateData(transform: suspend (Preferences) -> Preferences) = transform(data.value).also { data.value = it }
}

/** Empieza a las 9:00 de [day]. */
internal class MovableClock(day: LocalDate) : Clock() {
    var now: Instant = day.atTime(9, 0).toInstant(ZoneOffset.UTC)

    fun set(day: LocalDate) {
        now = day.atTime(9, 0).toInstant(ZoneOffset.UTC)
    }

    override fun instant() = now
    override fun getZone(): ZoneId = ZoneOffset.UTC
    override fun withZone(zone: ZoneId) = this
}
