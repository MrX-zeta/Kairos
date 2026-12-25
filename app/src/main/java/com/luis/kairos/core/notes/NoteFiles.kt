package com.luis.kairos.core.notes

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.net.Uri
import android.provider.OpenableColumns
import android.util.LruCache
import androidx.core.content.FileProvider
import com.luis.kairos.core.data.Note
import com.luis.kairos.core.data.NoteType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.Serializable
import java.util.UUID
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext
import kotlin.math.max

/** Lo que admite Gemini Notebook por archivo. */
const val MAX_FILE_BYTES = 200L * 1024 * 1024

/** Los que se agregan de una vez: los mismos que caben en un cuaderno gratis. */
const val MAX_FILES = 50

val NoteType.mimeType: String
    get() = when (this) {
        NoteType.PHOTO -> "image/jpeg"
        NoteType.PDF -> "application/pdf"
        NoteType.PPTX -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
        NoteType.TEXT -> "text/markdown"
    }

/** Lo que se ofrece en el selector de documentos. Es solo un filtro: al copiarlo se revisa por dentro. */
val PICKER_TYPES = arrayOf("image/*", NoteType.PDF.mimeType, NoteType.PPTX.mimeType)

/** Como se llama fuera de Kairos. */
val Note.shownName: String get() = name?.let { "$it.${type.name.lowercase()}" } ?: file

private const val MAX_PHOTO_SIDE = 2048
private const val PHOTO_QUALITY = 90
private const val MAX_NAME = 120
private const val THUMBNAIL_SIDE = 512
private const val THUMBNAILS_BYTES = 24 * 1024 * 1024

/** Un archivo ya copiado al teléfono que todavía no es un apunte: falta «Listo» o «Guardar». */
data class NewNote(val file: String, val type: NoteType, val name: String?, val size: Long) : Serializable

/** Por qué no se pudo agregar un archivo. */
enum class Refusal { TOO_BIG, NOT_SUPPORTED, UNREADABLE, BAD_PHOTO, TOO_MANY }

data class RefusedFile(val name: String?, val cause: Refusal) : Serializable

sealed interface Taken {
    data class Ok(val note: NewNote) : Taken
    data class Refused(val file: RefusedFile) : Taken
}

/**
 * La carpeta privada de los apuntes. Lo que llega de fuera no es de fiar: se copia, se mira por dentro y recibe un
 * nombre de Kairos. El que traía solo se muestra.
 */
