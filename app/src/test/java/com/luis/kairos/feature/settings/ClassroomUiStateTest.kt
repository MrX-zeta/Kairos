package com.luis.kairos.feature.settings

import com.luis.kairos.core.google.GoogleState
import com.luis.kairos.core.google.GoogleStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassroomUiStateTest {
    private fun notice(status: GoogleStatus, notice: ClassroomNotice, from: ClassroomWork) =
        classroomUiState(GoogleState(status), ClassroomUiState(notice = notice, noticeFrom = from)).notice

    @Test
    fun `lo que dijo la búsqueda se borra si la cuenta deja de estar conectada`() {
        val found = { status: GoogleStatus -> notice(status, ClassroomNotice.NOTHING_NEW, ClassroomWork.SYNC) }
        assertEquals(ClassroomNotice.NOTHING_NEW, found(GoogleStatus.CONNECTED))
        (GoogleStatus.entries - GoogleStatus.CONNECTED).forEach { assertNull(found(it)) }
    }

    @Test
    fun `lo que dijo conectar o desconectar se queda`() {
        assertEquals(ClassroomNotice.OFFLINE, notice(GoogleStatus.RECONNECT, ClassroomNotice.OFFLINE, ClassroomWork.CONNECT))
        assertEquals(ClassroomNotice.ACCESS_LEFT, notice(GoogleStatus.DISCONNECTED, ClassroomNotice.ACCESS_LEFT, ClassroomWork.DISCONNECT))
    }
}
