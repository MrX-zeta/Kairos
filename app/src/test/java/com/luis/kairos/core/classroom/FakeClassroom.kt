package com.luis.kairos.core.classroom

import android.content.Intent

/** Da t1 y, cada vez que se olvida uno, el siguiente. Con [answers] o [answer] responde eso. */
class FakeClassroomAuth(var answer: AuthResult? = null) : ClassroomAuth {
    val answers = ArrayDeque<AuthResult>()
    val forgotten = mutableListOf<String>()

    override suspend fun authorize() = answers.removeFirstOrNull() ?: answer ?: AuthResult.Granted("t${forgotten.size + 1}")
    override fun resultFrom(data: Intent?) = answer ?: AuthResult.Cancelled
    override suspend fun forget(token: String) {
        forgotten += token
    }
}

class FakeClassroomClient : ClassroomClient {
    var courses: (token: String) -> ClassroomResult<List<Course>> = { ClassroomResult.Success(emptyList()) }
    var announcements: (courseId: String) -> ClassroomResult<List<Announcement>> = { ClassroomResult.Success(emptyList()) }
    var revoke: ClassroomResult<Unit> = ClassroomResult.Success(Unit)
    val revoked = mutableListOf<String>()

    override suspend fun courses(token: String) = courses.invoke(token)
    override suspend fun announcements(token: String, courseId: String) = announcements.invoke(courseId)
    override suspend fun revoke(token: String) = revoke.also { revoked += token }
}
