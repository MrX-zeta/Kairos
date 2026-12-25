package com.luis.kairos.core.notes

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.core.net.toUri
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.NoteType
import com.luis.kairos.core.data.Subject
import com.luis.kairos.core.data.SubjectColor
import com.luis.kairos.core.data.SubjectRepository
import com.luis.kairos.core.database.KairosDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Clock
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Los archivos llegan de MediaStore, que es otra app: así se prueba la entrada de verdad. */
class NoteFilesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val files = NoteFiles(context)
    private val folder = File(context.filesDir, "notes")
    private val before = folder.list().orEmpty().toSet()
    private val inserted = mutableListOf<Uri>()
    private val database = Room.inMemoryDatabaseBuilder(context, KairosDatabase::class.java).build()
    private val notes = NoteRepository(database.notes(), database.notebooks(), files, Clock.systemUTC())
    private val subjects = SubjectRepository(database.subjects(), Clock.systemUTC(), notes::deleteFilesOf)
    private val today = LocalDate.of(2027, 1, 14)

    @After
    fun clean() {
        database.close()
        inserted.forEach { context.contentResolver.delete(it, null, null) }
        (folder.list().orEmpty().toSet() - before).forEach(files::delete)
    }

    @Test
    fun la_foto_queda_chica_derecha_y_sin_ubicacion() = runBlocking {
        val original = File(context.cacheDir, "original.jpg")
        // Acostada: arriba roja y abajo azul. Con la vuelta de 90°, la roja queda a la derecha.
        val bitmap = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        android.graphics.Canvas(bitmap).drawRect(0f, 0f, 4000f, 1500f, android.graphics.Paint().apply { color = Color.RED })
        original.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        ExifInterface(original.path).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, "${ExifInterface.ORIENTATION_ROTATE_90}")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE, "19/1,25/1,0/1")
            setAttribute(ExifInterface.TAG_GPS_LATITUDE_REF, "N")
            saveAttributes()
        }
        val note = ok(insert("image/jpeg", "IMG_1.jpg", original.readBytes()))
        original.delete()

        assertEquals(NoteType.PHOTO, note.type)
        val saved = files.file(note.file)
        assertNull(ExifInterface(saved.path).getAttribute(ExifInterface.TAG_GPS_LATITUDE))
        val photo = BitmapFactory.decodeFile(saved.path)
        assertEquals(1536 to 2048, photo.width to photo.height)
        assertTrue(Color.red(photo.getPixel(1300, 1000)) > 200)
        assertTrue(Color.blue(photo.getPixel(200, 1000)) > 200)
    }

    @Test
    fun lo_transparente_queda_sobre_blanco() = runBlocking {
        val bytes = ByteArrayOutputStream()
        Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, bytes)
        val note = ok(insert("image/png", "a.png", bytes.toByteArray()))
        assertEquals(Color.WHITE, BitmapFactory.decodeFile(files.file(note.file).path).getPixel(20, 20))
    }

    @Test
    fun los_documentos_se_copian_tal_cual_y_su_nombre_nunca_es_la_ruta() = runBlocking {
        val pdf = "%PDF-1.7 ".toByteArray() + ByteArray(300_000) { it.toByte() }
        val note = ok(insert("application/pdf", "Unidad 2.pdf", pdf))
        assertEquals(NoteType.PDF to "Unidad 2", note.type to note.name)
        assertEquals(folder, files.file(note.file).parentFile)
        assertFalse("Unidad" in note.file)
        assertTrue(pdf.contentEquals(files.file(note.file).readBytes()))

        val slides = ByteArrayOutputStream()
        ZipOutputStream(slides).use { it.putNextEntry(ZipEntry("ppt/presentation.xml")) }
        assertEquals(NoteType.PPTX, ok(insert(NoteType.PPTX.mimeType, "Clase 3.pptx", slides.toByteArray())).type)
    }

    @Test
    fun lo_que_no_se_admite_no_deja_nada_en_la_carpeta() = runBlocking {
        val here = folder.list().orEmpty().toSet()
        // Dice ser PDF, pero no lo es.
        assertEquals(Refusal.NOT_SUPPORTED, refused(insert("application/pdf", "falso.pdf", "hola".toByteArray())))
        assertEquals(Refusal.NOT_SUPPORTED, refused(insert("image/jpeg", "rota.jpg", byteArrayOf(-1, -40, -1, 0, 1, 2))))
        // Otra app no puede pedir por Kairos sus propios archivos.
        assertEquals(Refusal.UNREADABLE, refused(context.getDatabasePath("kairos.db").toUri()))
        val own = File(folder, "propia.jpg").apply { parentFile?.mkdirs(); writeText("x") }
        assertEquals(Refusal.UNREADABLE, refused(files.uri(own.name)))
        // Android quita el usuario de adelante y abre la misma.
        assertEquals(Refusal.UNREADABLE, refused(files.uri(own.name).run { buildUpon().encodedAuthority("0@$authority").build() }))
        own.delete()
        assertEquals(Refusal.UNREADABLE, refused("content://no.existe/1".toUri()))
        assertEquals(here, folder.list().orEmpty().toSet())
    }

    @Test
    fun borrar_un_apunte_o_su_materia_borra_los_archivos() = runBlocking {
        subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE))
        val subject = subjects.subjects.first().single()
        val new = List(3) { ok(insert("application/pdf", "Unidad $it.pdf", "%PDF-$it".toByteArray())) }
        notes.save(subject.id, NoteKind.CLASS, today, new)
        val saved = notes.notes(subject.id).first()
        assertEquals(new.map { it.file }, saved.map { it.file })

        notes.delete(saved.first())
        assertEquals(listOf(false, true, true), new.map { files.file(it.file).exists() })

        subjects.delete(subject.id)
        assertEquals(listOf(false, false, false), new.map { files.file(it.file).exists() })
        assertEquals(emptyList<Any>(), database.notes().all())
    }

    @Test
    fun la_limpieza_solo_quita_lo_que_quedo_sin_su_par() = runBlocking {
        subjects.save(Subject(name = "Redes", symbol = "Re", color = SubjectColor.BLUE))
        val id = subjects.subjects.first().single().id
        val (saved, lost, recent, abandoned) = List(4) { ok(insert("application/pdf", "Limpieza $it.pdf", "%PDF-$it".toByteArray())) }
        notes.save(id, NoteKind.SYLLABUS, today, listOf(saved, lost))
        val old = System.currentTimeMillis() - 8 * 24 * 60 * 60 * 1000L
        files.file(saved.file).setLastModified(old)
        files.file(abandoned.file).setLastModified(old)
        files.file(lost.file).delete()

        notes.clean()

        assertEquals(listOf(saved.file), notes.notes(id).first().map { it.file })
        assertEquals(listOf(true, true, false), listOf(saved, recent, abandoned).map { files.file(it.file).exists() })
    }

    private suspend fun ok(uri: Uri) = (files.take(uri) as Taken.Ok).note

    private suspend fun refused(uri: Uri) = (files.take(uri) as Taken.Refused).file.cause

    private fun insert(type: String, name: String, bytes: ByteArray): Uri {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, type)
        }
        val table = if (type.startsWith("image/")) MediaStore.Images.Media.EXTERNAL_CONTENT_URI else MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val uri = checkNotNull(context.contentResolver.insert(table, values))
        inserted += uri
        checkNotNull(context.contentResolver.openOutputStream(uri)).use { it.write(bytes) }
        return uri
    }
}
