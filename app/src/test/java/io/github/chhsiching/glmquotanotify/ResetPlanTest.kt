package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.plan.*
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import java.time.Instant
import java.util.Random
import org.junit.Test

class ResetPlanTest {
    private val planner = ResetPlanner()
    private val minute = 60_000.0
    private val hour = 60 * minute
    private val day = 24 * hour
    private fun time(iso: String) = Instant.parse(iso).toEpochMilli().toDouble()
    private val now = time("2026-11-26T08:20:07Z")
    private val expiry = time("2026-12-22T15:59:00Z")
    private fun reset(kind: ResetKind = ResetKind.FIVE_HOUR, at: Double = expiry, id: String = "r") = PlanReset(kind, at, id)
    private fun scene() = PlanScene(now, 12000.0, 60000.0, 0.0, 52000.0,
        time("2026-11-26T09:20:00Z"), time("2026-11-30T13:35:00Z"), 5000.0, true, true, false, listOf(reset()), tokensPerUnit = 4000.0)
    private val flat = object : PlanPrices {
        override fun price(at: Double) = 1.0
        override fun nextBoundary(at: Double) = Double.POSITIVE_INFINITY
    }

    private data class Golden(
        val scene: PlanScene, val action: PlanAction, val trigger: PlanTrigger?, val reason: PlanReason,
        val at: Double?, val available: Double?, val unbroken: Double?, val units: Double?, val spent: Int,
        val kind: ResetKind? = ResetKind.FIVE_HOUR,
    )

    @Test
    fun `the fifteen fixed scenes return their action trigger and three figures`() {
        val s = scene()
        val w = ResetKind.WEEK
        val goldens = listOf(
            Golden(s, PlanAction.USE_LATER, PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION, PlanReason.REFRESH_SOON, 1795699680000.0, 1795684800000.0, 1795716960000.0, 100409.97474747476, 1),
            Golden(s.copy(pace=2000.0), PlanAction.USE_NOW, PlanTrigger.NOW, PlanReason.BLOCKED, now, now, 1795785607000.0, 48000.0, 1),
            Golden(s.copy(windowRefresh=time("2026-11-26T12:20:00Z")), PlanAction.USE_LATER, PlanTrigger.AT_TIME, PlanReason.PRICE_AHEAD, 1795687200000.0, 1795687200000.0, 1795704480000.0, 99425.12626262628, 1),
            Golden(s.copy(windowRemaining=1080.0, weeklyRemaining=28200.0, windowRefresh=time("2026-11-26T09:42:00Z"), pace=1800.0), PlanAction.USE_LATER, PlanTrigger.AT_EXHAUSTION, PlanReason.AT_EXHAUSTION, 1795683367000.0, now, 1795773614000.0, 43009.72727272727, 1),
            Golden(s.copy(windowRemaining=7440.0, weeklyRemaining=28200.0, windowRefresh=time("2026-11-26T09:42:00Z"), pace=2750.0), PlanAction.KEEP, null, PlanReason.WEEK_LIMITED, null, now, null, 51822.01388888888, 0),
            Golden(s.copy(weeklyRemaining=7200.0, windowRefresh=time("2026-11-26T08:48:00Z"), pace=3400.0), PlanAction.KEEP, null, PlanReason.WEEK_LIMITED, null, 1795682880000.0, 1795693807058.8235, 10320.0, 0),
            Golden(s.copy(windowRemaining=7440.0, weeklyRemaining=3600.0, windowRefresh=time("2026-11-26T09:42:00Z"), weeklyRefresh=time("2026-11-27T13:35:00Z"), pace=2750.0, resets=listOf(reset(w))), PlanAction.USE_LATER, PlanTrigger.AT_EXHAUSTION, PlanReason.AT_EXHAUSTION, 1795685919727.2727, now, 1795774937909.0908, 77807.15277779473, 1, w),
            Golden(s.copy(windowRemaining=4560.0, weeklyRemaining=0.0, windowRefresh=time("2026-11-26T09:42:00Z"), pace=3400.0, resets=listOf(reset(w))), PlanAction.USE_NOW, PlanTrigger.NOW, PlanReason.BLOCKED, now, now, 1795768909382.353, 102909.91666666664, 1, w),
            Golden(s.copy(windowRemaining=1080.0, weeklyRemaining=28200.0, windowRefresh=time("2026-11-26T09:42:00Z"), pace=1800.0, resets=listOf(reset(at=time("2026-11-26T08:40:00Z")))), PlanAction.USE_LATER, PlanTrigger.BEFORE_EXPIRY, PlanReason.EXPIRING, 1795681500000.0, now, 1795773614000.0, 43009.72727272727, 1),
            Golden(s.copy(pace=6000.0, resets=listOf(reset(id="r1"), reset(id="r2"))), PlanAction.USE_LATER, PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION, PlanReason.REFRESH_SOON, 1795696800000.0, 1795684800000.0, 1795725600000.0, 100000.0, 2),
            Golden(s.copy(resets=listOf(reset(),reset(w))), PlanAction.USE_LATER, PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION, PlanReason.REFRESH_SOON, 1795699680000.0, 1795684800000.0, 1795716960000.0, 100409.97474747476, 1),
            Golden(s.copy(now=time("2026-11-26T09:40:00Z"), windowRefresh=time("2026-11-26T10:00:00Z")), PlanAction.KEEP, null, PlanReason.BUYS_NOTHING, null, 1795687200000.0, 1795704480000.0, 100000.0, 0),
            Golden(s.copy(windowRemaining=12000.0, windowRefresh=null, pace=0.0, working=false), PlanAction.KEEP, null, PlanReason.NOTHING_TO_GAIN, null, now, 1795785607000.0, 0.0, 0),
            Golden(s.copy(confirming=true), PlanAction.NONE, null, PlanReason.OUTCOME_UNKNOWN, null, null, null, null, 0, null),
            Golden(s.copy(fresh=false), PlanAction.NONE, null, PlanReason.DATA_STALE, null, null, null, null, 0, null),
        )
        goldens.forEachIndexed { index, g ->
            val p = planner.planFor(g.scene)
            assertThat(p.action).isEqualTo(g.action)
            assertThat(p.trigger).isEqualTo(g.trigger)
            assertThat(p.reason).isEqualTo(g.reason)
            assertThat(p.kind).isEqualTo(g.kind)
            close(p.at, g.at, "S${index+1} spend")
            close(p.figures?.availableAt, g.available, "S${index+1} available")
            close(p.figures?.unbrokenUntil, g.unbroken, "S${index+1} unbroken")
            close(p.figures?.tokens, g.units?.times(4000), "S${index+1} tokens", 1.0)
            assertThat(p.figures?.spent ?: 0).isEqualTo(g.spent)
        }
        assertThat(planner.planFor(goldens[8].scene).figures!!.lost).isWithin(0.01).of(933.5)
        assertThat(planner.planFor(goldens[10].scene).rankings.keys).containsExactly(ResetKind.FIVE_HOUR, w)
    }

