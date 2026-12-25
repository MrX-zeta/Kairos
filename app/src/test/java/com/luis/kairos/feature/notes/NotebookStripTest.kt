package com.luis.kairos.feature.notes

import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.notebook.UploadProgress
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class NotebookStripTest {
    private val notebook = SubjectNotebook(7, "notebooks/7", 10)
    private val connected = GoogleState(GoogleStatus.CONNECTED)

    @Test
    fun `sin apuntes no dice nada y sin cuenta ofrece compartir`() {
        assertEquals(null, notebookStrip(emptyList(), null, GoogleState(), false))
        assertEquals(NotebookStrip.Unconnected, notebookStrip(notes(UploadState.WAITING), null, GoogleState(), false))
        assertEquals(NotebookStrip.Reconnect, notebookStrip(notes(UploadState.READY), notebook, GoogleState(GoogleStatus.RECONNECT), false))
    }

    @Test
    fun `cuenta lo que falta y lo que ya está en el cuaderno de ahora`() {
        val some = notes(UploadState.READY, UploadState.READY, UploadState.SENDING, UploadState.WAITING)
        assertEquals(NotebookStrip.Sending(1, 2), notebookStrip(some, notebook, connected, true))
        assertEquals(NotebookStrip.Sending(2, 3), notebookStrip(some, notebook, connected, true, UploadProgress(2, 3, null)))
        assertEquals(NotebookStrip.Waiting(2, true), notebookStrip(some, notebook, connected.copy(wifiOnly = true), false))

        // Cuando ya se mandó todo, falta que Google los lea, conteste o no el último.
        val reading = notes(UploadState.PROCESSING, UploadState.PROCESSING, UploadState.SENDING)
        assertEquals(NotebookStrip.Sending(3, 3), notebookStrip(reading, notebook, connected, true, UploadProgress(3, 3, null)))
        assertEquals(NotebookStrip.Reading(3), notebookStrip(reading, notebook, connected, true, UploadProgress(3, 3, 1f)))
        assertEquals(NotebookStrip.Reading(2), notebookStrip(reading.take(2), notebook, connected, true))
        assertEquals(NotebookStrip.Reading(2), notebookStrip(reading.take(2), notebook, connected, false))

        // Dos quedaron en el del parcial pasado.
        val old = notes(UploadState.READY, UploadState.READY).map { it.copy(notebookId = 3) }
        assertEquals(NotebookStrip.Ready(1, null), notebookStrip(old + notes(UploadState.READY), notebook, connected, false))
        assertEquals(null, notebookStrip(old, notebook, connected, false))
    }

    @Test
    fun `con 45 fuentes avisa cuántos lugares quedan`() {
        val ready = notes(UploadState.READY)
        assertEquals(NotebookStrip.Ready(1, null), notebookStrip(ready, notebook.copy(sources = 44), connected, false))
        assertEquals(NotebookStrip.Ready(1, 5), notebookStrip(ready, notebook.copy(sources = 45), connected, false))
        assertEquals(NotebookStrip.Ready(1, 0), notebookStrip(ready, notebook.copy(sources = 60), connected, false))
    }

    @Test
    fun `lo que se quitó sale con lo que queda`() {
        val some = notes(UploadState.READY, UploadState.REMOVED, UploadState.REMOVED)
        assertEquals(NotebookStrip.Ready(1, null, 2), notebookStrip(some, notebook, connected, false))
        // Borró el cuaderno completo.
        val alone = some.drop(1).map { it.copy(notebookId = null) }
        assertEquals(NotebookStrip.Ready(0, null, 2), notebookStrip(alone, null, connected, false))
        // Lo de parciales pasados no cuenta.
        assertEquals(NotebookStrip.Ready(1, null), notebookStrip(some.map { if (it.upload == UploadState.REMOVED) it.copy(notebookId = 3) else it }, notebook, connected, false))
        // Lo que va subiendo se dice antes.
        assertEquals(NotebookStrip.Waiting(1, false), notebookStrip(some + notes(UploadState.WAITING), notebook, connected, false))
    }

    @Test
    fun `lo que falló se dice antes que lo que espera`() {
        val some = notes(UploadState.WAITING, UploadState.FAILED, UploadState.READY)
        assertEquals(NotebookStrip.Failed(1, some[1]), notebookStrip(some, notebook, connected, false))
        assertEquals(NotebookStrip.Sending(1, 1), notebookStrip(some, notebook, connected, true))
    }

    private fun notes(vararg states: UploadState) = states.mapIndexed { index, state ->
        Note(index.toLong(), 1, NoteKind.CLASS, LocalDate.of(2027, 1, 14), "", NoteType.PHOTO, null, state, notebookId = 7)
    }
}
