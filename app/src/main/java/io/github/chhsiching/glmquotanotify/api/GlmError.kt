package io.github.chhsiching.glmquotanotify.api

import java.io.IOException

/**
 * Why a call did not return data. Small by design: the four answers the
 * monitor needs to tell apart (issue #1). Any other refusal of the envelope
 * arrives as [Malformed] with the envelope's message riding along; a later
 * ticket splits the no-plan answer out of it if a screen needs it.
 */
sealed class GlmError {

    /** The key was refused: code 401, 令牌已过期或验证不正确. */
    data class KeyRefused(val message: String) : GlmError()

    /** The endpoint could not be reached, timed out, or answered nothing. */
    data class Network(val message: String) : GlmError()

    /** HTTP 429; the Retry-After header's seconds when it says. */
    data class Throttled(val retryAfterSeconds: Long?) : GlmError()

    /** The payload was not usable: bad JSON, or the envelope refused for a
     *  reason the four answers above do not cover. */
    data class Malformed(val message: String, val definiteRefusal: Boolean = false) : GlmError()

    companion object {
        fun fromIo(e: IOException): Network = Network(e.message ?: e.javaClass.simpleName)
    }
}