    private fun close(actual: Double?, expected: Double?, label: String, tolerance: Double = 2.0) {
        if (expected == null) assertThat(actual).isNull()
        else assertThat(actual!!).isWithin(tolerance).of(expected)
    }

    @Test
    fun `a scene without a scoped model mix leaves token figures unavailable`() {
        val unscoped = PlanScene(now, 12000.0, 60000.0, 0.0, 52000.0,
            time("2026-11-26T09:20:00Z"), time("2026-11-30T13:35:00Z"),
            5000.0, true, true, false, listOf(reset()))
        val result = planner.planFor(unscoped)
        assertThat(unscoped.tokensPerUnit).isNull()
        val figures = result.figures!!
        assertThat(figures.tokens).isNull()
        assertThat(figures.periodTokens).isNull()
        assertThat(figures.keptTokens).isNull()
        assertThat(result.winner!!.units).isGreaterThan(0.0)
    }

    @Test
    fun `the flat-price formula holds at its minute boundary`() {
        for (pace in listOf(3000.0, 5000.0, 8000.0, 9000.0, 15000.0)) {
            val boundary = 300.0 - 12000.0 / pace * 60.0
            for (tau in listOf(boundary.toInt() - 1, boundary.toInt(), boundary.toInt() + 1)) {
                val p = planner.planFor(scene().copy(pace=pace, weeklyRemaining=1e7, windowRefresh=now + tau * minute, prices=flat))
                assertThat(p.action).isEqualTo(if (tau < boundary) PlanAction.USE_LATER else PlanAction.USE_NOW)
                assertThat(p.trigger).isEqualTo(if (tau < boundary) PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION else PlanTrigger.NOW)
            }
        }
    }

