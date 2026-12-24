package com.luis.kairos.core.notebook

import com.luis.kairos.core.database.NoteEntity
import java.time.Clock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Cómo va lo que se manda de una materia. [sent] va de 0 a 1; es nulo mientras se pregunta cuánto tenía ya Google. */
data class UploadProgress(val current: Int, val total: Int, val sent: Float?)

/** Cinco veces por segundo: más no se nota. */
private const val EVERY_MS = 200L

/**
 * Cuánto se ha mandado de cada materia, por tandas: lo que faltaba al empezar. Lo que se agrega después va en la que
 * sigue, para que la línea no retroceda. Vive en memoria, porque cambia demasiado para anotarlo en la base.
 */
class UploadMeter(private val clock: Clock, private val size: (NoteEntity) -> Long) {
    private class Batch(val sizes: Map<Long, Long>) {
        val sent = mutableMapOf<Long, Long>()
        var done = 0
        var shown: Float? = null
    }

    private val batches = mutableMapOf<Long, Batch>()
    private val current = MutableStateFlow(emptyMap<Long, UploadProgress>())
    private var shownAt = 0L

    /** Por materia. Vacío si no se está subiendo. */
    val progress: StateFlow<Map<Long, UploadProgress>> = current

    /** Antes de cada paso: [pending] es todo lo que falta mandar y [next], lo que sigue. */
    fun update(pending: List<NoteEntity>, next: NoteEntity) {
        val bySubject = pending.groupBy { it.subjectId }
        batches.keys.retainAll(bySubject.keys)
        bySubject.forEach { (subjectId, notes) ->
            val left = notes.map { it.id }.toSet()
            val batch = batches[subjectId]?.takeIf { it.sizes.keys.any(left::contains) && (next.subjectId != subjectId || next.id in it.sizes) }
                ?: Batch(notes.associate { it.id to size(it) }).also { batches[subjectId] = it }
            // Lo que ya no falta llegó, falló o se borró: en los tres casos no queda nada que mandar.
            val gone = batch.sizes - left
            batch.sent += gone
            batch.done = gone.size
            // Se cortó a la mitad y aún no se sabe dónde.
            if (notes.none { it.uploadLink != null && it.id in batch.sizes && it.id !in batch.sent }) batch.advance()
        }
        show()
    }

    /** Google ya tiene [bytes] de [note]. */
    fun sent(note: NoteEntity, bytes: Long) {
        val batch = batches[note.subjectId] ?: return
        val first = batch.shown == null
        batch.sent[note.id] = bytes
        batch.advance()
        if (first || bytes == batch.sizes[note.id] || clock.millis() - shownAt !in 0 until EVERY_MS) show()
    }

    /** Deja de subir. Si no terminó, la tanda sigue donde iba en el próximo intento. */
    fun stop(finished: Boolean) {
        if (finished) batches.clear()
        current.value = emptyMap()
    }

    /** Un envío que se repite no baja la línea. */
    private fun Batch.advance() {
        val total = sizes.values.sum().coerceAtLeast(1)
        shown = maxOf(shown ?: 0f, sent.values.sum().toFloat() / total)
    }

    private fun show() {
        shownAt = clock.millis()
        current.value = batches.mapValues { (_, batch) -> UploadProgress((batch.done + 1).coerceAtMost(batch.sizes.size), batch.sizes.size, batch.shown) }
    }
}
