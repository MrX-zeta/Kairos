package com.luis.kairos.core.google

import android.content.Intent

/** Da t1 y, cada vez que se olvida uno, el siguiente. Con [answers] o [answer] responde eso. */
class FakeGoogleAuth(var answer: AuthResult? = null) : GoogleAuth {
    val answers = ArrayDeque<AuthResult>()
    val forgotten = mutableListOf<String>()

    /** Con qué cuenta se pidió cada vez. */
    val asked = mutableListOf<String?>()

    override fun picker() = error("la abre la pantalla")
    override suspend fun authorize(account: String?) =
        answers.removeFirstOrNull() ?: answer ?: AuthResult.Granted("t${forgotten.size + 1}").also { asked += account }
    override fun resultFrom(data: Intent?) = answer ?: AuthResult.Cancelled
    override suspend fun forget(token: String) {
        forgotten += token
    }
}
