package com.luis.kairos.core.data

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/** Sigue la zona del teléfono aunque cambie con la app abierta; `Clock.systemDefaultZone()` la congela. */
object DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = system(zone)
    override fun instant(): Instant = Instant.now()
}
