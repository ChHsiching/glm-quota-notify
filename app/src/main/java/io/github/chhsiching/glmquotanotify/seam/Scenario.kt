package io.github.chhsiching.glmquotanotify.seam

import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * One scenario: a state of the prototype, replayed by the seam. The file
 * lives in `scenarios/` at the repository root and serves the JVM tests (as a
 * test resource) and the on-device runner of the debug build (as a debug
 * asset) through the source sets of `app/build.gradle.kts`, so one file
 * drives both.
 *
 * Shape: `id`, `now` (ISO 8601 with the +08:00 offset), `accounts[]` with
 * `name`, `plan` and the payloads per call (the literal response bodies of
 * the seven calls), and optional `events[]` with a time offset and change.
 * Allowance changes seed records history; a negative event with `windowRemaining`
 * and optional `weeklyRemaining` seeds an earlier forecast Sample for this account.
 */
data class Scenario(
    val id: String,
    val now: Instant,
    val account: ScenarioAccount,
    val events: List<ScenarioEvent> = emptyList(),
)

/**
 * One account of the scenario. An account is named by what its owner typed,
 * never by the plan's name (GLOSSARY). A graph runs one account, so the seam
 * answers from the account the reader picked (default: the first).
 */
data class ScenarioAccount(
    val name: String,
    /** the plan tier code the quota call answers (lite / pro / max) */
    val plan: String,
    val payloads: Map<GlmCall, JsonObject>,
    /** Optional answers for the same hours of the previous day. */
    val priorDayPayloads: Map<GlmCall, JsonObject> = emptyMap(),
    /** Optional answers for exact start and end times, per account. */
    val rangePayloads: Map<Pair<String, String>, Map<GlmCall, JsonObject>> = emptyMap(),
)

data class ScenarioEvent(
    /** seconds after the scenario's `now` */
    val offsetSeconds: Long,
    /** the change; a later ticket types it */
    val change: JsonObject,
)

object ScenarioReader {

    val json = Json { ignoreUnknownKeys = true }

    fun readResource(name: String, accountName: String? = null): Scenario {
        val text = ScenarioReader::class.java.getResourceAsStream("/$name.json")?.readBytes()?.decodeToString()
            ?: error("scenario resource not found: $name.json")
        return read(text, accountName)
    }

    /** The same scenario folder, packaged as the debug build's assets. */
    fun readAsset(assets: android.content.res.AssetManager, name: String, accountName: String? = null): Scenario {
        val text = assets.open("$name.json").bufferedReader().use { it.readText() }
        return read(text, accountName)
    }

