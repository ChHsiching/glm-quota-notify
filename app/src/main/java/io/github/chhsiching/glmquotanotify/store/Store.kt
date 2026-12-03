package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.poller.Sample
import kotlinx.coroutines.flow.Flow

/**
 * The boundary that keeps Samples on the device (GLOSSARY: Sample; kept 90
 * days, then folded). The Room implementation is a later ticket's.
 */
interface Store {
    suspend fun add(sample: Sample)

    /** The kept samples of the recent range, oldest first. */
    fun history(): Flow<List<Sample>>
}
