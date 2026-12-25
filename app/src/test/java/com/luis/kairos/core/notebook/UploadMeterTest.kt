package com.luis.kairos.core.notebook

import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.database.NoteEntity
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class UploadMeterTest {
    private var now = 1_000L
    private val clock = object : Clock() {
        override fun instant(): Instant = Instant.ofEpochMilli(now)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId) = this
    }

    /** Cada apunte pesa cien veces su número. */
    private val meter = UploadMeter(clock) { it.id * 100 }

    private fun note(id: Long, subject: Long = 1, link: String? = null) =
        NoteEntity(id, subject, NoteKind.CLASS, 0, "$id", NoteType.PDF, null, UploadState.WAITING, uploadLink = link, createdAt = 0)

    private fun shown(subject: Long = 1) = meter.progress.value[subject]

    @Test
    fun `avanza con los bytes de todo lo pendiente y no por archivo`() {
        val (one, two, three) = List(3) { note(it + 1L) }
        meter.update(listOf(one, two, three), one)
        assertEquals(UploadProgress(1, 3, 0f), shown())
        meter.sent(one, 100)
        assertEquals(UploadProgress(1, 3, 100 / 600f), shown())
        meter.update(listOf(two, three), two)
        assertEquals(UploadProgress(2, 3, 100 / 600f), shown())
        // El segundo falló o se borró: ya no queda nada suyo que mandar.
        meter.update(listOf(three), three)
        assertEquals(UploadProgress(3, 3, 300 / 600f), shown())
        meter.stop(finished = true)
        assertEquals(null, shown())
    }

    @Test
    fun `un envío cortado cuenta desde el principio y nunca retrocede`() {
        val cut = note(4, link = "x")
        meter.update(listOf(cut, note(6)), cut)
        // Todavía no se sabe cuánto tenía Google.
        assertEquals(UploadProgress(1, 2, null), shown())
        meter.sent(cut, 300)
        assertEquals(UploadProgress(1, 2, 0.3f), shown())

        // Se corta otra vez y Google recibió menos de lo que salió.
        meter.stop(finished = false)
        assertEquals(null, shown())
        meter.update(listOf(cut, note(6)), cut)
        assertEquals(UploadProgress(1, 2, 0.3f), shown())
        now += 1_000
        meter.sent(cut, 100)
        assertEquals(UploadProgress(1, 2, 0.3f), shown())
        meter.sent(cut, 400)
        assertEquals(UploadProgress(1, 2, 0.4f), shown())
    }

    @Test
    fun `lo que se agrega a media tanda va en la que sigue`() {
        meter.update(listOf(note(1), note(2)), note(1))
        meter.sent(note(1), 100)
        meter.update(listOf(note(2), note(3)), note(2))
        assertEquals(UploadProgress(2, 2, 100 / 300f), shown())
        meter.update(listOf(note(3)), note(3))
        assertEquals(UploadProgress(1, 1, 0f), shown())
    }

    @Test
    fun `cada materia lleva la suya`() {
        meter.update(listOf(note(1), note(2, subject = 2)), note(1))
        meter.sent(note(1), 100)
        assertEquals(listOf(1f, 0f), listOf(shown(1)?.sent, shown(2)?.sent))
        meter.update(listOf(note(2, subject = 2)), note(2, subject = 2))
        assertEquals(null, shown(1))
    }

    @Test
    fun `cambia como máximo cinco veces por segundo`() {
        val big = note(100)
        meter.update(listOf(big), big)
        val seen = mutableSetOf(shown())
        // Un segundo, con un aviso por milisegundo.
        repeat(1_000) {
            now++
            meter.sent(big, it + 1L)
            seen += shown()
        }
        assertEquals(1 + 5, seen.size)
        // Al terminar no espera.
        meter.sent(big, 10_000)
        assertEquals(1f, shown()?.sent)
    }
}
