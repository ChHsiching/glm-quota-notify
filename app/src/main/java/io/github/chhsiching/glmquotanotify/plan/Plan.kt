package io.github.chhsiching.glmquotanotify.plan

import io.github.chhsiching.glmquotanotify.reset.ResetKind
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private const val MINUTE = 60_000.0
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR
private const val EPS = 1.0
private const val TOLERANCE = 0.02
private const val RUN_MARGIN = 2 * HOUR
private const val WAIT_MARGIN = 15 * MINUTE
private const val MIN_SAVING = 30 * MINUTE
private const val EXPIRY_LEAD = 15 * MINUTE
private const val PHASE = 5 * HOUR
private const val PHASE_STEP = 30 * MINUTE

/** Prices are injectable so the flat-price formula can be checked independently. */
interface PlanPrices {
    fun price(at: Double): Double
    fun nextBoundary(at: Double): Double
}

object WeekdayPrices : PlanPrices {
    private val zone = ZoneOffset.ofHours(8)
    override fun price(at: Double): Double {
        val local = Instant.ofEpochMilli(at.toLong()).atZone(zone)
        return if (local.dayOfWeek.value <= 5 && local.hour in 14..17) 1.0 else 0.5
    }
    override fun nextBoundary(at: Double): Double {
        val local = Instant.ofEpochMilli(at.toLong()).atZone(zone)
        for (offset in 0L..8L) {
            val day = local.toLocalDate().plusDays(offset)
            if (day.dayOfWeek.value > 5) continue
            for (hour in listOf(14, 18)) {
                val boundary = day.atTime(hour, 0).toInstant(zone).toEpochMilli().toDouble()
                if (boundary > at) return boundary
            }
        }
        return Double.POSITIVE_INFINITY
    }
}

data class PlanReset(val kind: ResetKind, val expiresAt: Double, val recordId: String)

/** Times are epoch milliseconds; fractional milliseconds preserve exact exhaustion events. */
data class PlanScene(
    val now: Double,
    val windowCapacity: Double,
    val weeklyCapacity: Double,
    val windowRemaining: Double,
    val weeklyRemaining: Double,
    val windowRefresh: Double?,
    val weeklyRefresh: Double,
    val pace: Double,
    val working: Boolean,
    val fresh: Boolean,
    val confirming: Boolean,
    val resets: List<PlanReset>,
    val prices: PlanPrices = WeekdayPrices,
    /** Null means no scoped model mix is available for a token conversion. */
    val tokensPerUnit: Double? = null,
)

enum class PlanAction { USE_NOW, USE_LATER, KEEP, NONE }
enum class PlanTrigger { NOW, AT_EXHAUSTION, AFTER_REFRESH_THEN_EXHAUSTION, AT_TIME, BEFORE_EXPIRY }
enum class PlanReason {
    BLOCKED, AT_EXHAUSTION, REFRESH_SOON, WAIT_SHORT, PRICE_AHEAD, EXPIRING,
    NOTHING_TO_GAIN, NOT_WORKING, WEEK_LIMITED, BUYS_NOTHING, NO_RESET,
    DATA_STALE, OUTCOME_UNKNOWN, BLOCK_END_UNKNOWN, RESET_LIST_UNTRUSTED, DATA_INCOMPLETE, BURN_RATE_UNKNOWN,
}
enum class SpendMethod { NEVER, BLOCK, BOUNDARY, EXPIRY, NOW, FORCE }

/** Identity remains stable while the same spend moves by at most five minutes. */
data class PlanKey(val kind: ResetKind, val spendAt: Double?, val count: Int) {
    fun matches(other: PlanKey?): Boolean = other != null && kind == other.kind && count == other.count &&
        if (spendAt == null || other.spendAt == null) spendAt == other.spendAt
        else abs(spendAt - other.spendAt) <= 5 * MINUTE
}

data class PlanSegment(
    val from: Double, val to: Double, val standardUnits: Double, val credits: Double,
    val windowBefore: Double, val windowAfter: Double, val weeklyBefore: Double, val weeklyAfter: Double,
)
data class PlanWait(val from: Double, val to: Double)
data class FirstSpend(
    val method: SpendMethod, val block: Int, val refreshes: Int,
    val wait: Double?, val gain: Double, val blocked: Boolean, val recordId: String,
)

