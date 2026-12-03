package io.github.chhsiching.glmquotanotify.seam

/**
 * The seven calls of [io.github.chhsiching.glmquotanotify.api.GlmApi], named
 * for the scenario files: the five usage calls and the two reset calls.
 */
enum class GlmCall(val jsonKey: String, val path: String, val method: String) {
    ALLOWANCES("allowances", "/api/monitor/usage/quota/limit", "GET"),
    USAGE_DETAIL_TODAY("usageDetailToday", "/api/monitor/credit-usage/usage-detail", "GET"),
    USAGE_DETAIL_DAYS("usageDetailDays", "/api/monitor/credit-usage/usage-detail", "GET"),
    ACTIVITY("activity", "/api/monitor/credit-usage/activity", "GET"),
    MODEL_USAGE("modelUsage", "/api/monitor/usage/model-usage", "GET"),
    RESETS("resets", "/api/biz/customer-package-reset/list", "GET"),
    RESET_USE("resetUse", "/api/biz/customer-package-reset/use", "POST");

    companion object {
        fun fromJsonKey(key: String): GlmCall? = entries.firstOrNull { it.jsonKey == key }
    }
}
