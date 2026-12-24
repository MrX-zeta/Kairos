package com.luis.kairos.core.notebook

import android.content.Context
import androidx.annotation.RawRes
import com.luis.kairos.R
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.publishedDate
import java.time.LocalDate

/** Lo que Kairos escribe en un cuaderno, en el idioma de la app. */
interface NotebookTexts {
    /** El nombre y el texto de «Cómo repasar» y «Cómo preparar un examen». */
    val instructions: Map<String, String>

    fun notebook(subject: String, number: Int, part: Int): String

    /** [name] solo lo traen los archivos. [count] distingue las fotos del mismo día y dos archivos que se llaman igual. */
    fun source(subject: String, kind: NoteKind, date: LocalDate, name: String?, count: Int): String
}

/** El primer nombre libre para un apunte. */
fun NotebookTexts.freeSource(subject: String, kind: NoteKind, date: LocalDate, name: String?, taken: Collection<String>): String =
    generateSequence(1, Int::inc).map { source(subject, kind, date, name, it) }.first { it !in taken }

class DeviceNotebookTexts(private val context: Context) : NotebookTexts {
    override val instructions
        get() = mapOf(
            context.getString(R.string.notebook_how_to_review) to raw(R.raw.how_to_review),
            context.getString(R.string.notebook_how_to_prepare) to raw(R.raw.how_to_prepare),
        )

    override fun notebook(subject: String, number: Int, part: Int): String =
        context.getString(R.string.notebook_name, subject, number) + if (part > 1) " ($part)" else ""

    override fun source(subject: String, kind: NoteKind, date: LocalDate, name: String?, count: Int): String {
        val from = if (kind == NoteKind.SYLLABUS) context.getString(R.string.notebook_syllabus) else context.resources.publishedDate(date)
        if (name == null) return "$subject $from $count"
        return "$subject $from · $name" + if (count > 1) " ($count)" else ""
    }

    private fun raw(@RawRes id: Int) = context.resources.openRawResource(id).bufferedReader().use { it.readText() }
}