data class PlanWay(
    val kind: ResetKind,
    val method: SpendMethod,
    val index: Int?,
    val maximumSpends: Int,
    val spent: Int,
    val usedAt: Double?,
    val lost: Double,
    val idle: Double,
    val availableAt: Double?,
    val firstBlock: Double?,
    val firstSpend: FirstSpend?,
    val blocks: Int,
    val segments: List<PlanSegment>,
    val waits: List<PlanWait>,
    val stuck: Boolean,
    val firstWait: Double,
    val waitAtFirstBlock: Double,
    val firstRun: Double,
    val unbrokenUntil: Double?,
    /** Phase-averaged standard-price units, the ranking's token proxy. */
    val units: Double,
    val periodUnits: Double,
    val earliness: Double,
    var tier: Int = 1,
    var justified: Boolean = false,
    var demoted: Boolean = false,
    var keepOut: Boolean = false,
) {
    val key: PlanKey get() = PlanKey(kind, usedAt, spent)
}

data class PlanFigures(
    val availableAt: Double?, val unbrokenUntil: Double?, val tokens: Double?,
    val periodTokens: Double?, val idle: Double, val lost: Double, val spent: Int,
    val firstRun: Double, val keptTokens: Double?,
)

data class ResetPlan(
    val kind: ResetKind? = null,
    val action: PlanAction = PlanAction.NONE,
    val trigger: PlanTrigger? = null,
    val at: Double? = null,
    val reason: PlanReason,
    val key: PlanKey? = null,
    val figures: PlanFigures? = null,
    val alternative: PlanFigures? = null,
    val winner: PlanWay? = null,
    val ways: List<PlanWay> = emptyList(),
    val rankings: Map<ResetKind, List<PlanWay>> = emptyMap(),
    /** A simulated comparison for the chart; it never participates in ranking or execution. */
    val chartAlternative: PlanWay? = null,
)

interface Plan {
    fun planFor(scene: PlanScene, previous: PlanKey? = null): ResetPlan
}

private data class Candidate(
    val method: SpendMethod, val index: Int = 0, val maximum: Int = 0,
    val at: Double = Double.POSITIVE_INFINITY, val firstBlock: Double? = null,
    val forceFirst: Boolean = false,
)

/** Pure reference walk: no endpoint, persistence or side effects. */
class ResetPlanner : Plan {
    private fun life(amount: Double, scene: PlanScene, from: Double, cap: Double): Double {
        var left = amount
        var t = from
        repeat(16) {
            if (left <= 0) return cap
            val boundary = min(scene.prices.nextBoundary(t), t + cap)
            val d = if (scene.pace > 0) left / (scene.pace * scene.prices.price(t)) * HOUR else Double.POSITIVE_INFINITY
            if (t + d < boundary) return min(cap, d + t - from)
            left -= scene.pace * scene.prices.price(t) * max(0.0, boundary - t) / HOUR
            t = boundary
            if (t - from >= cap) return cap
        }
        return cap
    }

