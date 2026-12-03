package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.clock.Clock
import java.time.Duration
import java.time.Instant

/** The fixed phone clock; tests advance it without waiting for real time. */
class FixedClock(@Volatile private var current: Instant) : Clock {
    @Volatile private var offset: Duration = Duration.ZERO
    override fun phoneNow(): Instant = current
    override fun now(): Instant = current.plus(offset)
    override fun adjustOffset(offset: Duration) { this.offset = offset }
    fun advance(span: Duration) { current = current.plus(span) }
    fun set(instant: Instant) { current = instant }
}
