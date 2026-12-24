package com.luis.kairos.feature.notes

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.R
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.NoteRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.Clock
import java.time.LocalDate

class NotesScreensTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = NoteFiles(context)
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val notes = NoteRepository(database.notes(), database.notebooks(), files, Clock.systemUTC())
    private val subjects = SubjectRepository(database.subjects(), Clock.systemUTC(), notes::deleteFilesOf)
    private val today = LocalDate.of(2027, 1, 14)
    private val subject = Subject(1, "Redes", "Re", SubjectColor.BLUE)

    @After
    fun clean() = database.close()

    /** El emulador no tiene cámara: esta deja una foto lisa, o se cancela. */
    private class FakeCamera(private val write: (Uri) -> Unit) : ActivityResultRegistryOwner {
        val answers = ArrayDeque<Boolean>()
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                check(contract is TakePicture)
                val taken = answers.removeFirst()
                if (taken) write(input as Uri)
                dispatchResult(requestCode, taken)
            }
        }
    }

    @Test
    fun las_fotos_de_la_camara_se_revisan_y_solo_se_guardan_con_listo() {
        runBlocking { subjects.save(subject.copy(id = 0)) }
        val folder = files.file("x").parentFile
        val before = folder?.list().orEmpty().toSet()
        val camera = FakeCamera { uri ->
            val bitmap = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
            checkNotNull(context.contentResolver.openOutputStream(uri)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        }
        camera.answers += listOf(false, true, true)
        val viewModel = NewNotesViewModel(SavedStateHandle(), files, notes, subjects.subjects, Clock.systemUTC(), NewNotesForm(1, today))
        var saved: Pair<Long, NoteKind>? = null
        rule.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides camera) {
                KairosTheme { NewPhotosScreen(viewModel, files, {}, { id, kind -> saved = id to kind }, {}) }
            }
        }
        // La primera se canceló: no se cierra, y se puede intentar otra vez.
        repeat(2) { press(R.string.notes_photo_another) }
        rule.waitUntil(5_000) { viewModel.uiState.value?.let { it.files.size == 2 && !it.working } == true }

        rule.onNodeWithContentDescription(context.getString(R.string.notes_remove_named, context.getString(R.string.notes_photo, 1)))
            .performScrollTo().performClick()
        assertEquals(emptyList<Note>(), runBlocking { notes.notes(1).first() })

        press(R.string.notes_photos_done)
        rule.waitUntil(5_000) { saved != null }
        assertEquals(1L to NoteKind.CLASS, saved)
        val note = runBlocking { notes.notes(1).first() }.single()
        assertEquals(listOf(today, NoteType.PHOTO, null, UploadState.WAITING), listOf(note.date, note.type, note.name, note.upload))
        // Ni la quitada ni lo que dejó la cámara.
        assertEquals(setOf(note.file), folder?.list().orEmpty().toSet() - before)
        files.delete(note.file)
    }

    @Test
    fun sin_materias_lo_dice_y_los_archivos_siguen_ahi() {
        var state by mutableStateOf(saving(emptyList()))
        val calls = mutableListOf<String>()
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme { SaveNotesScreen(state, {}, { calls += "quitar" }, { calls += "guardar" }, { calls += "crear" }, { calls += "cerrar" }) }
            }
        }
        rule.onNodeWithText(context.getString(R.string.notes_needs_subject)).performScrollTo().performClick()

        state = saving(listOf(subject))
        rule.onNodeWithText("Unidad 2.pdf").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription(context.getString(R.string.notes_remove_named, "Unidad 2.pdf")).performClick()
        press(R.string.notes_save)

        // Cerrar pregunta antes de perderlos.
        rule.onNodeWithContentDescription(context.getString(R.string.fab_close)).performClick()
        assertEquals(listOf("crear", "quitar", "guardar"), calls)
        rule.onNodeWithText(context.getString(R.string.notes_discard_text)).assertIsDisplayed()
        press(R.string.form_discard)
        assertEquals("cerrar", calls.last())
    }

    @Test
    fun tocar_abre_y_mantener_pregunta_antes_de_borrar() {
        val note = Note(7, 1, NoteKind.CLASS, today, "a.pdf", NoteType.PDF, "Unidad 2", UploadState.WAITING)
        val calls = mutableListOf<String>()
        rule.setContent {
            KairosTheme {
                NotesScreen(NotesUiState(subject, listOf(note), today), null, NoteKind.CLASS, {}, {}, {}, {}, { calls += "abrir" }, { calls += "borrar" }, {}, {}, {})
            }
        }
        rule.onNodeWithText("Unidad 2").performClick()
        rule.onNodeWithText("Unidad 2").performTouchInput { longClick() }
        rule.onNodeWithText(context.getString(R.string.notes_delete_title)).assertIsDisplayed()
        assertEquals(listOf("abrir"), calls)
        rule.onNodeWithText(context.getString(R.string.swipe_delete)).performClick()
        assertEquals(listOf("abrir", "borrar"), calls)
    }

    @Test
    fun lo_que_quito_del_cuaderno_se_ve_y_se_puede_volver_a_subir() {
        val notes = listOf(UploadState.READY, UploadState.REMOVED).mapIndexed { index, state ->
            Note(index + 1L, 1, NoteKind.CLASS, today, "$index.pdf", NoteType.PDF, "Unidad ${index + 1}", state)
        }
        var again = 0
        rule.setContent {
            KairosTheme {
                NotesScreen(NotesUiState(subject, notes, today, strip = NotebookStrip.Ready(1, null, removed = 1)), null, NoteKind.CLASS, {}, {}, {}, {}, {}, {}, {}, {}, {}) {
                    NotebookStripRow(it, { null }, {}, {}, {}, {}, { again++ })
                }
            }
        }
        val onlyPhone = hasStateDescription(context.getString(R.string.notes_only_phone))
        rule.onNodeWithText("Unidad 2").assert(onlyPhone)
        rule.onNodeWithText("Unidad 1").assert(!onlyPhone)
        rule.onNodeWithText(context.getString(R.string.notes_upload_ready, 1, 2)).assertIsDisplayed()
        press(R.string.notes_upload_again)
        assertEquals(1, again)
    }

    private fun saving(subjects: List<Subject>) = NewNotesUiState(
        files = listOf(NewNote("a", NoteType.PDF, "Unidad 2", 4_200_000)),
        refused = emptyList(),
        working = false,
        subjects = subjects,
        subject = subjects.firstOrNull(),
        date = today,
        today = today,
        kind = NoteKind.CLASS,
    )

    private fun press(text: Int) {
        rule.onNodeWithText(context.getString(text)).performClick()
    }
}
