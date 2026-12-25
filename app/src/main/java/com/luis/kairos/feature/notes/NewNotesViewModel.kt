package com.luis.kairos.feature.notes

import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.notes.MAX_FILES
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.NoteRepository
import com.luis.kairos.core.notes.Refusal
import com.luis.kairos.core.notes.RefusedFile
import com.luis.kairos.core.notes.Taken
import java.io.Serializable
import java.time.Clock
import java.time.LocalDateTime
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Una dirección de otra app o, si es de la [camera], el nombre del archivo que dejó. */
private data class Pending(val source: String, val camera: Boolean = false) : Serializable

/**
 * El paso 1 de «Preparar repaso» y en cuál se va. Las fotos y los archivos se revisan antes de guardarlos. Se copian al llegar: el permiso para leerlos es de la
 * otra app y puede terminar. Sobreviven a que Android cierre Kairos mientras la cámara está abierta.
 */
class NewNotesViewModel(
    private val savedState: SavedStateHandle,
    private val noteFiles: NoteFiles,
    private val notes: NoteRepository,
    subjects: Flow<List<Subject>>,
    clock: Clock,
    initial: NewNotesForm = NewNotesForm(),
    step: Int = 0,
    /** Los archivos con los que se abre. */
    shared: List<Uri> = emptyList(),
) : ViewModel() {
    private val now = LocalDateTime.now(clock)
    private val files = savedState.getMutableStateFlow("files", emptyList<NewNote>())
    private val refused = savedState.getMutableStateFlow("refused", emptyList<RefusedFile>())
    private val pending = savedState.getMutableStateFlow("pending", shared.toPending())
    private val form = savedState.getMutableStateFlow("form", initial)
    private val attempted = savedState.getMutableStateFlow("attempted", false)
    private val step = savedState.getMutableStateFlow("step", step)
    private val saved = savedState.getMutableStateFlow("saved", false)
    private val finished = MutableStateFlow(false)
    private var saving = false
    private var copying: Job? = null

    /** Nulo mientras se leen las materias. */
    val uiState: StateFlow<NewNotesUiState?> = combine(
        combine(files, refused, pending, ::Triple),
        form,
        subjects,
        combine(this.step, attempted, ::Pair),
        combine(saved, finished, ::Pair),
    ) { (files, refused, pending), form, subjects, (step, attempted), (saved, finished) ->
        newNotesUiState(form, subjects, now).copy(
            files = files,
            refused = refused,
            working = pending.isNotEmpty(),
            step = step,
            showErrors = attempted,
            saved = saved,
            finished = finished,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        if (shared.size > MAX_FILES && refused.value.isEmpty()) refused.value = listOf(RefusedFile(null, Refusal.TOO_MANY))
        // Tras un cierre a medias, lo que Android ya borró no se muestra.
        files.value = files.value.filter { noteFiles.file(it.file).exists() }
        copy()
    }

    fun add(uris: List<Uri>) = enqueue(uris.toPending())

    /** Dónde debe dejar la cámara la siguiente foto. */
    fun newPhoto(): Uri = noteFiles.newPhoto().let {
        savedState["photo"] = it
        noteFiles.uri(it)
    }

    fun onPhoto(taken: Boolean) {
        val name = savedState.remove<String>("photo") ?: return
        if (taken) enqueue(listOf(Pending(name, camera = true))) else noteFiles.delete(name)
    }

    fun remove(note: NewNote) {
        files.value -= note
        noteFiles.delete(note.file)
    }

    fun change(change: (NewNotesForm) -> NewNotesForm) {
        form.value = change(form.value)
    }

    fun goTo(step: Int) {
        this.step.value = step
    }

    /** Guarda lo que falte. Con [andContinue] pasa al paso 2; si no, termina. */
    fun save(andContinue: Boolean) {
        val state = uiState.value ?: return
        attempted.value = true
        // Un segundo toque no los guarda dos veces.
        if (!state.ready || state.subject == null || saving) return
        saving = true
        viewModelScope.launch {
            if (state.unsaved) {
                notes.save(state.subject.id, state.kind, state.date, state.files)
                saved.value = true
            }
            // Ya no se vuelve a proponer: es donde quedaron.
            form.value = NewNotesForm(state.subject.id, state.date, state.kind)
            if (andContinue) goTo(1) else finished.value = true
            saving = false
        }
    }

    /** Se cerró. Lo que no se guardó se borra. */
    fun discard() {
        if (saved.value) return
        copying?.cancel()
        pending.value = emptyList()
        files.value.forEach { noteFiles.delete(it.file) }
        files.value = emptyList()
    }

    private fun enqueue(new: List<Pending>) {
        if (new.isEmpty()) return
        refused.value = emptyList()
        pending.value += new
        copy()
    }

    /** De uno en uno: una foto completa ocupa mucha memoria. */
    private fun copy() {
        if (copying?.isActive == true) return
        copying = viewModelScope.launch {
            while (pending.value.isNotEmpty()) {
                val next = pending.value.first()
                val taken = if (next.camera) {
                    noteFiles.takePhoto(next.source)?.let { Taken.Ok(it) } ?: Taken.Refused(RefusedFile(null, Refusal.BAD_PHOTO))
                } else {
                    noteFiles.take(next.source.toUri())
                }
                when (taken) {
                    is Taken.Ok -> files.value += taken.note
                    is Taken.Refused -> refused.value += taken.file
                }
                pending.value = pending.value.drop(1)
            }
        }
    }
}

private fun List<Uri>.toPending() = take(MAX_FILES).map { Pending(it.toString()) }