    private fun simulate(s: PlanScene, kind: ResetKind, c: Candidate): PlanWay {
        val horizon = if (kind == ResetKind.WEEK) max(MINUTE, s.weeklyRefresh - s.now) else 24 * HOUR
        val end = s.now + horizon + if (kind == ResetKind.FIVE_HOUR) PHASE else 0.0
        val resets = s.resets.filter { it.kind == kind }.sortedBy { it.expiresAt }
        var resetIndex = 0
        var window = s.windowRemaining
        var weekly = s.weeklyRemaining
        var windowRefresh = s.windowRefresh
        var weeklyRefresh = s.weeklyRefresh
        var t = s.now
        var inBlock = false
        var spent = 0
        var usedAt: Double? = null
        var lost = 0.0
        var idle = 0.0
        var availableAt: Double? = null
        var firstBlock: Double? = null
        var firstSpend: FirstSpend? = null
        var blocks = 0
        var refreshes = 0
        val segments = mutableListOf<PlanSegment>()
        val waits = mutableListOf<PlanWait>()
        var stuck = false
        for (guard in 0 until 900) {
            if (t >= end) break
            if (windowRefresh != null && t >= windowRefresh) {
                window = min(s.windowCapacity, weekly)
                windowRefresh = t + 5 * HOUR
                if (kind == ResetKind.FIVE_HOUR) refreshes++
            }
            if (t >= weeklyRefresh) {
                weekly = s.weeklyCapacity
                weeklyRefresh = t + 7 * DAY
                if (kind == ResetKind.WEEK) refreshes++
            }
            while (resetIndex < resets.size && t >= resets[resetIndex].expiresAt) resetIndex++
            val reset = resets.getOrNull(resetIndex)
            val blocked = !(window > 0 && weekly > 0)
            val until = if (blocked) max(if (weekly > 0) t else weeklyRefresh,
                if (window > 0 || windowRefresh == null) t else windowRefresh) else null
            val tau = until?.minus(t)
            if (blocked && !inBlock) {
                inBlock = true
                blocks++
                if (firstBlock == null) firstBlock = t
            }
            if (!blocked) inBlock = false
            val gain = if (kind == ResetKind.WEEK) (s.weeklyCapacity - weekly) + (s.windowCapacity - window)
                else min(s.windowCapacity, weekly) - window
            var how: SpendMethod? = null
            if (reset != null && gain > 0 && t < reset.expiresAt) {
                if (spent == 0 && c.method == SpendMethod.EXPIRY && t >= reset.expiresAt - EXPIRY_LEAD) how = SpendMethod.EXPIRY
                else if (spent == 0 && c.method == SpendMethod.NOW && t <= s.now + EPS) how = SpendMethod.NOW
                else if (blocked && spent < c.maximum && (spent > 0 ||
                        (c.method == SpendMethod.BLOCK && c.index == blocks - 1) ||
                        (c.method == SpendMethod.BOUNDARY && abs(t - c.at) <= EPS))) {
                    if (spent == 0 && c.forceFirst) how = SpendMethod.FORCE
                    else if (tau!! + EPS >= MIN_SAVING && (kind == ResetKind.WEEK ||
                            tau + EPS >= 5 * HOUR - life(min(s.windowCapacity, weekly), s, t, 5 * HOUR))) {
                        how = if (c.method == SpendMethod.BOUNDARY) SpendMethod.BOUNDARY else SpendMethod.BLOCK
                    }
                }
            }
            if (how != null && reset != null) {
                lost += max(0.0, min(window, weekly))
                if (kind == ResetKind.WEEK) { weekly = s.weeklyCapacity; weeklyRefresh = t + 7 * DAY }
                window = min(s.windowCapacity, weekly)
                windowRefresh = t + 5 * HOUR
                resetIndex++
                spent++
                if (usedAt == null) {
                    usedAt = t
                    firstSpend = FirstSpend(how, blocks - 1, refreshes, tau, gain, blocked, reset.recordId)
                }
                continue
            }
            val expiryEvent = if (spent == 0 && c.method == SpendMethod.EXPIRY && reset != null)
                reset.expiresAt - EXPIRY_LEAD else Double.POSITIVE_INFINITY
            val next: Double
            if (blocked) {
                next = minOf(until!!, end, reset?.expiresAt ?: Double.POSITIVE_INFINITY,
                    if (spent == 0 && c.method == SpendMethod.BOUNDARY) c.at else Double.POSITIVE_INFINITY, expiryEvent)
                if (next > t) waits += PlanWait(t, next)
                idle += max(0.0, next - t)
            } else {
                if (availableAt == null) availableAt = t
                if (windowRefresh == null) windowRefresh = t + 5 * HOUR
                val nextEvent = minOf(windowRefresh, weeklyRefresh, s.prices.nextBoundary(t), end, expiryEvent)
                val rate = s.pace * s.prices.price(t)
                val available = min(window, weekly)
                val runOut = if (rate > 0) t + available / rate * HOUR else Double.POSITIVE_INFINITY
                next = min(runOut, nextEvent)
                val credits = if (next >= runOut) available else rate * max(0.0, next - t) / HOUR
                val windowBefore = window
                val weeklyBefore = weekly
                window -= credits
                weekly -= credits
                segments += PlanSegment(t, next, credits / s.prices.price(t), credits,
                    windowBefore, window, weeklyBefore, weekly)
            }
            if (next <= t) { stuck = true; break }
            t = next
        }
        val firstWait = if (!(s.windowRemaining > 0 && s.weeklyRemaining > 0))
            (availableAt ?: end) - s.now else 0.0
        val b1 = if (c.method == SpendMethod.NEVER) firstBlock else c.firstBlock
        val waitAt = b1?.let { b -> waits.firstOrNull { it.from <= b && b < it.to } }
        val runs = mutableListOf<PlanWait>()
        var current = availableAt
        for (wait in waits) {
            if (current != null && wait.from > current) runs += PlanWait(current, wait.from)
            current = wait.to
        }
        if (current != null && end > current) runs += PlanWait(current, end)
        val run = if (waitAt != null) runs.firstOrNull { it.from == waitAt.to }
            else if (b1 == null) runs.firstOrNull() else runs.firstOrNull { it.from <= b1 && b1 < it.to }
        fun unitsAt(time: Double) = segments.sumOf { segment ->
            segment.standardUnits * max(0.0, min(1.0, (time - segment.from) / (segment.to - segment.from).let { if (it == 0.0) 1.0 else it }))
        }
        val average = (-5..5).sumOf { unitsAt(s.now + horizon + it * PHASE_STEP) } / 11
        return PlanWay(kind, c.method, c.index.takeIf { c.method == SpendMethod.BLOCK }, c.maximum,
            spent, usedAt, lost, idle, availableAt, firstBlock, firstSpend, blocks, segments, waits, stuck,
            firstWait, waitAt?.let { it.to - it.from } ?: 0.0, run?.let { it.to - it.from } ?: 0.0,
            run?.to, average, unitsAt(s.now + horizon),
            segments.sumOf { it.credits * (end - (it.from + it.to) / 2) })
    }

