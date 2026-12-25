package com.luis.kairos.core.classroom

import com.luis.kairos.core.google.GoogleResult

class FakeClassroomClient : ClassroomClient {
    var courses: (token: String) -> GoogleResult<List<Course>> = { GoogleResult.Success(emptyList()) }
    var announcements: (courseId: String) -> GoogleResult<List<Announcement>> = { GoogleResult.Success(emptyList()) }
    var revoke: GoogleResult<Unit> = GoogleResult.Success(Unit)
    val revoked = mutableListOf<String>()

    override suspend fun courses(token: String) = courses.invoke(token)
    override suspend fun announcements(token: String, courseId: String) = announcements.invoke(courseId)
    override suspend fun revoke(token: String) = revoke.also { revoked += token }
}