    @Test
    fun `all three documented surfaces match the executable reference cell by cell`() {
        val taus = listOf(20,40,60,90,120,150,160,180,240,300)
        val paces = listOf(1000.0,2000.0,3000.0,5000.0,8000.0,12000.0)
        val expected = listOf(
            listOf("KNNNNNNNNN", "KNNNNNNNNN", "RRNNNNNNNN", "RRRRRRNNNN", "RRRRRRRRNN", "RRRRRRRRNN"),
            listOf("KNNNNNNNNN", "KNNNNNNNNN", "KNNNNNNNNN", "RRRRRNNNNN", "RRRRRRRRNN", "RRRRRRRRRN"),
            listOf("KNNNNNNNNN", "KNNNNNNNNN", "KNNNNNNNNN", "RRRKKPPPPP", "RRRRRRRRPP", "KKKRRRRRRP"),
        )
        for (surface in 0..2) for ((row, pace) in paces.withIndex()) for ((column, tau) in taus.withIndex()) {
            val s = scene().copy(pace=pace, weeklyRemaining=if (surface == 2) 52000.0 else 1e7,
                windowRefresh=now + tau * minute, prices=if (surface == 0) flat else WeekdayPrices)
            val plan = planner.planFor(s)
            val code = when {
                plan.action == PlanAction.USE_NOW -> 'N'
                plan.action == PlanAction.KEEP -> 'K'
                plan.trigger == PlanTrigger.AFTER_REFRESH_THEN_EXHAUSTION -> 'R'
                plan.trigger == PlanTrigger.AT_TIME -> 'P'
                plan.trigger == PlanTrigger.AT_EXHAUSTION -> 'A'
                plan.trigger == PlanTrigger.BEFORE_EXPIRY -> 'E'
                else -> '?'
            }
            assertThat(code).isEqualTo(expected[surface][row][column])
        }
    }

    @Test
    fun `edges preserve notices boundaries expiry and inactive owners`() {
        val s = scene()
        assertThat(planner.planFor(s.copy(windowRefresh=null)).reason).isEqualTo(PlanReason.BLOCK_END_UNKNOWN)
        assertThat(planner.planFor(s.copy(resets=listOf(reset(at=now-minute)))).reason).isEqualTo(PlanReason.NO_RESET)
        assertThat(planner.planFor(s.copy(pace=0.0)).action).isEqualTo(PlanAction.USE_NOW)
        assertThat(planner.planFor(s.copy(working=false)).reason).isEqualTo(PlanReason.NOT_WORKING)
        assertThat(planner.planFor(s.copy(working=false, resets=listOf(reset(at=now+40*minute)))).trigger).isEqualTo(PlanTrigger.BEFORE_EXPIRY)
        assertThat(WeekdayPrices.price(time("2026-11-26T05:59:59Z"))).isEqualTo(0.5)
        assertThat(WeekdayPrices.price(time("2026-11-26T06:00:00Z"))).isEqualTo(1.0)
        assertThat(WeekdayPrices.price(time("2026-11-26T10:00:00Z"))).isEqualTo(0.5)
        assertThat(WeekdayPrices.price(time("2026-11-28T08:00:00Z"))).isEqualTo(0.5)
        assertThat(planner.planFor(s.copy(windowRefresh=now)).action).isNotEqualTo(PlanAction.USE_NOW)
    }

