package io.github.chhsiching.glmquotanotify.poller

import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.ResetList
import java.time.Instant
import kotlinx.coroutines.flow.Flow

/** One reading of the usage endpoints at a poll (GLOSSARY: Sample). */
data class Sample(
    /** the instant of the reading, server time through the Clock */
    val fetchedAt: Instant,
    val allowances: Allowances?,
    val resets: ResetList?,
)

/**
 * The polling boundary: reads the endpoints on the cadence the spec decides
 * (60 s normally, 10 s at stake, 15 min restricted) and hands out a Sample
 * per completed poll. Its implementation is a later ticket's.
 */
interface Poller {
    fun samples(): Flow<Sample>
}