class NoteFiles(private val context: Context) {
    private val folder = File(context.filesDir, "notes")
    private val authority = "${context.packageName}.files"
    private val thumbnails = object : LruCache<String, Bitmap>(THUMBNAILS_BYTES) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount
    }

    fun file(name: String) = File(folder, name)

    /** Para que otra app lo lea, o para que la cámara escriba en él. */
    fun uri(name: String, shownAs: String = name): Uri = FileProvider.getUriForFile(context, authority, file(name), shownAs)

    /** Abre un documento en el visor del teléfono, que solo puede leer ese. */
    fun viewer(note: Note): Intent = Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri(note.file, note.shownName), note.type.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

    /** Manda los apuntes a otra app con el menú de Android. Solo puede leer esos; [titles] es como los recibe. */
    fun share(notes: List<Note>, titles: List<String>): Intent {
        val uris = ArrayList(notes.zip(titles) { note, title -> uri(note.file, "$title.${note.file.substringAfterLast('.')}") })
        val type = notes.map { it.type.mimeType }.distinct().singleOrNull() ?: "*/*"
        val send = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris.first())
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        }
        return Intent.createChooser(send.setType(type).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null)
    }

    /** El archivo donde la cámara deja la foto completa. */
    fun newPhoto(): String = newName("jpg").also { folder.mkdirs() }

    /** Lo que dejó la cámara, ya reducido. Nulo si no se puede leer. */
    suspend fun takePhoto(original: String): NewNote? = withContext(Dispatchers.IO) {
        try {
            store(decode(file(original), MAX_PHOTO_SIDE))
        } catch (_: IOException) {
            null
        } finally {
            delete(original)
        }
    }

    /** Copia un archivo de otra app. */
    suspend fun take(uri: Uri): Taken = withContext(Dispatchers.IO) {
        // Con `file://` o con su propio proveedor, otra app podría pedirle a Kairos que lea lo suyo. Android ignora lo que va antes de la @.
        if (uri.scheme != "content" || uri.authority?.substringAfterLast('@') == authority) return@withContext refused(null, Refusal.UNREADABLE)
        val copy = newName("tmp")
        var name: String? = null
        try {
            name = nameOf(uri)
            folder.mkdirs()
            if (!copy(uri, file(copy))) return@withContext refused(name, Refusal.TOO_BIG)
            when (val type = documentType(file(copy))) {
                null -> photoOrNull(copy)?.let { Taken.Ok(store(it, name)) } ?: refused(name, Refusal.NOT_SUPPORTED)
                else -> {
                    val saved = newName(type.name.lowercase())
                    if (!file(copy).renameTo(file(saved))) return@withContext refused(name, Refusal.UNREADABLE)
                    Taken.Ok(NewNote(saved, type, name, file(saved).length()))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // El proveedor es de otra app y puede fallar con lo que sea: cerró, quitó el permiso o el archivo ya no está.
            refused(name, Refusal.UNREADABLE)
        } finally {
            delete(copy)
        }
    }

    /** Guarda un texto de Kairos y dice con qué nombre quedó. */
    fun write(text: String): String = newName("md").also {
        folder.mkdirs()
        file(it).writeText(text)
    }

    fun delete(name: String) {
        file(name).delete()
        thumbnails.remove(name)
    }

    /** Los que llevan más de [ageMs] en la carpeta. */
    fun olderThan(ageMs: Long): List<String> {
        val limit = System.currentTimeMillis() - ageMs
        return folder.listFiles().orEmpty().filter { it.lastModified() < limit }.map { it.name }
    }

    fun cachedThumbnail(name: String): Bitmap? = thumbnails[name]

    /** La foto reducida, sin abrir la completa. Nula si no se puede leer. */
    suspend fun thumbnail(name: String): Bitmap? =
        thumbnails[name] ?: withContext(ThumbnailDispatcher) { photoOrNull(name, THUMBNAIL_SIDE) }?.also { thumbnails.put(name, it) }

    suspend fun photo(name: String): Bitmap? = withContext(Dispatchers.IO) { photoOrNull(name) }

    private fun nameOf(uri: Uri): String? = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }?.tidyFileName()

    /** Falso si pesa de más. No se confía en el tamaño que dice la otra app. */
    private suspend fun copy(uri: Uri, to: File): Boolean {
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException()
        input.use {
            to.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    coroutineContext.ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) return true
                    total += read
                    if (total > MAX_FILE_BYTES) return false
                    output.write(buffer, 0, read)
                }
            }
        }
    }

    /** Vuelve a escribir la foto: más chica, derecha y sin sus datos ocultos, como la ubicación. */
    private fun store(photo: Bitmap, shownAs: String? = null): NewNote {
        val name = newName("jpg")
        var written = false
        try {
            written = file(name).outputStream().use { photo.compress(Bitmap.CompressFormat.JPEG, PHOTO_QUALITY, it) }
            if (!written) throw IOException()
        } finally {
            photo.recycle()
            if (!written) delete(name)
        }
        return NewNote(name, NoteType.PHOTO, shownAs, file(name).length())
    }

    private fun photoOrNull(name: String, side: Int = MAX_PHOTO_SIDE): Bitmap? = try {
        decode(file(name), side)
    } catch (_: IOException) {
        null
    }

    private fun decode(file: File, side: Int): Bitmap = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val scale = side.toFloat() / max(info.size.width, info.size.height)
        if (scale < 1) {
            decoder.setTargetSize(max(1, (info.size.width * scale).toInt()), max(1, (info.size.height * scale).toInt()))
        }
        // Lo transparente quedaría negro al guardarla como JPEG.
        decoder.setPostProcessor {
            it.drawColor(Color.WHITE, PorterDuff.Mode.DST_OVER)
            PixelFormat.OPAQUE
        }
    }

    private fun refused(name: String?, cause: Refusal) = Taken.Refused(RefusedFile(name, cause))

    private fun newName(extension: String) = "${UUID.randomUUID()}.$extension"

    private companion object {
        /** De dos en dos: al bajar rápido, las que ya pasaron se cancelan antes de empezar. */
        val ThumbnailDispatcher = Dispatchers.IO.limitedParallelism(2)
    }
}

/** El tipo por lo que tiene dentro, no por su nombre ni por lo que dice la otra app. */
internal fun documentType(file: File): NoteType? {
    val head = ByteArray(1024)
    val length = file.inputStream().use { it.read(head) }.coerceAtLeast(0)
    val text = String(head, 0, length, Charsets.ISO_8859_1)
    return when {
        "%PDF-" in text -> NoteType.PDF
        text.startsWith("PK\u0003\u0004") && isPresentation(file) -> NoteType.PPTX
        else -> null
    }
}

private fun isPresentation(file: File): Boolean = try {
    ZipFile(file).use { it.getEntry("ppt/presentation.xml") != null }
} catch (_: IOException) {
    false
}

/** En una línea, sin caracteres invisibles y sin su extensión, que ya se ve como tipo. */
internal fun String.tidyFileName(): String? = replace(Regex("[\\p{C}\\s]+"), " ")
    .trim()
    .replace(Regex("\\.(pdf|pptx)$", RegexOption.IGNORE_CASE), "")
    .take(MAX_NAME)
    .ifEmpty { null }