    fun read(text: String, accountName: String? = null): Scenario {
        val root = json.parseToJsonElement(text) as? JsonObject ?: error("scenario is not a JSON object")
        val id = root.str("id") ?: error("scenario has no id")
        val nowText = root.str("now") ?: error("scenario has no now")
        val now = java.time.OffsetDateTime.parse(nowText).toInstant()
        val accounts = (root["accounts"] as? JsonArray ?: error("scenario has no accounts"))
            .mapNotNull { it as? JsonObject }
            .map { account ->
                val payloads = (account["payloads"] as? JsonObject ?: JsonObject(emptyMap()))
                    .entries
                    .mapNotNull { (key, value) ->
                        GlmCall.fromJsonKey(key)?.let { call -> call to (value as? JsonObject) }
                    }
                    .filter { (_, payload) -> payload != null }
                    .associate { (call, payload) -> call to payload!! }
                ScenarioAccount(
                    name = account.str("name") ?: "",
                    plan = account.str("plan") ?: "",
                    payloads = payloads,
                    priorDayPayloads = (account["priorDayPayloads"] as? JsonObject ?: JsonObject(emptyMap()))
                        .entries.mapNotNull { (key, value) ->
                            val call = GlmCall.fromJsonKey(key)
                            val payload = value as? JsonObject
                            if (call != null && payload != null) call to payload else null
                        }.toMap(),
                    rangePayloads = (account["rangePayloads"] as? JsonArray ?: JsonArray(emptyList()))
                        .mapNotNull { item ->
                            val range = item as? JsonObject ?: return@mapNotNull null
                            val start = range.str("startTime") ?: return@mapNotNull null
                            val end = range.str("endTime") ?: return@mapNotNull null
                            val values = (range["payloads"] as? JsonObject ?: JsonObject(emptyMap()))
                                .entries.mapNotNull { (key, value) ->
                                    val call = GlmCall.fromJsonKey(key)
                                    val payload = value as? JsonObject
                                    if (call != null && payload != null) call to payload else null
                                }.toMap()
                            (start to end) to values
                        }.toMap(),
                )
            }
        val account = accounts.firstOrNull { accountName == null || it.name == accountName }
            ?: error("scenario has no account named $accountName")
        val events = (root["events"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.map { event ->
                ScenarioEvent(
                    offsetSeconds = (event["at"] as? JsonPrimitive)?.content?.toLongOrNull() ?: 0L,
                    change = event["change"] as? JsonObject ?: JsonObject(emptyMap()),
                )
            }
            ?: emptyList()
        return Scenario(id = id, now = now, account = account, events = events)
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
}

/** Seed the same historical readings in the test and the debug runner. */
suspend fun Scenario.seedSamples(
    store: io.github.chhsiching.glmquotanotify.store.Store,
    account: io.github.chhsiching.glmquotanotify.store.Account,
) {
    events.forEach { event ->
        val payload = event.change["allowances"] as? JsonObject ?: return@forEach
        store.add(account, io.github.chhsiching.glmquotanotify.poller.Sample(
            now.plusSeconds(event.offsetSeconds),
            io.github.chhsiching.glmquotanotify.api.GlmJson.allowances(payload),
            null,
        ))
    }
}

/** Seed an unresolved fake Reset attempt for the same test and debug scenario. */
suspend fun Scenario.seedResetAttempt(
    store: io.github.chhsiching.glmquotanotify.store.Store,
    account: io.github.chhsiching.glmquotanotify.store.Account,
) {
    val kind = events.firstNotNullOfOrNull { event ->
        (event.change["resetInFlight"] as? JsonPrimitive)?.content
    } ?: return
    if (kind != "FIVE_HOUR" && kind != "WEEK") return
    val request = io.github.chhsiching.glmquotanotify.api.ResetUseRequest("PERSONAL", kind, 1L, "fixture-attempt", "GLOBAL")
    store.beginReset(account, io.github.chhsiching.glmquotanotify.reset.ResetAttempt(
        request, now, 1, 0.0, io.github.chhsiching.glmquotanotify.reset.ResetPhase.IN_FLIGHT,
    ))
}

/** Replay scripted historical Reset-list and Allowance observations through the fake API. */
suspend fun Scenario.seedResetObservations(
    graph: io.github.chhsiching.glmquotanotify.graph.GqnGraph,
    account: io.github.chhsiching.glmquotanotify.store.Account,
) {
    val clock = graph.clock as FixedClock
    val api = graph.apiFor(account.key) as FakeGlmApi
    val original = clock.now()
    try {
        events.sortedBy { it.offsetSeconds }.forEach { event ->
            val observation = event.change["resetObservation"] as? JsonObject ?: return@forEach
            val allowances = observation["allowances"] as? JsonObject ?: return@forEach
            val resets = observation["resets"] as? JsonObject ?: return@forEach
            clock.set(now.plusSeconds(event.offsetSeconds))
            api.script(GlmCall.ALLOWANCES, allowances.toString())
            api.script(GlmCall.RESETS, resets.toString())
            graph.poller.poll(account)
        }
    } finally {
        clock.set(original)
    }
}

/** Seed a completed automatic Reset for the same screenshot and test scenario. */
suspend fun Scenario.seedAutomaticCompletion(
    store: io.github.chhsiching.glmquotanotify.store.Store,
    account: io.github.chhsiching.glmquotanotify.store.Account,
) {
    val event = events.firstOrNull { (it.change["automaticReset"] as? JsonPrimitive)?.content in setOf("FIVE_HOUR", "WEEK") } ?: return
    val kind = io.github.chhsiching.glmquotanotify.reset.ResetKind.valueOf((event.change["automaticReset"] as JsonPrimitive).content)
    val at = now.plusSeconds(event.offsetSeconds)
    val request = io.github.chhsiching.glmquotanotify.api.ResetUseRequest("PERSONAL", kind.name, 1L, "fixture-auto-completion", "GLOBAL")
    val attempt = io.github.chhsiching.glmquotanotify.reset.ResetAttempt(
        request, at, 1, 0.0, io.github.chhsiching.glmquotanotify.reset.ResetPhase.ACCEPTED,
        acceptedAt = at, origin = io.github.chhsiching.glmquotanotify.reset.ResetOrigin.AUTOMATIC,
    )
    if (store.beginReset(account, attempt)) {
        store.completeReset(account, request.requestId,
            io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion(request.requestId, kind, at, toastPending = false))
        store.saveAutomaticResetEnabled(account, true)
    }
}
