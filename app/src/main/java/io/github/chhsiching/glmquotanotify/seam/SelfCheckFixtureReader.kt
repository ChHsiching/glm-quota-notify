package io.github.chhsiching.glmquotanotify.seam

import android.content.res.AssetManager
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.ResidentRun
import io.github.chhsiching.glmquotanotify.service.ResidentStart
import io.github.chhsiching.glmquotanotify.service.ResidentStartReason
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/** Fake-only observations shared by the JVM tests and the on-device runner. */
class SelfCheckFixture internal constructor(
    private val name: String,
    private val intervalSeconds: Long,
    private val slots: Int,
    private val missedAges: List<IntRange>,
    private val starts: List<Pair<Long, ResidentStartReason>>,
    private val lastFailureAgoSeconds: Long?,
) {
    suspend fun seed(store: Store, account: Account, now: Instant) {
        val interval = Duration.ofSeconds(intervalSeconds)
        for (age in slots - 1 downTo 0) {
            val due = now.minusSeconds(age.toLong() * intervalSeconds)
            val missed = missedAges.any { age in it }
            val run = ResidentRun(
                id = "fixture-$name-$age", accountId = accountId(account),
                scheduledAt = due.minus(interval), dueAt = due, interval = interval,
                attemptedAt = due.takeUnless { missed }, completedAt = due.takeUnless { missed },
                successful = if (missed) null else true,
            )
            store.saveResidentRun(run)
            if (!missed) store.recordResidentPoll(account, due, interval)
        }
        starts.forEach { (ago, reason) -> store.recordResidentStart(ResidentStart(now.minusSeconds(ago), reason)) }
        lastFailureAgoSeconds?.let { ago ->
            store.add(account, Sample(now.minusSeconds(ago), null, null, error = GlmError.Network("fixture offline")))
        }
    }
}

object SelfCheckFixtureReader {
    fun readResource(name: String): SelfCheckFixture {
        val source = SelfCheckFixtureReader::class.java.getResourceAsStream("/self-check.json")
            ?.bufferedReader()?.use { it.readText() } ?: error("missing Self-check fixtures")
        return parse(source, name)
    }

    fun readAsset(assets: AssetManager, name: String): SelfCheckFixture =
        parse(assets.open("self-check.json").bufferedReader().use { it.readText() }, name)

    private fun parse(source: String, name: String): SelfCheckFixture {
        val value = Json.parseToJsonElement(source).jsonObject.getValue(name).jsonObject
        val interval = value.getValue("intervalSeconds").jsonPrimitive.long
        val slots = value.getValue("slots").jsonPrimitive.int
        require(interval > 0 && slots in 1..10_000)
        val ranges = value.getValue("missedAges").jsonArray.map { entry ->
            val pair = entry.jsonArray
            pair[0].jsonPrimitive.int..pair[1].jsonPrimitive.int
        }
        val starts = value.getValue("starts").jsonArray.map { entry ->
            val event = entry.jsonObject
            event.getValue("agoSeconds").jsonPrimitive.long to
                ResidentStartReason.valueOf(event.getValue("reason").jsonPrimitive.content)
        }
        val failure = value["lastFailureAgoSeconds"]?.jsonPrimitive?.long
        return SelfCheckFixture(name, interval, slots, ranges, starts, failure)
    }
}