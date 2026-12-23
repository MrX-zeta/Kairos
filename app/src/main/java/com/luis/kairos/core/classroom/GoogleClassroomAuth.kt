package com.luis.kairos.core.classroom

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

private val SCOPES = listOf("courses", "announcements").map { Scope("https://www.googleapis.com/auth/classroom.$it.readonly") }

/** Google Play Services reconoce la app por su paquete y su firma: aquí no hay ningún ID ni secreto. */
class GoogleClassroomAuth(private val context: Context) : ClassroomAuth {
    private val google = Identity.getAuthorizationClient(context)

    override suspend fun authorize(): AuthResult {
        if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
            return AuthResult.NotAvailable
        }
        // Sin red, Google puede tardar o abrir su pantalla para nada.
        if (context.getSystemService(ConnectivityManager::class.java).activeNetwork == null) return AuthResult.Offline
        val task = google.authorize(AuthorizationRequest.builder().setRequestedScopes(SCOPES).build()).await()
        return if (task.isSuccessful) task.result.toAuthResult() else task.exception.toAuthResult()
    }

    override fun resultFrom(data: Intent?): AuthResult {
        if (data == null) return AuthResult.Cancelled
        return try {
            google.getAuthorizationResultFromIntent(data).toAuthResult()
        } catch (exception: ApiException) {
            exception.toAuthResult()
        }
    }

    // Si falla no hay nada que hacer: el token caduca solo en una hora.
    override suspend fun forget(token: String) {
        google.clearToken(ClearTokenRequest.builder().setToken(token).build()).await()
    }

    private fun AuthorizationResult.toAuthResult(): AuthResult {
        val screen = pendingIntent
        val token = accessToken
        return when {
            hasResolution() && screen != null -> AuthResult.NeedsConsent(screen)
            token == null -> AuthResult.Failed
            // En la pantalla de Google se puede aceptar solo uno.
            !grantedScopes.containsAll(SCOPES.map(Scope::getScopeUri)) -> AuthResult.Incomplete
            else -> AuthResult.Granted(token)
        }
    }

    private fun Exception?.toAuthResult(): AuthResult = when ((this as? ApiException)?.statusCode) {
        CommonStatusCodes.CANCELED -> AuthResult.Cancelled
        CommonStatusCodes.NETWORK_ERROR -> AuthResult.Offline
        CommonStatusCodes.API_NOT_CONNECTED -> AuthResult.NotAvailable
        else -> AuthResult.Failed
    }
}

/** Espera a que termine, bien o mal. */
private suspend fun <T> Task<T>.await(): Task<T> = suspendCancellableCoroutine { waiting ->
    addOnCompleteListener(Runnable::run) { waiting.resume(it) }
}