    private fun ways(s: PlanScene, kind: ResetKind): List<PlanWay> {
        val have = s.resets.filter { it.kind == kind }
        val count = min(have.size, 3)
        val never = simulate(s, kind, Candidate(SpendMethod.NEVER))
        val result = mutableListOf(never)
        if (s.working) for (index in 0 until min(never.blocks, 12)) for (maximum in 1..count) {
            result += simulate(s, kind, Candidate(SpendMethod.BLOCK, index, maximum, firstBlock = never.firstBlock))
        }
        if (count == 0) return result
        val expiry = have.minOf { it.expiresAt }
        val horizon = if (kind == ResetKind.WEEK) max(MINUTE, s.weeklyRefresh - s.now) else 24 * HOUR
        val runOut = life(min(s.windowRemaining, s.weeklyRemaining), s, s.now,
            min(5 * HOUR, (s.windowRefresh ?: (s.now + 5 * HOUR)) - s.now))
        if (expiry - s.now <= runOut + EXPIRY_LEAD)
            result += simulate(s, kind, Candidate(SpendMethod.NOW, maximum = count, firstBlock = never.firstBlock))
        if (expiry - s.now < horizon)
            result += simulate(s, kind, Candidate(SpendMethod.EXPIRY, maximum = count, firstBlock = never.firstBlock))
        if (s.working && !(s.windowRemaining > 0 && s.weeklyRemaining > 0)) {
            val at = s.prices.nextBoundary(s.now)
            val until = max(if (s.weeklyRemaining > 0) s.now else s.weeklyRefresh,
                if (s.windowRemaining > 0 || s.windowRefresh == null) s.now else s.windowRefresh)
            if (at - s.now <= 4 * HOUR && at < expiry && until >= at)
                result += simulate(s, kind, Candidate(SpendMethod.BOUNDARY, maximum = count, at = at, firstBlock = never.firstBlock))
        }
        return result.filter { it === never || it.spent > 0 }
    }

    private fun compare(a: List<Double>, b: List<Double>): Int {
        for (i in a.indices) if (a[i] != b[i]) return if (a[i] < b[i]) -1 else 1
        return 0
    }

    private fun rank(ways: List<PlanWay>): List<PlanWay> {
        val never = ways.first()
        val top = ways.maxOf { it.units }
        for (w in ways) {
            w.tier = if (w.units >= top * (1 - TOLERANCE)) 0 else 1
            w.justified = w === never || w.units > never.units * (1 + TOLERANCE) || w.firstRun > never.firstRun + RUN_MARGIN
        }
        fun base(w: PlanWay) = listOf(w.tier.toDouble(), if (w.justified) 0.0 else 1.0, w.lost, -w.earliness, -w.firstRun)
        val noWait = ways.filter { it.waitAtFirstBlock == 0.0 }.minWithOrNull { a, b -> compare(base(a), base(b)) }
        for (w in ways) w.demoted = w.waitAtFirstBlock > 0 && noWait != null && !(w.firstRun > noWait.firstRun + WAIT_MARGIN)
        for (w in ways) w.keepOut = if (w.spent > 0) !w.justified else
            ways.any { it.spent > 0 && it.justified && !it.demoted && it.tier <= w.tier }
        fun key(w: PlanWay) = listOf(if (w.demoted) 1.0 else 0.0, w.tier.toDouble(), if (w.keepOut) 1.0 else 0.0,
            w.lost, -w.earliness, -(w.usedAt ?: Double.POSITIVE_INFINITY), -w.firstRun, w.availableAt ?: Double.POSITIVE_INFINITY)
        return ways.sortedWith { a, b -> compare(key(a), key(b)) }
    }

    private fun figures(w: PlanWay, never: PlanWay, s: PlanScene) = PlanFigures(
        w.availableAt, w.unbrokenUntil, s.tokensPerUnit?.let { w.units * it },
        s.tokensPerUnit?.let { w.periodUnits * it }, w.idle, w.lost, w.spent, w.firstRun,
        s.tokensPerUnit?.let { never.units * it },
    )

