package io.github.chhsiching.glmquotanotify.plan

import io.github.chhsiching.glmquotanotify.poller.Sample
import java.time.Duration
import java.time.Instant

/**
 * The algorithm's answer on a Reset in hand (GLOSSARY: Reset Plan): use it
 * now, use it at a stated moment, or keep it, with the three figures and a
 * reason. The algorithm itself is a later ticket's.
 */
data class ResetPlan(
    val action: Action,
    /** when the plan spends the Reset (USE_AT) */
    val usableAt: Instant?,
    /** how long work can go on unbroken once it is spent */
    val runway: Duration?,
    /** the tokens of the period the Reset carries */
    val periodTokens: Long?,
    val reason: String,
) {
    enum class Action { USE_NOW, USE_AT, KEEP }
}

interface Plan {
    /** The plan for the current Sample, or null when no Reset applies. */
    fun planFor(sample: Sample): ResetPlan?
}
