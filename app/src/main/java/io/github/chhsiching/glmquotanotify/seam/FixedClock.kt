package io.github.chhsiching.glmquotanotify.seam

import io.github.chhsiching.glmquotanotify.clock.Clock
import java.time.Duration
import java.time.Instant

/**
 * The fixed clock of the test seam: it starts at an instant (the scenario's
 * `now`) and is advanced by a span, so a test can freeze the app at the
 * prototype's time and walk it forward.
 */
class FixedClock(private var current: Instant) : Clock {

    override fun now(): Instant = current

    fun advance(span: Duration) {
        current = current.plus(span)
    }

    fun set(instant: Instant) {
        current = instant
    }
}
