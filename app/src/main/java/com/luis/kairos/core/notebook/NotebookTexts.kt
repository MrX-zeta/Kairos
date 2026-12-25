package com.luis.kairos.core.notebook

import android.content.Context
import androidx.annotation.RawRes
import com.luis.kairos.R
import com.luis.kairos.core.data.NoteKind
import com.luis.kairos.core.data.publishedDate
import java.time.LocalDate
import java.time.LocalDateTime

/** Lo que Kairos escribe en un cuaderno, en el idioma de la app. */
interface NotebookTexts {
    /** El nombre y el texto de la guía «Cómo estudiar». */
    val instructions: Map<String, String>

    fun notebook(subject: String, number: Int, part: Int): String

    /** [name] no lo traen las fotos. [count] distingue las del mismo día y dos archivos que se llaman igual. */
    fun source(subject: String, kind: NoteKind, date: LocalDate, name: String?, count: Int): String
}

/** El primer nombre libre para un apunte. */
fun NotebookTexts.freeSource(subject: String, kind: NoteKind, date: LocalDate, name: String?, taken: Collection<String>): String =
    generateSequence(1, Int::inc).map { source(subject, kind, date, name, it) }.first { it !in taken }

class DeviceNotebookTexts(private val context: Context) : NotebookTexts {
    override val instructions
        get() = mapOf(context.getString(R.string.notebook_how_to_study) to raw(R.raw.how_to_study))

    override fun notebook(subject: String, number: Int, part: Int): String =
        context.getString(R.string.notebook_name, subject, number) + if (part > 1) " ($part)" else ""

    override fun source(subject: String, kind: NoteKind, date: LocalDate, name: String?, count: Int): String {
        val again = if (count > 1) " ($count)" else ""
        // El plan ya trae su nombre completo.
        if (kind == NoteKind.PLAN) return "$name$again"
        val from = if (kind == NoteKind.SYLLABUS) context.getString(R.string.notebook_syllabus) else context.resources.publishedDate(date)
        if (name == null) return "$subject $from $count"
        return "$subject $from · $name$again"
    }

    /** El nombre y el texto de «Mi plan». */
    fun plan(plan: StudyPlan, at: LocalDateTime): Pair<String, String> = context.resources.run { planName(at) to planText(plan) }

    private fun raw(@RawRes id: Int) = context.resources.openRawResource(id).bufferedReader().use { it.readText() }
}
