package io.github.chhsiching.glmquotanotify.api

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull
import java.time.Instant

/**
 * The payload decoding of api-shapes.md: envelopes, units, percentages, the
 * big customerId as text, the optional nextResetTime. Internal to the api
 * package; the interface's callers see the typed results only.
 */
internal object GlmJson {

    val json = Json { ignoreUnknownKeys = true }

    /** Reads the response body as the envelope object, or fails it as Malformed. */
    fun readEnvelope(body: String): JsonObject = try {
        json.parseToJsonElement(body).jsonObject
    } catch (e: IllegalArgumentException) {
        throw GlmPayloadException(e.message ?: "not a JSON object")
    }

    class GlmPayloadException(message: String) : Exception(message)

    /**
     * The envelope's data, or null when the envelope refused. The usage family
     * accepts code 0/200 with no success flag (the bigmodel backend's own
     * answer); the reset family demands code == 200 && success == true, and
     * the list call additionally demands a data object.
     */
    fun envelopeData(root: JsonObject, strictSuccess: Boolean, requireData: Boolean = false): JsonObject? {
        val code = (root["code"] as? JsonPrimitive)?.longOrNull
        val success = (root["success"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
        val refused = if (strictSuccess) {
            !(code == 200L && success == true)
        } else {
            success == false || !(code == null || code == 0L || code == 200L)
        }
        if (refused) return null
        val data = root["data"]
        // A use answer may carry data: null; only the list call demands an object.
        val empty = JsonObject(emptyMap())
        if (data == null || data is JsonNull) return if (requireData) null else empty
        return (data as? JsonObject) ?: if (requireData) null else empty
    }

    /** Why the envelope refused: the key sentence, or a Malformed with the message. */
    fun envelopeError(root: JsonObject): GlmError {
        val msg = (root["msg"] as? JsonPrimitive)?.content ?: ""
        val code = (root["code"] as? JsonPrimitive)?.longOrNull
        return if (code == 401L || msg.contains("令牌已过期或验证不正确")) {
            GlmError.KeyRefused(message = msg)
        } else {
            val success = (root["success"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
            val refused = success == false || (code != null && code in 400L..499L)
            GlmError.Malformed(message = msg.ifEmpty { "envelope refused" }, definiteRefusal = refused)
        }
    }

    private fun obj(e: JsonElement?): JsonObject? = e as? JsonObject
    private fun str(e: JsonElement?): String? = when (e) {
        is JsonPrimitive -> if (e.isString) e.content else null
        else -> null
    }

    /** Numbers as double; anything not a plain number is absent. */
    private fun num(e: JsonElement?): Double? = (e as? JsonPrimitive)?.doubleOrNull

    /** A count that may arrive as 41.5 or as an integer. */
    private fun integral(e: JsonElement?): Double? = num(e)

    private fun arr(e: JsonElement?): List<JsonElement> = (e as? JsonArray) ?: emptyList()

    private fun numbers(e: JsonElement?): List<Double> = arr(e).mapNotNull { num(it) }

    private fun strings(e: JsonElement?): List<String> = arr(e).map { str(it) ?: "" }

    // Preserve positions when an hourly series contains a missing value.
    private fun alignedNumbers(e: JsonElement?): List<Double?> = arr(e).map { num(it)?.takeIf { value -> value.isFinite() } }

    /** The raw text of a primitive, so the 17-digit customerId never meets a double. */
    private fun rawText(e: JsonElement?): String? = when (e) {
        is JsonPrimitive -> e.content
        else -> null
    }

    private fun instantMs(e: JsonElement?): Instant? = (e as? JsonPrimitive)?.longOrNull?.let(Instant::ofEpochMilli)

    fun allowances(data: JsonObject): Allowances {
        val rows = arr(data["limits"]).mapNotNull { it as? JsonObject }
        var fiveHour: Allowance? = null
        var weekly: Allowance? = null
        val others = mutableListOf<Allowance>()
        for (row in rows) {
            val allowance = Allowance(
                usage = integral(row["usage"]),
                remaining = integral(row["remaining"]),
                used = integral(row["currentValue"]),
                percentageUsed = integral(row["percentage"]),
                resetTime = instantMs(row["nextResetTime"]),
            )
            when ((row["unit"] as? JsonPrimitive)?.longOrNull) {
                3L -> fiveHour = allowance
                6L -> weekly = allowance
                else -> others.add(allowance)
            }
        }
        return Allowances(
            tier = PlanTier.from(str(data["level"])),
            fiveHour = fiveHour,
            weekly = weekly,
            others = others,
        )
    }

    private fun summaryValue(e: JsonElement?): SummaryValue? = obj(e)?.let {
        SummaryValue(value = num(it["value"]), trend = num(it["trend"]))
    }

    fun usageDetail(data: JsonObject): UsageDetail {
        val modelUsage = obj(data["modelUsage"])
        val usage = modelUsage ?: obj(data["mcpUsage"])
        val summary = obj(data["summary"])?.let {
            UsageSummary(
                cacheHitRate = summaryValue(it["cacheHitRate"]),
                totalCredits = summaryValue(it["totalCredits"]),
                averageDailyCredits = summaryValue(it["averageDailyCredits"]),
            )
        }
        val axis = usage?.let { timeAxis(it) } ?: emptyList()
        val perModel = usage?.let { u ->
            arr(u["modelDataList"]).mapNotNull { entry -> modelEntry(entry as? JsonObject, if (modelUsage != null) axis else null) }
                .filterNot { modelUsage != null && isBillingBucket(it) }
        } ?: emptyList()
        return UsageDetail(
            summary = summary,
            xTime = axis,
            perModel = perModel,
        )
    }

    private val billingBucketCodes = setOf(
        "cached_input", "cachedInput", "cache_input", "cacheInput",
        "uncached_input", "uncachedInput", "output", "output_tokens", "outputTokens",
    )

    private fun isBillingBucket(entry: ModelUsageEntry): Boolean =
        entry.modelCode?.trim() in billingBucketCodes || entry.modelName?.trim() in setOf("缓存", "未缓存", "输出")

    /** The time axis: `xTime` or `x_time`, both spellings are in the wild. */
    private fun timeAxis(o: JsonObject): List<String> = strings(o["xTime"]).ifEmpty { strings(o["x_time"]) }

    private fun modelEntry(entry: JsonObject?, axis: List<String>? = null): ModelUsageEntry? {
        if (entry == null) return null
        val series = entry.entries
            .map { (key, value) -> key to alignedNumbers(value) }
            .toMap()
            .filterValues { it.isNotEmpty() }.toMutableMap()
        if (axis != null && series["totalTokensUsage"] == null) {
            (series["tokensUsage"] ?: combineSeries(series, listOf("cachedInputTokensUsage", "uncachedInputTokensUsage", "outputTokensUsage")))
                ?.let { series["totalTokensUsage"] = it }
        }
        if (axis != null && series["totalCreditsUsage"] == null) {
            combineSeries(series, listOf("cachedInputCreditsUsage", "uncachedInputCreditsUsage", "outputCreditsUsage"))
                ?.let { series["totalCreditsUsage"] = it }
        }
        return ModelUsageEntry(
            modelCode = str(entry["modelCode"]),
            modelName = str(entry["modelName"]),
            totalTokens = integral(entry["totalTokens"]) ?: completeTotal(series["totalTokensUsage"], axis),
            totalCredits = integral(entry["totalCredits"]) ?: completeTotal(series["totalCreditsUsage"], axis),
            series = series,
        )
    }

    private fun combineSeries(series: Map<String, List<Double?>>, keys: List<String>): List<Double?>? {
        val parts = keys.map { series[it] ?: return null }
        return List(parts.maxOf { it.size }) { index ->
            val values = parts.map { it.getOrNull(index) }
            if (values.any { it == null || !it.isFinite() || it < 0 }) null
            else values.filterNotNull().sum().takeIf { it.isFinite() }
        }
    }

    private fun completeTotal(values: List<Double?>?, axis: List<String>?): Double? {
        if (axis.isNullOrEmpty() || axis.any { it.isBlank() } || axis.distinct().size != axis.size) return null
        if (values == null || values.size != axis.size || values.any { it == null || !it.isFinite() || it < 0 }) return null
        return values.filterNotNull().sum().takeIf { it.isFinite() }
    }

    fun activity(data: JsonObject): ActivityReport {
        val summary = obj(data["summary"])?.let {
            ActivitySummary(
                totalTokens = integral(it["totalTokens"]),
                peakDailyTokens = integral(it["peakDailyTokens"]),
                peakDailyTokensDate = str(it["peakDailyTokensDate"]),
                totalUsageDurationMs = integral(it["totalUsageDurationMs"]),
                currentStreakDays = integral(it["currentStreakDays"]),
                longestStreakDays = integral(it["longestStreakDays"]),
            )
        }
        val series = arr(data["series"]).mapNotNull { day ->
            (day as? JsonObject)?.let {
                ActivityDay(
                    date = str(it["date"]) ?: "",
                    totalTokens = integral(it["totalTokens"]),
                    modelCallCount = integral(it["modelCallCount"]),
                    mcpCalls = integral(it["mcpCalls"]),
                )
            }
        }
        return ActivityReport(summary = summary, series = series)
    }

    fun modelUsage(data: JsonObject): ModelUsageReport {
        val totalUsage = obj(data["totalUsage"])
        return ModelUsageReport(
            xTime = timeAxis(data),
            granularity = str(data["granularity"]),
            modelCallCount = numbers(data["modelCallCount"]),
            tokensUsage = numbers(data["tokensUsage"]),
            totalModelCallCount = totalUsage?.let { integral(it["totalModelCallCount"]) },
            totalTokensUsage = totalUsage?.let { integral(it["totalTokensUsage"]) },
            modelSummary = arr(totalUsage?.get("modelSummaryList")).mapNotNull { it as? JsonObject },
            modelTotals = arr(data["modelDataList"]).mapNotNull { modelEntry(it as? JsonObject) },
        )
    }

    fun resetList(data: JsonObject): ResetList = ResetList(
        customerId = rawText(data["customerId"]),
        lastFiveHourResetTime = str(data["lastFiveHourResetTime"]),
        lastWeekResetTime = str(data["lastWeekResetTime"]),
        fiveHourResets = resetRecords(data["fiveHourResets"]),
        weekResets = resetRecords(data["weekResets"]),
    )

    private fun resetRecords(e: JsonElement?): List<ResetRecord> = arr(e).mapNotNull { row ->
        (row as? JsonObject)?.let {
            ResetRecord(
                recordId = (it["recordId"] as? JsonPrimitive)?.longOrNull ?: 0L,
                grantType = str(it["grantType"]) ?: "",
                expireTime = str(it["expireTime"]) ?: "",
                available = (it["available"] as? JsonPrimitive)?.content?.toBooleanStrictOrNull() ?: false,
            )
        }
    }

    /** The use request's exact body, the field order the consoles send. */
    fun useRequestBody(request: ResetUseRequest): String = json.encodeToString(
        JsonObject.serializer(),
        JsonObject(
            linkedMapOf(
                "targetType" to JsonPrimitive(request.targetType),
                "resetType" to JsonPrimitive(request.resetType),
                "recordId" to JsonPrimitive(request.recordId),
                "requestId" to JsonPrimitive(request.requestId),
                "grantType" to JsonPrimitive(request.grantType),
            ),
        ),
    )
}
