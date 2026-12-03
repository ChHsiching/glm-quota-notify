package io.github.chhsiching.glmquotanotify.api

import java.time.Instant

/** The transport facts every result carries: the HTTP code and the response's
 *  `Date` header (the only server clock the payloads have; the clock's offset
 *  is computed from it in a later ticket). */
data class GlmMeta(
    val httpCode: Int,
    val serverDate: Instant?,
)

/** A call's answer: the decoded value, or the reason there is none. */
sealed interface GlmResult<out T> {
    data class Ok<T>(val value: T, val meta: GlmMeta) : GlmResult<T>
    data class Err(val error: GlmError, val meta: GlmMeta?) : GlmResult<Nothing>
}
