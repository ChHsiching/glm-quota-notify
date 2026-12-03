package io.github.chhsiching.glmquotanotify.clock

import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * The app's clock: the phone's clock plus an offset. The offset is the median
 * of recent `Date` response headers and is computed in a later ticket; every
 * instant the app shows or reasons with is server time through this interface.
 */
interface Clock {
    fun now(): Instant
}

/** The zone every screen shows: UTC+8, the app's display zone. */
val DISPLAY_ZONE: ZoneId = ZoneOffset.ofHours(8)

/** The phone's own clock, no offset yet. */
class SystemClock : Clock {
    override fun now(): Instant = Instant.now()
}
