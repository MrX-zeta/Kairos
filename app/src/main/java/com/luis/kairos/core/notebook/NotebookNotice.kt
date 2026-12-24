package com.luis.kairos.core.notebook

import androidx.annotation.StringRes
import com.luis.kairos.R
import com.luis.kairos.core.google.GoogleResult

/** Por qué no se pudo. [code] es lo que respondió Google, sin datos de la cuenta. */
data class NotebookNotice(val cause: Cause, val code: String = "") {
    enum class Cause(@StringRes val text: Int) {
        OFFLINE(R.string.classroom_offline),
        NOT_AVAILABLE(R.string.notebook_not_available),
        INCOMPLETE(R.string.notebook_incomplete),
        FAILED(R.string.classroom_failed),
        ACCESS_LEFT(R.string.classroom_access_left),
        SCHOOL_ACCOUNT(R.string.notebook_school_account),
        NEVER_OPENED(R.string.notebook_never_opened),
        API_OFF(R.string.notebook_api_off),
        REFUSED(R.string.notebook_refused),
    }
}

fun GoogleResult.Failure.toNotice(): NotebookNotice =
    if (this == GoogleResult.Offline) NotebookNotice(NotebookNotice.Cause.OFFLINE) else refusal(code())

/** El código que se muestra y se guarda junto al apunte. */
internal fun GoogleResult.Failure.code(): String = when (this) {
    GoogleResult.Offline -> ""
    GoogleResult.Unauthorized -> "401"
    is GoogleResult.Forbidden -> "403 $reason".trim()
    is GoogleResult.Unavailable -> "$code $reason".trim()
}

/** Lo que significa un código de [code]. */
fun refusal(code: String) = NotebookNotice(
    when (code) {
        "403 SERVICE_DISABLED" -> NotebookNotice.Cause.API_OFF
        "403", "403 WORKSPACE_ACCOUNT_NOT_SUPPORTED", "403 PERMISSION_DENIED" -> NotebookNotice.Cause.SCHOOL_ACCOUNT
        else -> if (code.startsWith("404")) NotebookNotice.Cause.NEVER_OPENED else NotebookNotice.Cause.REFUSED
    },
    code,
)
