package com.luis.kairos.core.classroom

import com.luis.kairos.core.data.tidy

private const val SEPARATOR = """[\s.,:;_|/\\()\[\]\-–—]"""
private const val LETTERS = """[^\s.,:;_|/\\()\[\]\-–—]"""

/** El grupo y el periodo: «7A-», «2026.C3.7A.» o «263 7A ». */
private val LEADING_CODES = Regex("^(?:$SEPARATOR*(?=$LETTERS*\\d)$LETTERS+(?:$SEPARATOR+|$))+")

/** El nombre de una materia a partir del de su curso. Si solo eran códigos, queda como venía. */
fun cleanCourseName(name: String): String {
    val original = name.tidy()
    val clean = original.replace(LEADING_CODES, "").ifEmpty { return original }
    // Con mayúscula al inicio, como cualquier materia.
    return if (clean == clean.uppercase()) clean.lowercase().replaceFirstChar(Char::titlecase) else clean
}
