package com.luis.kairos.core.google

import android.accounts.AccountManager
import android.app.PendingIntent
import android.content.Intent

sealed interface AuthResult {
    /** El token dura una hora y no se guarda. */
    data class Granted(val token: String) : AuthResult

    /** Falta que el dueño de la cuenta acepte, en la pantalla de Google que abre [screen]. */
    data class NeedsConsent(val screen: PendingIntent) : AuthResult

    data object Cancelled : AuthResult

    /** No aceptó todos los permisos. */
    data object Incomplete : AuthResult

    data object Offline : AuthResult

    /** El teléfono no tiene Google Play Services. */
    data object NotAvailable : AuthResult

    /** Aceptó, pero la primera lectura no funcionó y la cuenta no quedó conectada. */
    data class Refused(val cause: GoogleResult.Failure) : AuthResult

    data object Failed : AuthResult
}

/** El permiso de una cuenta de Google para una sola cosa. Lo administra Google Play Services. */
interface GoogleAuth {
    /** El selector de cuentas del teléfono. Android dice la elegida en `KEY_ACCOUNT_NAME`, sin pedir permisos. */
    fun picker(): Intent

    /** Sin mostrar nada. Sin [account], Google usa la que ya tenía Kairos: así entraron las conexiones viejas. */
    suspend fun authorize(account: String?): AuthResult

    /** Lo que respondió la pantalla de Google. */
    fun resultFrom(data: Intent?): AuthResult

    /** Olvida un token que ya no sirve, para que el siguiente sea nuevo. */
    suspend fun forget(token: String)
}

/** La cuenta elegida en [GoogleAuth.picker]. Nula si se cerró sin elegir. */
fun Intent?.pickedAccount(): String? = this?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.ifBlank { null }
