package com.luis.kairos.core.classroom

/** Lee Classroom con el permiso de la cuenta. Con [ClassroomResult.Unauthorized] hay que volver a entrar. */
class ClassroomReader(private val auth: ClassroomAuth, private val client: ClassroomClient) {
    suspend fun courses(): ClassroomResult<List<Course>> = withToken(client::courses)

    suspend fun announcements(courseId: String): ClassroomResult<List<Announcement>> =
        withToken { client.announcements(it, courseId) }

    /** El token que guardó Google puede haber caducado: se limpia y se intenta una vez más. */
    private suspend fun <T> withToken(request: suspend (String) -> ClassroomResult<T>): ClassroomResult<T> {
        repeat(2) {
            val token = when (val permission = auth.authorize()) {
                is AuthResult.Granted -> permission.token
                is AuthResult.NeedsConsent, AuthResult.Incomplete -> return ClassroomResult.Unauthorized
                AuthResult.Offline -> return ClassroomResult.Offline
                AuthResult.Cancelled, AuthResult.Failed, AuthResult.NotAvailable -> return ClassroomResult.Unavailable
            }
            val result = request(token)
            if (result != ClassroomResult.Unauthorized) return result
            auth.forget(token)
        }
        return ClassroomResult.Unauthorized
    }
}
