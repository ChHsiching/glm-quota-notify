package io.github.chhsiching.glmquotanotify.clock

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** The phone clock corrected by the server's HTTP Date headers. */
interface Clock {
    fun now(): Instant
    fun phoneNow(): Instant
    fun adjustOffset(offset: Duration)
}

/** The zone every screen shows: UTC+8. */
val DISPLAY_ZONE: ZoneId = ZoneOffset.ofHours(8)

class SystemClock : Clock {
    @Volatile private var offset: Duration = Duration.ZERO
    override fun phoneNow(): Instant = Instant.now()
    override fun now(): Instant = phoneNow().plus(offset)
    override fun adjustOffset(offset: Duration) { this.offset = offset }
}
