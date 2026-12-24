package com.luis.kairos.core.notes

import com.luis.kairos.core.data.NoteType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class DocumentTypeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun se_reconoce_por_dentro_y_no_por_su_nombre() {
        assertEquals(NoteType.PDF, documentType(file("%PDF-1.7\n...".toByteArray())))
        assertEquals(NoteType.PPTX, documentType(zip("[Content_Types].xml", "ppt/presentation.xml")))
        assertNull(documentType(zip("[Content_Types].xml", "word/document.xml")))
        assertNull(documentType(file("PK\u0003\u0004 y nada más".toByteArray())))
        assertNull(documentType(file(byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11))))
        assertNull(documentType(file(ByteArray(0))))
    }

    @Test
    fun el_nombre_de_fuera_queda_en_una_linea_y_sin_su_extension() {
        assertEquals("Unidad 2, evidencia digital", "  Unidad 2,\nevidencia\tdigital.PDF ".tidyFileName())
        assertEquals("Clase 3.1", "Clase 3.1.pptx".tidyFileName())
        assertEquals(120, "a".repeat(500).tidyFileName()?.length)
        assertNull(" .pdf ".tidyFileName())
    }

    private fun file(bytes: ByteArray): File = folder.newFile().apply { writeBytes(bytes) }

    private fun zip(vararg entries: String): File = folder.newFile().apply {
        ZipOutputStream(outputStream()).use { zip -> entries.forEach { zip.putNextEntry(ZipEntry(it)) } }
    }
}
