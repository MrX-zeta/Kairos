package com.luis.kairos.feature.notes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts.TakePicture
import androidx.annotation.StringRes
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.FontScale
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.MemoryPreferences
import com.luis.kairos.R
import com.luis.kairos.core.data.Exam
import com.luis.kairos.core.data.ExamRepository
import com.luis.kairos.core.data.ExamSuggestionRepository
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.PlannedSession
import com.luis.kairos.core.data.PlannedSessionRepository
import com.luis.kairos.core.data.Settings
import com.luis.kairos.core.data.StudyRepository
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectNotebook
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.data.shortDateInside
import com.luis.kairos.core.data.withLocale
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.designsystem.KairosTheme
import com.luis.kairos.core.notebook.DeviceNotebookTexts
import com.luis.kairos.core.notebook.StudyPlan
import com.luis.kairos.core.notebook.planName
import com.luis.kairos.core.notebook.planText
import com.luis.kairos.core.notes.NewNote
import com.luis.kairos.core.notes.NoteFiles
import com.luis.kairos.core.notes.NoteRepository
import com.luis.kairos.feature.exams.ExamFormScreen
import com.luis.kairos.feature.exams.ExamFormViewModel
import com.luis.kairos.feature.exams.ExamsViewModel
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StudyScreensTest {
    @get:Rule
    val rule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val clock = Clock.systemDefaultZone()
    private val today = LocalDate.now(clock)
    private val files = NoteFiles(context)
    private val notes = NoteRepository(database.notes(), database.notebooks(), files, clock)
    private val subjects = SubjectRepository(database.subjects(), clock, notes::deleteFilesOf)
    private val exams = ExamRepository(database.exams(), clock)
    private val planned = PlannedSessionRepository(database.plannedSessions(), clock)
    private val study = StudyRepository(database.drafts(), planned, MemoryPreferences(), clock)
    private val store = ViewModelStore()
    private val saving = SupervisorJob()
    private val calls = mutableListOf<String>()
    private var editing by mutableStateOf(false)

    /** No el del sistema: mientras se esconde, el teclado se queda con él. */
    private lateinit var back: OnBackPressedDispatcher

    @After
    fun close() {
        runBlocking { subjects.subjects.first().forEach { notes.deleteFilesOf(it.id) } }
        database.close()
    }

    private fun text(@StringRes id: Int, vararg args: Any) = context.getString(id, *args)
    private fun day(date: LocalDate) = context.resources.shortDateInside(date, today)
    private fun shows(text: String) = rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    private fun dates() = runBlocking { exams.exams.first() }.map { it.date }
    private fun plan() = runBlocking { notes.plan(1).first() }
    private fun step(number: Int, @StringRes name: Int) = rule.onNodeWithContentDescription(text(R.string.study_step_spoken, number, 3, text(name)))

    /** El emulador no tiene cámara: esta deja una foto lisa, o se cancela. */
    private class FakeCamera(private val context: Context) : ActivityResultRegistryOwner {
        val answers = ArrayDeque<Boolean>()
        override val activityResultRegistry = object : ActivityResultRegistry() {
            override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
                check(contract is TakePicture)
                val taken = answers.removeFirst()
                if (taken) {
                    val bitmap = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.GRAY) }
                    checkNotNull(context.contentResolver.openOutputStream(input as Uri)).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                }
                dispatchResult(requestCode, taken)
            }
        }
    }

    private fun show(start: StudyStart, camera: FakeCamera = FakeCamera(context), fontScale: Float = 1f, connected: Boolean = false, onSchedule: (Subject, LocalDate, Exam?) -> Unit = { _, _, _ -> }) {
        runBlocking { subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE)) }
        val factory = viewModelFactory {
            initializer {
                NewNotesViewModel(SavedStateHandle(), files, notes, subjects.subjects, clock, NewNotesForm(1), step = if (start == StudyStart.PREPARE) 1 else 0)
            }
            initializer {
                val scope = CoroutineScope(Dispatchers.Default + saving)
                val texts = DeviceNotebookTexts(context)
                StudyViewModel(1, SavedStateHandle(), subjects.subjects, exams, notes, study, flowOf(Settings()), clock, scope, texts::plan)
            }
            initializer { ExamFormViewModel(1, SavedStateHandle(), exams, subjects.subjects, flowOf(Settings()), clock) }
        }
        val provider = ViewModelProvider.create(store, factory)
        rule.setContent {
            back = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides camera) {
                DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(fontScale)) {
                    KairosTheme {
                        if (editing) {
                            val close = { editing = false }
                            ExamFormScreen(provider[ExamFormViewModel::class], onAddSubject = {}, onClose = close, onDone = { _, _ -> close() })
                            return@KairosTheme
                        }
                        StudyScreen(
                            provider[NewNotesViewModel::class],
                            start,
                            files,
                            study = { provider[StudyViewModel::class] },
                            onAddSubject = {},
                            onAddExam = { calls += "examen $it" },
                            onEditExam = { calls += "editar $it"; editing = true },
                            onSchedule,
                            onNotice = {},
                            onSaved = { calls += "guardado $it" },
                            onReady = { calls += "listo $it" },
                            onClose = { calls += "cerrar" },
                            connected,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun el_plan_dice_lo_que_se_eligio_y_el_texto_tal_cual() {
        val spanish = context.withLocale(Locale.forLanguageTag("es-MX")).resources
        val exam = LocalDate.of(2027, 1, 7)
        val plan = StudyPlan("Bases de datos", lastClass = null, exam, sessions = 6, minutes = 25, text = "ya entiendo joins,\nlos índices NO")
        assertEquals("Mi plan · 24 de diciembre de 2026, 18:05", spanish.planName(LocalDate.of(2026, 12, 24).atTime(18, 5)))
        assertEquals(
            """
            - **Materia:** Bases de datos
            - **Quiero ver:** todo el parcial
            - **Examen:** jueves 7 de enero de 2027
            - **Tiempo:** 6 sesiones de 25 minutos

            ## Lo que sé, lo que me confunde y lo que me falta

            ya entiendo joins,
            los índices NO

            """.trimIndent(),
            spanish.planText(plan),
        )
        // Sin examen no hay fecha ni tiempo; vacío, lo dice.
        assertEquals(
            """
            - **Materia:** Bases de datos
            - **Quiero ver:** la clase del jueves 7 de enero de 2027

            ## Lo que sé, lo que me confunde y lo que me falta

            Parto de cero.

            """.trimIndent(),
            spanish.planText(plan.copy(lastClass = exam, exam = null, text = " ")),
        )
    }

    @Test
    fun la_guia_y_la_pantalla_usan_la_misma_palabra_en_cada_idioma() {
        listOf("es", "en", "fr", "de", "zh").forEach { tag ->
            val local = context.withLocale(Locale.forLanguageTag(tag))
            val texts = DeviceNotebookTexts(local)
            val (name, guide) = texts.instructions.entries.single()
            assertTrue(tag, local.getString(R.string.study_word) in guide)
            assertTrue(tag, guide.startsWith("# $name\n"))
            // La guía busca la fuente por su nombre, y el plan empieza así.
            val (title, plan) = texts.plan(StudyPlan("Redes", null, LocalDate.of(2027, 1, 7), 6, 25, "RAM"), LocalDate.of(2026, 12, 24).atTime(18, 5))
            assertTrue(tag, title.substringBefore(" · ") in guide)
            listOf("18:05", "24", "2026").forEach { assertTrue("$tag $title", it in title) }
            listOf("Redes", "2027", "6", "25", "RAM").forEach { assertTrue("$tag $plan", it in plan) }
        }
    }

    @Test
    fun las_fotos_se_revisan_y_solo_guardar_termina_ahi() {
        val folder = files.file("x").parentFile
        val before = folder?.list().orEmpty().toSet()
        val camera = FakeCamera(context).apply { answers += listOf(false, true, true) }
        show(StudyStart.CAMERA, camera)
        // La primera se canceló: no se cierra, y se puede intentar otra vez.
        rule.waitUntil(5_000) { shows(text(R.string.notes_take_photo)) }
        press(R.string.notes_take_photo)
        rule.waitUntil(5_000) { shows(text(R.string.notes_remove)) }
        press(R.string.notes_photo_another)
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text(R.string.notes_remove)).fetchSemanticsNodes().size == 2 }
        rule.onNodeWithContentDescription(text(R.string.notes_remove_named, text(R.string.notes_photo, 1))).performScrollTo().performClick()
        assertEquals(emptyList<Note>(), runBlocking { notes.notes(1).first() })

        rule.onNodeWithText(text(R.string.notes_save_only)).performClick()
        rule.waitUntil(5_000) { calls == listOf("guardado 1") }
        val note = runBlocking { notes.notes(1).first() }.single()
        assertEquals(listOf(NoteKind.CLASS, today, NoteType.PHOTO, null, UploadState.WAITING), listOf(note.kind, note.date, note.type, note.name, note.upload))
        // Ni la quitada ni lo que dejó la cámara.
        assertEquals(setOf(note.file), folder?.list().orEmpty().toSet() - before)
    }

    @Test
    fun se_guarda_una_vez_y_el_repaso_queda_listo_con_lo_escrito() {
        val camera = FakeCamera(context).apply { answers += true }
        show(StudyStart.CAMERA, camera)
        rule.waitUntil(5_000) { shows(text(R.string.notes_remove)) }
        // Al temario.
        rule.onNodeWithText(text(R.string.notes_save_in)).performScrollTo().performClick()
        rule.onNode(hasText(text(R.string.notes_syllabus)) and hasAnyAncestor(isPopup())).performClick()
        rule.onNodeWithText(text(R.string.notes_save_continue)).performClick()
        rule.waitUntil(5_000) { shows(text(R.string.study_question)) }
        assertEquals(NoteKind.SYLLABUS, runBlocking { notes.notes(1).first() }.single().kind)

        // Sin clases con fecha solo hay parcial.
        assertFalse(shows(text(R.string.study_scope_class)))
        step(3, R.string.study_step_when).assertHasNoClickAction()
        write("los índices ni idea")
        press(R.string.study_continue)
        rule.waitUntil(5_000) { shows(text(R.string.study_exam_date)) }

        // Atrás va paso por paso, y el 1 ya no ofrece guardar.
        rule.runOnIdle { back.onBackPressed() }
        rule.waitUntil(5_000) { shows("los índices ni idea") }
        step(1, R.string.notes_title).assertHasClickAction()
        rule.runOnIdle { back.onBackPressed() }
        rule.waitUntil(5_000) { shows(text(R.string.notes_saved_in, text(R.string.notes_syllabus))) }
        step(1, R.string.notes_title).assertIsSelected()
        assertFalse(shows(text(R.string.notes_save_only)) || shows(text(R.string.notes_remove)))
        press(R.string.study_continue)
        rule.waitUntil(5_000) { shows("los índices ni idea") }
        press(R.string.study_continue)

        rule.waitUntil(5_000) { shows(text(R.string.study_exam_date)) }
        press(R.string.study_exam_date)
        assertEquals(listOf("examen 1"), calls)
        // El aviso empieza apagado.
        assertFalse(rule.onAllNodesWithText(text(R.string.session_past)).fetchSemanticsNodes().isNotEmpty())
        press(R.string.study_done)
        rule.waitUntil(5_000) { calls.last() == "listo 1" }
        assertTrue("los índices ni idea" in files.file(checkNotNull(plan()).file).readText())
        assertEquals(emptyList<PlannedSession>(), runBlocking { planned.observeFrom(today).first() })
        assertEquals(1, runBlocking { notes.notes(1).first() }.size)
        assertEquals("los índices ni idea", runBlocking { study.draft(1) })
    }

    @Test
    fun sin_materias_lo_dice_y_los_archivos_siguen_ahi() {
        var state by mutableStateOf(adding(emptyList()))
        rule.setContent {
            DeviceConfigurationOverride(DeviceConfigurationOverride.FontScale(2f)) {
                KairosTheme {
                    StudySteps(0, {}, text(R.string.notes_save_continue), { calls += "guardar" }, { calls += "cerrar" }, changed = state.unsaved) {
                        AddNotesStep(state, null, {}, {}, {}, { calls += "quitar" }, {}, { calls += "crear" })
                    }
                }
            }
        }
        rule.onNodeWithText(text(R.string.notes_needs_subject)).performScrollTo().performClick()

        state = adding(listOf(Subject(1, "Redes", "Re", SubjectColor.BLUE)))
        rule.onNodeWithText("Unidad 2.pdf").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription(text(R.string.notes_remove_named, "Unidad 2.pdf")).performClick()
        press(R.string.notes_save_continue)

        // Cerrar pregunta antes de perderlos.
        rule.onNodeWithContentDescription(text(R.string.fab_close)).performClick()
        assertEquals(listOf("crear", "quitar", "guardar"), calls)
        rule.onNodeWithText(text(R.string.notes_discard_text)).assertIsDisplayed()
        press(R.string.form_discard)
        assertEquals("cerrar", calls.last())
    }

    @Test
    fun la_fecha_del_texto_se_agrega_se_cambia_y_se_deshace_solo_al_tocarla() {
        val examsModel = ExamsViewModel(exams, flowOf(emptyList()), ExamSuggestionRepository(database.suggestions(), clock))
        show(StudyStart.PREPARE, fontScale = 2f, onSchedule = examsModel::schedule)
        withoutNotes()

        val first = today.plusDays(20)
        val second = today.plusDays(27)
        write("el examen es el ${written(first)}. ese lunes falté")
        rule.waitUntil(5_000) { shows(text(R.string.prepare_found, day(first))) }
        assertEquals(emptyList<LocalDate>(), dates())
        press(R.string.suggestion_add, scroll = true)
        rule.waitUntil(5_000) { dates() == listOf(first) }

        write("cambiaron el examen al ${written(second)}")
        rule.waitUntil(5_000) { shows(text(R.string.prepare_change_question, day(second))) }
        press(R.string.prepare_change, scroll = true)
        rule.waitUntil(5_000) { dates() == listOf(second) }
        rule.runOnIdle { examsModel.undo() }
        rule.waitUntil(5_000) { dates() == listOf(first) }

        // Al salir, lo último queda guardado.
        write("ese lunes falté")
        rule.runOnIdle { store.clear() }
        runBlocking {
            saving.children.forEach { it.join() }
            assertEquals("ese lunes falté", study.draft(1))
        }
    }

    @Test
    fun el_examen_se_edita_desde_el_paso_3_y_el_plan_sale_con_la_fecha_nueva() {
        val first = today.plusMonths(1).withDayOfMonth(10)
        val second = first.withDayOfMonth(17)
        show(StudyStart.PREPARE)
        runBlocking { exams.save(Exam(subject = subjects.subjects.first().single(), date = first)) }
        withoutNotes()
        write("los índices ni idea")
        press(R.string.study_continue)
        rule.waitUntil(5_000) { shows(text(R.string.prepare_sessions)) }
        rule.onNodeWithContentDescription(text(R.string.session_more)).performClick()

        rule.onNode(hasText("Redes") and hasClickAction()).performClick()
        rule.waitUntil(5_000) { shows(text(R.string.exam_edit_title)) }
        assertEquals("editar 1", calls.single())
        rule.onNodeWithContentDescription(second.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(context.resources.configuration.locales[0])))
            .performScrollTo().performClick()
        press(R.string.exam_save)
        rule.waitUntil(5_000) { shows(text(R.string.prepare_sessions)) }
        assertEquals(listOf(second), dates())

        // Lo escrito y las sesiones siguen igual.
        press(R.string.study_done)
        rule.waitUntil(5_000) { calls.last() == "listo 1" }
        val plan = files.file(checkNotNull(plan()).file).readText()
        listOf("17", "7", "los índices ni idea").forEach { assertTrue("$it: $plan", it in plan) }
    }

    @Test
    fun el_aviso_se_propone_a_la_hora_en_punto_y_programa_una_sesion() {
        show(StudyStart.PREPARE)
        withoutNotes()
        press(R.string.study_continue)
        rule.onNodeWithText(text(R.string.study_remind)).performScrollTo().performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text(R.string.study_step_when)).fetchSemanticsNodes().isNotEmpty() }
        press(R.string.study_done)
        rule.waitUntil(5_000) { calls.lastOrNull() == "listo 1" }
        val session = checkNotNull(runBlocking { study.session(1).first() })
        assertEquals(Triple(0, 1, true), Triple(session.start.minute, session.count, session.notify))
        assertTrue(session.date.atTime(session.start) > LocalDateTime.now(clock))
    }

    @Test
    fun sin_apuntes_avisa_una_sola_vez() {
        show(StudyStart.PREPARE, fontScale = 2f, connected = true)
        rule.waitUntil(5_000) { shows(text(R.string.study_no_notes_title)) }
        rule.onNodeWithText(text(R.string.study_no_notes_gemini)).assertIsDisplayed()
        Espresso.pressBack()
        rule.waitUntil(5_000) { !shows(text(R.string.study_no_notes_title)) }
        assertEquals(emptyList<String>(), calls)
        press(R.string.study_continue)
        rule.waitUntil(5_000) { shows(text(R.string.study_exam_date)) }
        rule.runOnIdle { back.onBackPressed() }
        rule.waitUntil(5_000) { shows(text(R.string.study_question)) }
        assertFalse(shows(text(R.string.study_no_notes_title)))
    }

    @Test
    fun sin_apuntes_agregar_lleva_al_paso_1_y_guardar_uno_no_vuelve_a_avisar() {
        val camera = FakeCamera(context).apply { answers += true }
        show(StudyStart.PREPARE, camera)
        rule.waitUntil(5_000) { shows(text(R.string.study_no_notes_text)) }
        press(R.string.suggestion_add)
        rule.waitUntil(5_000) { shows(text(R.string.notes_take_photo)) }
        step(1, R.string.notes_title).assertIsSelected()
        press(R.string.notes_take_photo)
        rule.waitUntil(5_000) { shows(text(R.string.notes_remove)) }
        press(R.string.notes_save_continue)
        rule.waitUntil(5_000) { shows(text(R.string.study_question)) }
        assertFalse(shows(text(R.string.study_no_notes_title)))
    }

    @Test
    fun continuar_sin_agregar_nada_avisa_y_un_plan_no_cuenta_como_apunte() {
        val camera = FakeCamera(context).apply { answers += false }
        show(StudyStart.CAMERA, camera)
        runBlocking { notes.savePlan(1, "Mi plan", "texto") }
        rule.waitUntil(5_000) { shows(text(R.string.study_continue)) }
        assertFalse(shows(text(R.string.study_no_notes_title)))
        press(R.string.study_continue)
        rule.waitUntil(5_000) { shows(text(R.string.study_no_notes_title)) }
    }

    @Test
    fun con_temario_no_avisa() {
        val photo = files.newPhoto()
        runBlocking {
            subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE))
            files.file(photo).writeText("x")
            notes.save(1, NoteKind.SYLLABUS, today, listOf(NewNote(photo, NoteType.PDF, "Temario", 1)))
        }
        show(StudyStart.PREPARE)
        rule.waitUntil(5_000) { shows(text(R.string.study_question)) }
        assertFalse(shows(text(R.string.study_no_notes_title)))
    }

    @Test
    fun el_campo_crece_y_el_cursor_queda_a_la_vista() {
        var text by mutableStateOf("")
        val state = studyUiState(StudyForm(), Subject(1, "Redes", "Re", SubjectColor.BLUE), emptyList(), today, emptyList(), Settings(), null)
        rule.setContent { KairosTheme { StudySteps(1, {}, text(R.string.study_continue), {}, {}) { KnowStep(state, text, { text = it }, {}, {}) } } }
        // Las frases que guían se ven, pero TalkBack no las lee.
        context.resources.getStringArray(R.array.study_hints).forEach { rule.onNodeWithText(it).assertDoesNotExist() }
        rule.onNodeWithText(text(R.string.study_help)).assertExists()
        val field = rule.onNode(hasSetTextAction())
        val before = field.fetchSemanticsNode().size.height
        write("renglón\n".repeat(80))
        val size = field.fetchSemanticsNode().size.height
        assertTrue("$before -> $size", size > before * 4)
        // Nada recorta el texto: lo de abajo se alcanza desplazando.
        rule.onNodeWithText(text(R.string.study_help)).performScrollTo().assertIsDisplayed()
        write("a".repeat(5_000))
        assertEquals(4_000, text.length)
        rule.onNodeWithText(text(R.string.form_text_full, 4_000)).assertExists()
    }

    @Test
    fun repaso_listo_espera_a_que_suba_y_sin_cuenta_ofrece_compartir() {
        val subject = Subject(1, "Redes", "Re", SubjectColor.BLUE)
        val notebook = SubjectNotebook(1, "notebooks/x", 5, "Redes · Parcial 1")
        val reminder = PlannedSession(9, subject, today, LocalTime.of(18, 0), 1)
        var state by mutableStateOf(ReadyUiState(subject, null, emptyList(), null, PlanStatus.SENDING, false, null, today))
        rule.setContent {
            KairosTheme {
                ReadyScreen(
                    state, { calls += "estudiar" }, { calls += "cuaderno" }, { calls += "aviso $it" },
                    { calls += "conectar" }, { calls += "compartir" }, { calls += "reintentar" }, { calls += "cerrar" },
                )
            }
        }
        rule.onNodeWithText(text(R.string.ready_uploading)).assertIsDisplayed()
        listOf(R.string.ready_notebook, R.string.ready_reminder).forEach { assertFalse(shows(text(it))) }
        state = state.copy(status = PlanStatus.WAITING)
        rule.onNodeWithText(text(R.string.ready_offline)).assertIsDisplayed()
        assertFalse(shows(text(R.string.ready_start)))
        press(R.string.fab_close)

        state = state.copy(status = PlanStatus.READY, notebook = notebook, reminder = reminder)
        rule.onNodeWithText(text(R.string.ready_write, text(R.string.study_word))).assertIsDisplayed()
        rule.onNodeWithText("Parcial 1").performClick()
        press(R.string.ready_reminder)
        press(R.string.ready_start)
        assertEquals(listOf("cerrar", "cuaderno", "aviso 9", "estudiar"), calls)

        state = state.copy(status = PlanStatus.UNCONNECTED)
        press(R.string.ready_connect)
        press(R.string.notes_share)
        state = state.copy(status = PlanStatus.FAILED)
        press(R.string.notes_retry)
        assertEquals(listOf("conectar", "compartir", "reintentar"), calls.takeLast(3))
    }

    private fun adding(subjects: List<Subject>) = NewNotesUiState(
        files = listOf(NewNote("a", NoteType.PDF, "Unidad 2", 4_200_000)),
        refused = emptyList(),
        working = false,
        subjects = subjects,
        subject = subjects.firstOrNull(),
        date = today,
        proposed = today,
        today = today,
        kind = NoteKind.CLASS,
    )

    /** Pasa el aviso de que no hay apuntes. */
    private fun withoutNotes() {
        rule.waitUntil(5_000) { shows(text(R.string.study_no_notes_title)) }
        press(R.string.study_no_notes_skip)
        rule.waitUntil(5_000) { !shows(text(R.string.study_no_notes_title)) }
    }

    private fun written(date: LocalDate) = "${date.dayOfMonth} de ${MONTHS[date.monthValue - 1]}"

    private fun write(text: String) = rule.onNode(hasSetTextAction()).performScrollTo().performTextReplacement(text)

    /** Los botones de abajo no se desplazan. */
    private fun press(@StringRes id: Int, scroll: Boolean = false) = rule.onNodeWithText(text(id)).apply { if (scroll) performScrollTo() }.performClick()

    private companion object {
        val MONTHS = listOf(
            "enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre",
        )
    }
}
