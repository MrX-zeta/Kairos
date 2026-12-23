package com.luis.kairos.core.classroom

import android.content.Intent
import com.luis.kairos.core.data.ExamSuggestionRepository
import java.time.Clock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * La cuenta escolar: la conecta, lee con ella y la desconecta. Sin conectar no usa la red.
 * [onLost] avisa cuando Google deja de aceptar el permiso.
 */
class ClassroomConnection(
    private val auth: ClassroomAuth,
    private val client: ClassroomClient,
    private val store: ClassroomStore,
    private val suggestions: ExamSuggestionRepository,
    private val clock: Clock,
    private val onLost: () -> Unit,
) {
    // Una lectura en segundo plano no debe coincidir con quitar o renovar el permiso.
    private val mutex = Mutex()

    val state = store.state

    /** Con [AuthResult.NeedsConsent] falta abrir esa pantalla y pasar lo que responda a [finish]. */
    suspend fun connect(): AuthResult = mutex.withLock {
        val current = auth.authorize()
        if (current !is AuthResult.Granted) return settle(current)
        // Sin quitarlo antes, Google respondería en silencio y no empezarían otros siete días.
        if (client.revoke(current.token) == ClassroomResult.Offline) return AuthResult.Offline
        auth.forget(current.token)
        store.update { if (it.status == ClassroomStatus.CONNECTED) it.copy(status = ClassroomStatus.RECONNECT) else it }
        settle(auth.authorize())
    }

    suspend fun finish(data: Intent?): AuthResult = mutex.withLock { settle(auth.resultFrom(data)) }

    private suspend fun settle(answer: AuthResult): AuthResult {
        if (answer is AuthResult.Granted) {
            val blocked = client.courses(answer.token) == ClassroomResult.Forbidden
            val status = if (blocked) ClassroomStatus.BLOCKED else ClassroomStatus.CONNECTED
            store.update { it.copy(status = status, authorizedAt = clock.instant()) }
        }
        return answer
    }

    /** Dice si también se quitó el permiso en Google. Las materias y los exámenes se quedan. */
    suspend fun disconnect(): Boolean = withContext(NonCancellable) {
        mutex.withLock {
            val removed = when (val permission = auth.authorize()) {
                is AuthResult.Granted -> {
                    val result = client.revoke(permission.token)
                    auth.forget(permission.token)
                    result is ClassroomResult.Success
                }
                // Ya no había nada que quitar.
                is AuthResult.NeedsConsent -> true
                else -> false
            }
            suggestions.deletePending()
            store.update { ClassroomState(detectExams = it.detectExams) }
            removed
        }
    }

    suspend fun setDetectExams(on: Boolean) = store.update { it.copy(detectExams = on) }

    /** Terminó una revisión completa. */
    suspend fun onChecked() = store.update { it.copy(checkedAt = clock.instant()) }

    suspend fun courses(): ClassroomResult<List<Course>> = withToken(client::courses).also { result ->
        if (result == ClassroomResult.Forbidden) store.update { it.copy(status = ClassroomStatus.BLOCKED) }
    }

    suspend fun announcements(courseId: String): ClassroomResult<List<Announcement>> =
        withToken { client.announcements(it, courseId) }

    /** El token que guardó Google puede haber caducado: se limpia y se intenta una vez más. */
    private suspend fun <T> withToken(request: suspend (String) -> ClassroomResult<T>): ClassroomResult<T> = mutex.withLock {
        if (state.first().status != ClassroomStatus.CONNECTED) return ClassroomResult.Unauthorized
        repeat(2) {
            val token = when (val permission = auth.authorize()) {
                is AuthResult.Granted -> permission.token
                is AuthResult.NeedsConsent, AuthResult.Incomplete -> return lost()
                AuthResult.Offline -> return ClassroomResult.Offline
                AuthResult.Cancelled, AuthResult.Failed, AuthResult.NotAvailable -> return ClassroomResult.Unavailable
            }
            val result = request(token)
            if (result != ClassroomResult.Unauthorized) return result
            auth.forget(token)
        }
        return lost()
    }

    /** Avisa una sola vez: a partir de aquí ya no se vuelve a leer. */
    private suspend fun lost(): ClassroomResult.Unauthorized {
        store.update { it.copy(status = ClassroomStatus.RECONNECT) }
        onLost()
        return ClassroomResult.Unauthorized
    }
}
