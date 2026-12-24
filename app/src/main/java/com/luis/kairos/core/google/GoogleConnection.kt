package com.luis.kairos.core.google

import android.content.Intent
import java.time.Clock
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Una cuenta de Google y su permiso para una sola cosa. Classroom usa la escolar y los cuadernos, la personal:
 * leer, renovar o desconectar una no toca a la otra. Sin conectar no usa la red.
 */
abstract class GoogleConnection(
    private val auth: GoogleAuth,
    protected val store: GoogleStore,
    private val clock: Clock,
    /** Si la otra conexión usa esa cuenta: Google quita el permiso de toda la app, así que cerraría las dos. */
    private val isShared: suspend (account: String?) -> Boolean,
    /** Avisa cuando Google deja de aceptar el permiso. */
    private val onLost: () -> Unit,
) {
    // Una lectura en segundo plano no debe coincidir con quitar o renovar el permiso.
    private val mutex = Mutex()

    val state: Flow<GoogleState> = store.state

    /** Lo primero que se lee con la cuenta, para comprobar que sirve. No crea nada. */
    protected abstract suspend fun firstRead(token: String): GoogleResult<*>

    /** Cómo queda la cuenta después de esa lectura. Nulo si no se puede usar. */
    protected abstract fun statusAfter(read: GoogleResult<*>): GoogleStatus?

    protected abstract suspend fun revoke(token: String): GoogleResult<Unit>

    protected open suspend fun onDisconnected() = Unit

    fun picker(): Intent = auth.picker()

    /** Con [AuthResult.NeedsConsent] falta abrir esa pantalla y pasar lo que responda a [finish]. */
    suspend fun connect(account: String?): AuthResult = mutex.withLock {
        val current = auth.authorize(account)
        if (current !is AuthResult.Granted || isShared(account)) return settle(current, account, renewed = false)
        // Sin quitarlo antes, Google respondería en silencio y no empezarían otros siete días.
        if (revoke(current.token) == GoogleResult.Offline) return AuthResult.Offline
        auth.forget(current.token)
        store.update { if (it.status == GoogleStatus.CONNECTED) it.copy(status = GoogleStatus.RECONNECT) else it }
        settle(auth.authorize(account), account, renewed = true)
    }

    suspend fun finish(data: Intent?, account: String?): AuthResult =
        mutex.withLock { settle(auth.resultFrom(data), account, renewed = true) }

    private suspend fun settle(answer: AuthResult, account: String?, renewed: Boolean): AuthResult {
        if (answer !is AuthResult.Granted) return answer
        val read = firstRead(answer.token)
        val status = statusAfter(read)
        if (status == null) {
            // Una cuenta que no sirve no se queda con el permiso dado.
            if (read is GoogleResult.Forbidden && !isShared(account)) {
                revoke(answer.token)
                auth.forget(answer.token)
            }
            return AuthResult.Refused(read as GoogleResult.Failure)
        }
        store.update {
            // Si Google no volvió a preguntar, los siete días siguen contando desde antes.
            val since = it.authorizedAt.takeIf { _ -> !renewed && it.status == GoogleStatus.CONNECTED }
            it.copy(status = status, account = account, authorizedAt = since ?: clock.instant())
        }
        return answer
    }

    /** Dice si también se quitó el permiso en Google, o si lo sigue usando la otra conexión. */
    suspend fun disconnect(): Boolean = withContext(NonCancellable) {
        mutex.withLock {
            val account = state.first().account
            val removed = if (isShared(account)) account != null else removePermission(account)
            onDisconnected()
            store.update { GoogleState(detectExams = it.detectExams, wifiOnly = it.wifiOnly) }
            removed
        }
    }

    private suspend fun removePermission(account: String?): Boolean = when (val permission = auth.authorize(account)) {
        is AuthResult.Granted -> {
            val result = revoke(permission.token)
            auth.forget(permission.token)
            result is GoogleResult.Success
        }
        // Ya no había nada que quitar.
        is AuthResult.NeedsConsent -> true
        else -> false
    }

    /** El token que guardó Google puede haber caducado: se limpia y se intenta una vez más. */
    protected suspend fun <T> withToken(request: suspend (String) -> GoogleResult<T>): GoogleResult<T> = mutex.withLock {
        val saved = state.first()
        if (saved.status != GoogleStatus.CONNECTED) return GoogleResult.Unauthorized
        repeat(2) {
            val token = when (val permission = auth.authorize(saved.account)) {
                is AuthResult.Granted -> permission.token
                is AuthResult.NeedsConsent, AuthResult.Incomplete -> return lost()
                AuthResult.Offline -> return GoogleResult.Offline
                else -> return GoogleResult.Unavailable(0)
            }
            val result = request(token)
            if (result != GoogleResult.Unauthorized) return result
            auth.forget(token)
        }
        return lost()
    }

    /** Avisa una sola vez: a partir de aquí ya no se vuelve a leer. */
    private suspend fun lost(): GoogleResult.Unauthorized {
        store.update { it.copy(status = GoogleStatus.RECONNECT) }
        onLost()
        return GoogleResult.Unauthorized
    }
}
