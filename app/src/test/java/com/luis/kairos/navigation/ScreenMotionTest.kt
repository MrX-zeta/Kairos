package com.luis.kairos.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenMotionTest {
    @Test
    fun `cada pantalla viene de su lado`() {
        TopDestination.entries.forEach { assertNull(originOf(it.route)) }
        listOf("settings", "settings/classroom", "exams/previous", "notes/subject?id={id}").forEach { assertEquals(Origin.END, originOf(it)) }
        listOf("search", "subjects/form?id={id}", "settings/classroom/courses").forEach { assertEquals(Origin.BELOW, originOf(it)) }
    }
}
