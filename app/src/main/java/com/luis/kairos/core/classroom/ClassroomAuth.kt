package com.luis.kairos.core.classroom

import android.app.PendingIntent
import android.content.Intent

sealed interface AuthResult {
    /** El token dura una hora y no se guarda. */
    data class Granted(val token: String) : AuthResult

    /** Falta que el dueño de la cuenta acepte, en la pantalla de Google que abre [screen]. */
    data class NeedsConsent(val screen: PendingIntent) : AuthResult

    data object Cancelled : AuthResult

    /** Aceptó solo uno de los dos permisos. */
    data object Incomplete : AuthResult

    data object Offline : AuthResult

    /** El teléfono no tiene Google Play Services. */
    data object NotAvailable : AuthResult

    data object Failed : AuthResult
}

/** El permiso para leer Classroom. Lo administra Google Play Services. */
interface ClassroomAuth {
    /** Sin mostrar nada. */
    suspend fun authorize(): AuthResult

    /** Lo que respondió la pantalla de Google. */
    fun resultFrom(data: Intent?): AuthResult

    /** Olvida un token que ya no sirve, para que el siguiente sea nuevo. */
    suspend fun forget(token: String)
}