    @Test
    fun `random scenes preserve the gain gate and hysteresis guarantees`() {
        val random = Random(7)
        repeat(4000) { index ->
            val t = now + (random.nextInt(7) - 3) * day + random.nextInt(24 * 60) * minute
            val s5 = listOf(0.0, 0.0, random.nextDouble()*12000, 12000.0)[random.nextInt(4)]
            val sw = listOf(0.0, random.nextDouble()*60000, 60000.0)[random.nextInt(3)]
            val resets = ResetKind.entries.flatMap { kind ->
                if (random.nextDouble() < .6) (1..(1+random.nextInt(2))).map { reset(kind, t+random.nextDouble()*20*day, "$kind-$it") } else emptyList()
            }
            val s = scene().copy(now=t, windowRemaining=s5, weeklyRemaining=sw,
                windowRefresh=if (s5 == 12000.0 && random.nextDouble() < .3) null else t+random.nextInt(300)*minute,
                weeklyRefresh=t+random.nextInt(7*24)*hour, pace=listOf(0.0,800.0,1800.0,3400.0,5000.0,9000.0,20000.0)[random.nextInt(7)],
                working=random.nextDouble()<.9, fresh=random.nextDouble()<.95, confirming=random.nextDouble()<.05, resets=resets)
            val p=planner.planFor(s)
            if (!s.fresh || s.confirming) assertThat(p.action).isEqualTo(PlanAction.NONE)
            if (p.action == PlanAction.USE_NOW) assertThat(s.windowRemaining > 0 && s.weeklyRemaining > 0).isFalse()
            if (!s.working && p.action == PlanAction.USE_NOW) assertThat(p.reason).isEqualTo(PlanReason.EXPIRING)
            if (p.action == PlanAction.USE_NOW || p.action == PlanAction.USE_LATER) {
                val best=p.winner!!; val first=best.firstSpend!!; val never=p.ways.first { it.method == SpendMethod.NEVER }
                assertThat(first.gain).isGreaterThan(0.0)
                if (first.method == SpendMethod.BLOCK || first.method == SpendMethod.BOUNDARY) {
                    assertThat(first.wait!! + 1).isAtLeast(30*minute)
                    assertThat(best.lost).isEqualTo(0.0)
                    assertThat(best.justified || never.demoted).isTrue()
                }
            }
            if (p.action != PlanAction.NONE) {
                val q=planner.planFor(s.copy(now=t+5*minute), p.key)
                if (q.key != p.key) {
                    val old=q.ways.firstOrNull { it.key.matches(p.key) }
                    assertThat(old == null || old.tier != 0 || old.demoted).isTrue()
                }
            }
        }
    }
    @Test
    fun `the alternative spends now even while credits remain`() {
        val s = scene().copy(windowRemaining=1080.0, weeklyRemaining=28200.0,
            windowRefresh=time("2026-11-26T09:42:00Z"), pace=1800.0)
        val alternative = planner.planFor(s).alternative!!
        assertThat(alternative.spent).isEqualTo(1)
        assertThat(alternative.lost).isWithin(0.01).of(1080.0)
        assertThat(alternative.availableAt).isEqualTo(now)
    }
    @Test
    fun `successive polls keep the shown way while it remains in the top tier`() {
        val s = scene().copy(windowRemaining=297.6268013007939, weeklyRemaining=53760.46959543601,
            windowRefresh=1795698669573.1836, weeklyRefresh=1796113207000.0,
            pace=8347.682878607884, resets=listOf(reset(at=1796545207000.0)))
        val first = planner.planFor(s)
        val next = s.copy(now=1795681507000.0, windowRemaining=0.0, weeklyRemaining=53462.84279413521)
        val unheld = planner.planFor(next)
        val held = planner.planFor(next, first.key)
        assertThat(unheld.key).isNotEqualTo(first.key)
        assertThat(held.key).isEqualTo(first.key)
        assertThat(held.winner!!.tier).isEqualTo(0)
        assertThat(held.winner!!.demoted).isFalse()
        val gone = planner.planFor(next.copy(resets=emptyList()), first.key)
        assertThat(gone.reason).isEqualTo(PlanReason.NO_RESET)
        assertThat(gone.key).isNull()
    }

    @Test
    fun `ranked ways retain both balances across work segments and refill jumps`() {
        val s = scene().copy(pace=6000.0, resets=listOf(reset(id="r1"), reset(id="r2")))
        val plan = planner.planFor(s)
        val segments = plan.winner!!.segments
        assertThat(segments).isNotEmpty()
        assertThat(segments.first().windowBefore).isEqualTo(12000.0)
        assertThat(segments.first().weeklyBefore).isEqualTo(52000.0)
        assertThat(segments.all { it.windowAfter <= it.windowBefore && it.weeklyAfter <= it.weeklyBefore }).isTrue()
        assertThat(segments.zipWithNext().any { (a,b) -> b.windowBefore > a.windowAfter }).isTrue()
    }

    @Test
    fun `hysteresis keeps the shown identity across a five minute bucket boundary`() {
        val s = scene().copy(windowRemaining=2826.8925212323666, weeklyRemaining=47022.39993028343,
            windowRefresh=1795695030102.9438, weeklyRefresh=1796026807000.0,
            pace=7112.563497386873, resets=listOf(reset(at=1796545207000.0)))
        val unheld = planner.planFor(s)
        val oldWay = unheld.ways.first { it.spent == 1 && it.tier == 0 && !it.demoted && it.usedAt != unheld.at }
        val shown = oldWay.key.copy(spendAt=oldWay.usedAt!! - 4 * minute)
        assertThat(Math.round(shown.spendAt!! / (5 * minute))).isNotEqualTo(Math.round(oldWay.usedAt!! / (5 * minute)))
        val held = planner.planFor(s, shown)
        assertThat(held.winner!!.usedAt).isEqualTo(oldWay.usedAt)
        assertThat(held.key).isEqualTo(shown)
        val beyond = shown.copy(spendAt=oldWay.usedAt!! - 5 * minute - 1)
        assertThat(planner.planFor(s, beyond).winner!!.usedAt).isEqualTo(unheld.at)
    }

}