    override fun planFor(scene: PlanScene, previous: PlanKey?): ResetPlan {
        val s = scene
        if (!s.fresh) return ResetPlan(reason = PlanReason.DATA_STALE)
        if (s.confirming) return ResetPlan(reason = PlanReason.OUTCOME_UNKNOWN)
        val rankings = linkedMapOf<ResetKind, List<PlanWay>>()
        var unknownEnd = false
        s.resets.filter { it.expiresAt > s.now }.map { it.kind }.distinct().forEach { kind ->
            val all = ways(s, kind)
            unknownEnd = unknownEnd || all.first().stuck
            val viable = all.filterNot { it.stuck }
            if (viable.isNotEmpty()) rankings[kind] = rank(viable)
        }
        val weekLimited = s.weeklyRemaining < s.windowCapacity - s.windowRemaining
        val kind = when {
            weekLimited && rankings.containsKey(ResetKind.WEEK) -> ResetKind.WEEK
            rankings.containsKey(ResetKind.FIVE_HOUR) -> ResetKind.FIVE_HOUR
            rankings.containsKey(ResetKind.WEEK) -> ResetKind.WEEK
            else -> null
        }
        if (unknownEnd) return ResetPlan(reason = PlanReason.BLOCK_END_UNKNOWN, rankings = rankings)
        if (kind == null) return ResetPlan(reason = PlanReason.NO_RESET, rankings = rankings)
        val ranked = rankings.getValue(kind)
        val retained = ranked.firstOrNull { it.key.matches(previous) && !it.demoted && it.tier == 0 }
        val best = retained ?: ranked.first()
        val shownKey = if (retained != null) previous!! else best.key
        val never = ranked.first { it.method == SpendMethod.NEVER }
        val gain = if (kind == ResetKind.WEEK) (s.weeklyCapacity - s.weeklyRemaining) + (s.windowCapacity - s.windowRemaining)
            else min(s.windowCapacity, s.weeklyRemaining) - s.windowRemaining
        val forcedBlock = simulate(s, kind, Candidate(SpendMethod.BLOCK, 0, 1, firstBlock = never.firstBlock, forceFirst = true))
        val alternative = if (s.windowRemaining > 0 && s.weeklyRemaining > 0)
            simulate(s, kind, Candidate(SpendMethod.NOW, maximum = 1, firstBlock = never.firstBlock))
        else forcedBlock
        if (best.spent == 0) {
            val reason = when {
                gain <= 0 -> PlanReason.NOTHING_TO_GAIN
                !s.working -> PlanReason.NOT_WORKING
                kind == ResetKind.FIVE_HOUR && (weekLimited || forcedBlock.waitAtFirstBlock > 0) -> PlanReason.WEEK_LIMITED
                abs(forcedBlock.units - best.units) <= best.units * TOLERANCE -> PlanReason.BUYS_NOTHING
                else -> PlanReason.WAIT_SHORT
            }
            return ResetPlan(kind, PlanAction.KEEP, reason = reason, key = shownKey,
                figures = figures(best, never, s), alternative = figures(alternative, never, s), winner = best, ways = ranked,
                rankings = rankings, chartAlternative = alternative.takeIf { it.spent > 0 && !it.stuck })
        }
        val first = best.firstSpend!!
        val trigger = when {
            first.method == SpendMethod.EXPIRY || (first.method == SpendMethod.NOW && !first.blocked) -> PlanTrigger.BEFORE_EXPIRY
            first.method == SpendMethod.BOUNDARY -> PlanTrigger.AT_TIME
            first.block == 0 && first.blocked && first.refreshes == 0 && abs(best.usedAt!! - s.now) <= EPS -> PlanTrigger.NOW
            first.refreshes > 0 -> PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION
            else -> PlanTrigger.AT_EXHAUSTION
        }
        val action = if (trigger == PlanTrigger.NOW) PlanAction.USE_NOW else PlanAction.USE_LATER
        val reason = when {
            first.method == SpendMethod.EXPIRY || first.method == SpendMethod.NOW -> PlanReason.EXPIRING
            first.method == SpendMethod.BOUNDARY -> PlanReason.PRICE_AHEAD
            first.block == 0 -> if (trigger == PlanTrigger.NOW) PlanReason.BLOCKED else PlanReason.AT_EXHAUSTION
            first.refreshes > 0 -> PlanReason.REFRESH_SOON
            else -> PlanReason.WAIT_SHORT
        }
        return ResetPlan(kind, action, trigger, best.usedAt, reason, shownKey, figures(best, never, s),
            figures(alternative, never, s), best, ranked, rankings)
    }
}
