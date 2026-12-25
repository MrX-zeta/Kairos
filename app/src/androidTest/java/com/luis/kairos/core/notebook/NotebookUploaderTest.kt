package com.luis.kairos.core.notebook

import android.content.Intent
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.MemoryPreferences
import com.luis.kairos.MovableClock
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.UploadState
import com.luis.kairos.core.database.ExamEntity
import com.luis.kairos.core.database.KairosDatabase
import com.luis.kairos.core.database.NoteEntity
import com.luis.kairos.core.database.SubjectEntity
import com.luis.kairos.core.google.AuthResult
import com.luis.kairos.core.google.GoogleAuth
import com.luis.kairos.core.google.GoogleResult
import com.luis.kairos.core.google.GoogleStatus
import com.luis.kairos.core.google.GoogleStore
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Con la base de verdad, porque el orden y los reintentos viven en sus consultas, y una cuenta de mentira. */
class NotebookUploaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val notes = database.notes()
    private val folder = File(context.cacheDir, "uploads").apply { mkdirs() }
    private val google = FakeAccount()
    private val clock = MovableClock(LocalDate.of(2027, 1, 14))
    private val connection = NotebookConnection(FakeAuth, google, GoogleStore(MemoryPreferences()), clock, onLost = { lost++ })
    private val failures = mutableListOf<Pair<Long, Int>>()
    private val waits = mutableListOf<Long>()
    private var lost = 0
    private var onWait: (Long) -> Unit = {}
    private val uploader =
        NotebookUploader(connection, notes, database.notebooks(), { File(folder, it) }, Texts, clock, { id, count -> failures += id to count }) {
            waits += it
            onWait(it)
            clock.now += java.time.Duration.ofMillis(it)
        }

    @Before
    fun connect() = runBlocking {
        database.subjects().upsert(SubjectEntity(1, "Forense", "Fo", SubjectColor.BLUE, teacher = null, createdAt = 1))
        connection.finish(null, "personal")
        google.calls.clear()
    }

    @After
    fun close() {
        database.close()
        folder.deleteRecursively()
    }

    @Test
    fun el_primero_crea_el_cuaderno_con_sus_instrucciones_y_su_temario() = runBlocking {
        add(photo(), photo(), document("Unidad 2"), document("Unidad 2"), photo(NoteKind.SYLLABUS))
        assertTrue(uploader.run())

        assertEquals(listOf("Forense · Parcial 1"), google.notebooks.map { it.name })
        val names = listOf(
            "Cómo estudiar",
            "Forense temario 1",
            "Forense 14 ene 1",
            "Forense 14 ene 2",
            "Forense 14 ene · Unidad 2",
            "Forense 14 ene · Unidad 2 (2)",
        )
        assertEquals(names, google.names())
        assertTrue(states().all { it == UploadState.READY })
        assertEquals(6, database.notebooks().latest(1)?.sources)
        assertEquals(emptyList<Any>(), failures)

        // Sin nada pendiente no habla con Google.
        google.calls.clear()
        assertTrue(uploader.run())
        assertEquals(emptyList<String>(), google.calls)
    }

    @Test
    fun nunca_repite_lo_que_llego_aunque_se_corte_en_cualquier_paso() = runBlocking {
        add(photo(), document("Unidad 2"))
        listOf("create", "text", "send").forEach { step ->
            google.lose = step
            assertFalse(uploader.run())
        }
        google.lose = "send"
        assertFalse(uploader.run())
        google.lose = null
        assertTrue(uploader.run())

        assertEquals(1, google.notebooks.size)
        assertEquals(listOf("Cómo estudiar", "Forense 14 ene 1", "Forense 14 ene · Unidad 2"), google.names())
        assertTrue(states().all { it == UploadState.READY })
    }

    @Test
    fun un_archivo_a_medias_sigue_donde_iba() = runBlocking {
        add(document("Unidad 2"))
        google.failSend = GoogleResult.Offline
        assertFalse(uploader.run())
        google.failSend = null
        google.received = GoogleResult.Success(4L)
        val seen = mutableListOf<UploadProgress?>()
        google.onSend = { seen += uploader.progress.value[1] }
        assertTrue(uploader.run())
        assertEquals(listOf("start", "send 0", "received", "send 4"), google.calls.filter { it.startsWith("s") && it != "sources" || it == "received" })
        // Lo de antes cuenta: «contenido» son 9 letras.
        assertEquals(listOf(UploadProgress(1, 1, 4 / 9f), UploadProgress(1, 1, 1f)), seen)
        assertEquals(emptyMap<Long, UploadProgress>(), uploader.progress.value)

        // Si Google ya olvidó el envío, empieza otro.
        add(document("Unidad 3"))
        google.failSend = GoogleResult.Offline
        uploader.run()
        google.calls.clear()
        google.failSend = null
        google.received = GoogleResult.Unavailable(200)
        assertTrue(uploader.run())
        assertEquals(listOf("received", "start", "send 0"), google.calls.filter { it != "sources" })
    }

    @Test
    fun cuando_pasa_el_examen_la_siguiente_crea_el_que_sigue_con_su_temario() = runBlocking {
        database.exams().upsert(ExamEntity(1, 1, LocalDate.of(2027, 1, 20).toEpochDay(), null, remindWeek = true, remindDay = true, archivedAt = null, createdAt = 1))
        add(photo(NoteKind.SYLLABUS), photo())
        uploader.run()

        // El mismo día todavía es de ese parcial.
        clock.set(LocalDate.of(2027, 1, 20))
        add(photo())
        uploader.run()
        assertEquals(1, google.notebooks.size)

        clock.set(LocalDate.of(2027, 1, 21))
        add(photo())
        assertTrue(uploader.run())
        assertEquals(listOf("Forense · Parcial 1", "Forense · Parcial 2"), google.notebooks.map { it.name })
        assertEquals(listOf("Cómo estudiar", "Forense temario 1", "Forense 21 ene 1"), google.names(1))
    }

    @Test
    fun al_llenarse_sigue_en_otro_sin_perder_ninguna() = runBlocking {
        add(*Array(60) { photo() })
        assertTrue(uploader.run())
        assertEquals(listOf("Forense · Parcial 1", "Forense · Parcial 1 (2)"), google.notebooks.map { it.name })
        assertEquals(listOf(50, 12), listOf(0, 1).map { google.names(it).size })
        assertEquals(60, (google.names(0) + google.names(1)).count { it.startsWith("Forense") })
        // 20 por minuto: tres segundos entre una y otra.
        assertTrue(waits.filter { it != 5_000L }.sum() >= 60 * 3_000L)
    }

    @Test
    fun lo_que_google_no_lee_falla_solo_y_se_reintenta_con_otro_nombre() = runBlocking {
        google.broken = true
        add(document("Con clave"))
        assertTrue(uploader.run())
        val failed = notes.all().single()
        assertEquals(UploadState.FAILED to "3", failed.upload to failed.error)
        assertEquals(listOf(1L to 1), failures)

        google.broken = false
        uploader.retry(1)
        assertTrue(uploader.run())
        assertEquals("Forense 14 ene · Con clave (2)", notes.all().single().title)
        assertEquals(listOf(UploadState.READY), states())
    }

    @Test
    fun un_rechazo_dice_su_codigo_y_no_borra_nada() = runBlocking {
        add(photo(), photo())
        // Uno solo: los demás siguen.
        google.failStart = GoogleResult.Unavailable(400, "INVALID_ARGUMENT")
        assertTrue(uploader.run())
        assertEquals(listOf("400 INVALID_ARGUMENT", "400 INVALID_ARGUMENT"), notes.all().map { it.error })
        google.failStart = null

        // De la cuenta: fallan todos a la vez y avisa una.
        uploader.retry(null)
        failures.clear()
        google.failSources = GoogleResult.Forbidden("SERVICE_DISABLED")
        assertTrue(uploader.run())
        assertEquals(listOf("403 SERVICE_DISABLED", "403 SERVICE_DISABLED"), notes.all().map { it.error })
        assertEquals(listOf(1L to 2), failures)

        // Uno pasajero espera, hasta el último intento.
        uploader.retry(null)
        google.failSources = GoogleResult.Unavailable(503)
        assertFalse(uploader.run())
        assertTrue(states().none { it == UploadState.FAILED })
        assertTrue(uploader.run(lastTry = true))
        assertTrue(states().all { it == UploadState.FAILED })

        google.failSources = null
        uploader.retry(null)
        assertTrue(uploader.run())
        assertEquals(listOf("Forense 14 ene 1", "Forense 14 ene 2"), google.names().filter { it.startsWith("Forense") })
    }

    @Test
    fun si_borro_el_cuaderno_lo_nuevo_va_a_otro() = runBlocking {
        add(photo())
        uploader.run()
        google.notebooks.clear()
        add(photo())
        assertTrue(uploader.run())
        assertEquals(listOf("Forense · Parcial 1"), google.notebooks.map { it.name })
        assertEquals(1, google.names().count { it.startsWith("Forense") })
        assertEquals(listOf(UploadState.REMOVED, UploadState.READY), states())
    }

    @Test
    fun lo_que_quito_se_marca_y_no_vuelve_solo() = runBlocking {
        add(photo(), photo(), photo())
        uploader.run()
        google.remove("Forense 14 ene 2")
        uploader.check(1)
        // Recién subida, puede que solo falte que salga en la lista.
        assertEquals(List(3) { UploadState.READY }, states())

        clock.now += TWO_MINUTES
        uploader.check(1)
        assertEquals(listOf(UploadState.READY, UploadState.REMOVED, UploadState.READY), states())
        assertEquals(3, database.notebooks().latest(1)?.sources)
        assertTrue(File(folder, notes.all()[1].file).exists())

        add(photo())
        assertTrue(uploader.run())
        assertEquals(UploadState.REMOVED, states()[1])
        assertEquals(3, google.names().count { it.startsWith("Forense") })
    }

    @Test
    fun lo_que_quito_se_vuelve_a_subir_una_sola_vez() = runBlocking {
        add(photo(), document("Unidad 2"))
        uploader.run()
        clock.now += TWO_MINUTES
        val before = google.names()
        google.remove(*before.toTypedArray())
        uploader.check(1)
        assertEquals(List(2) { UploadState.REMOVED }, states())

        // Se corta sin respuesta y se toca otra vez.
        uploader.uploadAgain(1)
        google.lose = "send"
        assertFalse(uploader.run())
        google.lose = null
        uploader.uploadAgain(1)
        assertTrue(uploader.run())
        assertEquals(before, google.names())
        assertEquals(List(2) { UploadState.READY }, states())
        assertEquals(1, google.notebooks.size)
    }

    @Test
    fun lo_que_volvio_al_cuaderno_no_se_repite() = runBlocking {
        add(photo(), photo())
        uploader.run()
        clock.now += TWO_MINUTES
        google.hidden += google.names()
        uploader.check(1)
        assertEquals(List(2) { UploadState.REMOVED }, states())

        // Uno se quería subir otra vez; el otro solo se vuelve a ver.
        val names = google.names()
        uploader.uploadAgain(1)
        google.hidden.clear()
        assertTrue(uploader.run())
        assertEquals(names, google.names())
        google.hidden += names
        uploader.check(1)
        google.hidden.clear()
        uploader.check(1)
        assertEquals(List(2) { UploadState.READY }, states())
        assertEquals(names, google.names())
    }

    @Test
    fun si_borro_el_cuaderno_todo_lo_suyo_se_puede_volver_a_subir() = runBlocking {
        add(photo(NoteKind.SYLLABUS), photo())
        uploader.run()
        google.notebooks.clear()
        // Un 404 no espera los dos minutos.
        uploader.check(1)
        assertEquals(List(2) { UploadState.REMOVED }, states())
        assertEquals(null, database.notebooks().latest(1))

        // Lo nuevo crea otro, sin llevarse lo que quitó: ni el temario.
        add(photo())
        assertTrue(uploader.run())
        assertEquals(listOf(UploadState.REMOVED, UploadState.REMOVED, UploadState.READY), states())
        uploader.uploadAgain(1)
        assertTrue(uploader.run())
        assertEquals(List(3) { UploadState.READY }, states())
        assertEquals(1, google.notebooks.size)
        assertEquals(3, google.names().count { it.startsWith("Forense") })
    }

    @Test
    fun sin_una_respuesta_completa_todo_queda_como_estaba() = runBlocking {
        add(photo())
        uploader.run()
        clock.now += TWO_MINUTES
        google.remove("Forense 14 ene 1")
        val before = notes.all()
        val answers = listOf(
            GoogleResult.Offline,
            GoogleResult.Unavailable(200),
            GoogleResult.Unavailable(503),
            GoogleResult.Forbidden("SERVICE_DISABLED"),
        )
        answers.forEach {
            google.failSources = it
            uploader.check(1)
            assertEquals("$it", before, notes.all())
        }
        assertEquals(1, google.notebooks.size)
    }

    @Test
    fun lo_que_quito_mientras_se_leia_tambien_se_marca() = runBlocking {
        add(photo())
        google.hidden += "Forense 14 ene 1"
        // No deja de esperar por algo que acaba de mandar.
        assertFalse(uploader.run())
        assertEquals(listOf(UploadState.PROCESSING), states())
        clock.now += TWO_MINUTES
        assertTrue(uploader.run())
        assertEquals(listOf(UploadState.REMOVED), states())
    }

    @Test
    fun lee_una_sola_vez_y_solo_el_cuaderno_de_ahora() = runBlocking {
        database.exams().upsert(ExamEntity(1, 1, LocalDate.of(2027, 1, 20).toEpochDay(), null, remindWeek = true, remindDay = true, archivedAt = null, createdAt = 1))
        uploader.check(1)
        add(photo())
        uploader.run()
        google.calls.clear()
        google.gate = CompletableDeferred()
        val first = launch { uploader.check(1) }
        yield()
        uploader.check(1)
        google.gate?.complete(Unit)
        first.join()
        assertEquals(listOf("sources"), google.calls)

        // Ya pasó su examen: es de un parcial pasado.
        clock.set(LocalDate.of(2027, 1, 21))
        google.remove("Forense 14 ene 1")
        uploader.check(1)
        assertEquals(listOf("sources"), google.calls)
        assertEquals(listOf(UploadState.READY), states())
    }

    @Test
    fun al_conectar_otra_cuenta_lo_nuevo_va_a_un_cuaderno_suyo() = runBlocking {
        // Dos cuadernos, y dos envíos a medias en el segundo.
        add(*Array(50) { photo() })
        uploader.run()
        google.failSend = GoogleResult.Unavailable(503)
        repeat(2) {
            add(photo())
            uploader.run(lastTry = true)
        }
        google.failSend = null
        failures.clear()

        google.switchAccount()
        connection.finish(null, "otra")
        uploader.retry(null)
        add(photo())
        assertTrue(uploader.run())

        assertEquals(listOf("Forense · Parcial 1"), google.notebooks.map { it.name })
        assertEquals(listOf("Forense 14 ene 1", "Forense 14 ene 2", "Forense 14 ene 3"), google.names().filter { it.startsWith("Forense") })
        // Lo que está en la otra cuenta no se vuelve a subir solo.
        assertEquals(List(50) { UploadState.REMOVED } + List(3) { UploadState.READY }, states())
        assertEquals(emptyList<Any>(), failures)

        // También si se cambia mientras Google los lee.
        add(photo())
        onWait = { if (it == 5_000L) google.switchAccount() }
        assertTrue(uploader.run())
        assertTrue(states().all { it == UploadState.REMOVED })
        assertEquals(emptyList<Any>(), failures)
    }

    @Test
    fun si_ni_el_cuaderno_nuevo_se_puede_leer_no_crea_otro() = runBlocking {
        add(photo())
        uploader.run()
        google.failSources = GoogleResult.Forbidden("PERMISSION_DENIED")
        add(photo())
        assertTrue(uploader.run())
        assertEquals(1, google.notebooks.size)
        assertEquals("403 PERMISSION_DENIED", notes.all().last().error)
    }

    @Test
    fun si_google_cierra_la_sesion_espera_sin_dar_nada_por_perdido() = runBlocking {
        add(photo())
        google.failSources = GoogleResult.Unauthorized
        google.failNotebooks = GoogleResult.Unauthorized
        assertTrue(uploader.run())
        assertEquals(GoogleStatus.RECONNECT, connection.state.first().status)
        assertEquals(listOf(UploadState.WAITING), states())
        assertEquals(1, lost)
        assertEquals(emptyList<Any>(), failures)
    }

    @Test
    fun el_plan_va_al_final_despues_de_su_guia_y_nunca_dos_veces() = runBlocking {
        // Un cuaderno de antes, sin la guía nueva.
        add(photo())
        uploader.run()
        google.remove("Cómo estudiar")

        add(plan("Mi plan · 1"), photo())
        listOf("text", "text").forEach { step ->
            google.lose = step
            assertFalse(uploader.run())
        }
        google.lose = null
        assertTrue(uploader.run())
        assertEquals(listOf("Forense 14 ene 1", "Cómo estudiar", "Forense 14 ene 2", "Mi plan · 1"), google.names())
        assertTrue(states().all { it == UploadState.READY })
    }

    @Test
    fun el_plan_no_se_cuenta_entre_los_apuntes() = runBlocking {
        val seen = mutableListOf<UploadProgress?>()
        google.onSend = { seen += uploader.progress.value[1]?.copy(sent = null) }
        add(plan("Mi plan · 1"), photo())
        assertTrue(uploader.run())
        assertEquals(setOf<UploadProgress?>(UploadProgress(1, 1, null)), seen.toSet())

        // Si falla con otros, se avisa de los otros; si falla solo, se sabe que fue él.
        google.failSources = GoogleResult.Forbidden("SERVICE_DISABLED")
        add(plan("Mi plan · 2"), photo())
        assertTrue(uploader.run())
        google.failSources = null
        uploader.retry(null)
        assertTrue(uploader.run())
        google.failSources = GoogleResult.Forbidden("SERVICE_DISABLED")
        add(plan("Mi plan · 3"))
        assertTrue(uploader.run())
        assertEquals(listOf(1L to 1, 1L to 0), failures)

        // Lo quitado se vuelve a subir, pero no los planes viejos.
        google.failSources = null
        uploader.retry(null)
        uploader.run()
        clock.now += TWO_MINUTES
        google.remove(*google.names().toTypedArray())
        uploader.check(1)
        uploader.uploadAgain(1)
        assertTrue(uploader.run())
        assertEquals(listOf("Cómo estudiar", "Forense 14 ene 1", "Forense 14 ene 2"), google.names())
    }

    private fun plan(name: String) = note(NoteType.TEXT, name, NoteKind.PLAN)

    private fun photo(kind: NoteKind = NoteKind.CLASS) = note(NoteType.PHOTO, null, kind)

    private fun document(name: String) = note(NoteType.PDF, name, NoteKind.CLASS)

    private var files = 0

    private fun note(type: NoteType, name: String?, kind: NoteKind): NoteEntity {
        val file = File(folder, "${files++}").apply { writeText("contenido") }
        return NoteEntity(
            subjectId = 1,
            kind = kind,
            date = LocalDate.now(clock).toEpochDay(),
            file = file.name,
            type = type,
            name = name,
            upload = UploadState.WAITING,
            createdAt = clock.millis(),
        )
    }

    private suspend fun add(vararg new: NoteEntity) = notes.insert(new.toList())

    private suspend fun states() = notes.all().map { it.upload }

    private companion object {
        val TWO_MINUTES: java.time.Duration = java.time.Duration.ofMinutes(2)
    }

    private object Texts : NotebookTexts {
        override val instructions = mapOf("Cómo estudiar" to "# Cómo estudiar")
        override fun notebook(subject: String, number: Int, part: Int) = "$subject · Parcial $number" + if (part > 1) " ($part)" else ""
        override fun source(subject: String, kind: NoteKind, date: LocalDate, name: String?, count: Int): String {
            if (kind == NoteKind.PLAN) return "$name" + if (count > 1) " ($count)" else ""
            val from = if (kind == NoteKind.SYLLABUS) "temario" else "${date.dayOfMonth} ene"
            return if (name == null) "$subject $from $count" else "$subject $from · $name" + if (count > 1) " ($count)" else ""
        }
    }

    /** Como la de verdad: lo recién agregado tarda en leerse y nada se puede borrar. */
    private class FakeAccount : NotebookClient {
        val notebooks = mutableListOf<Notebook>()
        val calls = mutableListOf<String>()
        private val sources = mutableMapOf<String, MutableList<Source>>()

        /** Los de la cuenta anterior: siguen en Google, pero esta no los puede ver. */
        private val foreign = mutableListOf<Notebook>()

        /** El paso que sí ocurre, pero cuya respuesta no llega. */
        var lose: String? = null
        var broken = false
        var received: GoogleResult<Long> = GoogleResult.Success(0L)
        var failNotebooks: GoogleResult.Failure? = null
        var failSources: GoogleResult.Failure? = null
        var failStart: GoogleResult.Failure? = null
        var failSend: GoogleResult.Failure? = null
        var onSend: () -> Unit = {}

        /** Están, pero todavía no salen en la lista. */
        val hidden = mutableSetOf<String>()
        var gate: CompletableDeferred<Unit>? = null
        private var added = 0

        fun remove(vararg names: String) = sources.getValue(notebooks.last().id).removeAll { it.name in names }

        fun switchAccount() {
            foreign += notebooks
            notebooks.clear()
        }

        fun names(notebook: Int = 0) = sources[notebooks[notebook].id].orEmpty().map { it.name }

        override suspend fun notebooks(token: String) = failNotebooks ?: GoogleResult.Success(notebooks.toList()).also { calls += "notebooks" }

        override suspend fun create(token: String, name: String): GoogleResult<Notebook> =
            answer("create", Notebook("notebooks/${sources.size}", name).also { notebooks += it; sources[it.id] = mutableListOf() })

        override suspend fun sources(token: String, notebookId: String): GoogleResult<List<Source>> {
            calls += "sources"
            gate?.await()
            failSources?.let { return it }
            if (foreign.any { it.id == notebookId }) return GoogleResult.Forbidden("PERMISSION_DENIED")
            if (notebooks.none { it.id == notebookId }) return GoogleResult.Unavailable(404, "NOT_FOUND")
            val list = sources.getValue(notebookId)
            return GoogleResult.Success(list.filter { it.name !in hidden }).also { list.replaceAll { if (it.state == SourceState.PROCESSING) it.read() else it } }
        }

        override suspend fun addText(token: String, notebookId: String, name: String, text: String) = answer("text", add(notebookId, name, SourceState.READY))

        override suspend fun startUpload(token: String, notebookId: String, name: String, type: String, size: Long): GoogleResult<String> {
            calls += "start"
            return failStart ?: GoogleResult.Success("$notebookId|$name")
        }

        override suspend fun received(link: String) = received.also { calls += "received" }

        override suspend fun send(link: String, file: File, from: Long, onSent: (Long) -> Unit): GoogleResult<Source> {
            calls += "send $from"
            failSend?.let {
                // Alcanzó a salir una parte.
                onSent(4)
                return it
            }
            onSend()
            onSent(file.length())
            onSend()
            return answer("send", add(link.substringBefore('|'), link.substringAfter('|'), SourceState.PROCESSING))
        }

        override suspend fun revoke(token: String) = GoogleResult.Success(Unit)

        private fun Source.read() = if (broken) copy(state = SourceState.FAILED, error = 3) else copy(state = SourceState.READY)

        private fun add(notebookId: String, name: String, state: SourceState) =
            Source("$notebookId/${added++}", name, state).also { sources.getValue(notebookId) += it }

        private fun <T> answer(step: String, value: T): GoogleResult<T> = if (lose == step) GoogleResult.Offline else GoogleResult.Success(value)
    }

    private object FakeAuth : GoogleAuth {
        override fun picker() = Intent()
        override suspend fun authorize(account: String?) = AuthResult.Granted("t")
        override fun resultFrom(data: Intent?) = AuthResult.Granted("t")
        override suspend fun forget(token: String) = Unit
    }
}
