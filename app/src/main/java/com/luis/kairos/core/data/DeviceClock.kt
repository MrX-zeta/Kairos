package com.luis.kairos.core.data

import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** Sigue la zona del teléfono aunque cambie con la app abierta; `Clock.systemDefaultZone()` la congela. */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}

/** El día de hoy. Mira cada minuto, sin calcular la medianoche: así también ve un cambio de hora o de zona. */
internal fun Clock.today(): Flow<LocalDate> = flow {
    while (true) {
        emit(LocalDate.now(this@today))
        delay(60_000)
    }
}.distinctUntilChanged()
