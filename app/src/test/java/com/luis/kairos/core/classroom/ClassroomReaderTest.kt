package com.luis.kairos.core.classroom

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ClassroomReaderTest {
    private val auth = FakeClassroomAuth()
    private val client = FakeClassroomClient()
    private val reader = ClassroomReader(auth, client)
    private val courses = listOf(Course("1", "Redes"))

    @Test
    fun `con un token caducado lo limpia y reintenta una sola vez`() = runTest {
        client.courses = { token -> if (token == "t1") ClassroomResult.Unauthorized else ClassroomResult.Success(courses) }
        assertEquals(ClassroomResult.Success(courses), reader.courses())
        assertEquals(listOf("t1"), auth.forgotten)

        client.courses = { ClassroomResult.Unauthorized }
        assertEquals(ClassroomResult.Unauthorized, reader.courses())
        assertEquals(listOf("t1", "t2", "t3"), auth.forgotten)
    }

    @Test
    fun `sin permiso no llega a pedir nada`() = runTest {
        client.courses = { error("no debía llamar") }
        val expected = mapOf(
            AuthResult.Incomplete to ClassroomResult.Unauthorized,
            AuthResult.Offline to ClassroomResult.Offline,
            AuthResult.NotAvailable to ClassroomResult.Unavailable,
            AuthResult.Failed to ClassroomResult.Unavailable,
        )
        expected.forEach { (permission, result) ->
            auth.answer = permission
            assertEquals(result, reader.courses())
        }
        assertEquals(emptyList<String>(), auth.forgotten)
    }
}
