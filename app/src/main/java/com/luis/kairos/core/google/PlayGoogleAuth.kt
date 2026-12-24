package com.luis.kairos.core.google

import android.accounts.Account
import android.accounts.AccountManager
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

private const val GOOGLE_ACCOUNT = "com.google"

/** Google Play Services reconoce la app por su paquete y su firma: aquí no hay ningún ID ni secreto. */
class PlayGoogleAuth(private val context: Context, scopes: List<String>) : GoogleAuth {
    private val scopes = scopes.map(::Scope)
    private val google = Identity.getAuthorizationClient(context)

    override fun picker(): Intent = AccountManager.newChooseAccountIntent(null, null, arrayOf(GOOGLE_ACCOUNT), null, null, null, null)

    override suspend fun authorize(account: String?): AuthResult {
        if (GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
            return AuthResult.NotAvailable
        }
        // Sin red, Google puede tardar o abrir su pantalla para nada.
        if (context.getSystemService(ConnectivityManager::class.java).activeNetwork == null) return AuthResult.Offline
        val request = AuthorizationRequest.builder().setRequestedScopes(scopes)
        if (account != null) request.setAccount(Account(account, GOOGLE_ACCOUNT))
        val task = google.authorize(request.build()).await()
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
            // En la pantalla de Google se puede aceptar solo una parte.
            !grantedScopes.containsAll(scopes.map(Scope::getScopeUri)) -> AuthResult.Incomplete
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
