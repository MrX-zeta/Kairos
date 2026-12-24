package com.luis.kairos.feature.settings

import com.luis.kairos.core.classroom.ClassroomState
import com.luis.kairos.core.classroom.ClassroomStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ClassroomUiStateTest {
    private fun notice(status: ClassroomStatus, notice: ClassroomNotice, from: ClassroomWork) =
        classroomUiState(ClassroomState(status), ClassroomUiState(notice = notice, noticeFrom = from)).notice

    @Test
    fun `lo que dijo la búsqueda se borra si la cuenta deja de estar conectada`() {
        val found = { status: ClassroomStatus -> notice(status, ClassroomNotice.NOTHING_NEW, ClassroomWork.SYNC) }
        assertEquals(ClassroomNotice.NOTHING_NEW, found(ClassroomStatus.CONNECTED))
        (ClassroomStatus.entries - ClassroomStatus.CONNECTED).forEach { assertNull(found(it)) }
    }

    @Test
    fun `lo que dijo conectar o desconectar se queda`() {
        assertEquals(ClassroomNotice.OFFLINE, notice(ClassroomStatus.RECONNECT, ClassroomNotice.OFFLINE, ClassroomWork.CONNECT))
        assertEquals(ClassroomNotice.ACCESS_LEFT, notice(ClassroomStatus.DISCONNECTED, ClassroomNotice.ACCESS_LEFT, ClassroomWork.DISCONNECT))
    }
}
