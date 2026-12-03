package io.github.chhsiching.glmquotanotify.graph

import android.app.ActivityManager
import android.content.Context
import io.github.chhsiching.glmquotanotify.api.Allowance
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.GlmJson
import io.github.chhsiching.glmquotanotify.api.OkHttpGlmApi
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.clock.SystemClock
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.notify.AllowanceAlerts
import io.github.chhsiching.glmquotanotify.poller.AlertingPoller
import io.github.chhsiching.glmquotanotify.plan.Plan
import io.github.chhsiching.glmquotanotify.plan.ResetPlanner
import io.github.chhsiching.glmquotanotify.reset.ResetManager
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.poller.Poller
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FakeStore
import io.github.chhsiching.glmquotanotify.seam.GlmCall
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.Scenario
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.service.InMemoryMonitorService
import io.github.chhsiching.glmquotanotify.service.AndroidMonitorService
import kotlinx.coroutines.CoroutineScope
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeystoreCipher
import io.github.chhsiching.glmquotanotify.store.Store
import io.github.chhsiching.glmquotanotify.store.accountId
import kotlinx.serialization.json.JsonPrimitive

/** The app's boundaries, wired once for the phone or for the test seam. */
class GqnGraph(
    val clock: Clock,
    val notifier: Notifier,
    val store: Store,
    val poller: Poller,
    val plan: Plan,
    val service: MonitorService,
    val apiFor: (String) -> GlmApi,
    val isBackgroundRestricted: () -> Boolean = { false },
    val resets: ResetManager = ResetManager(clock, store, apiFor, notifier),
    val automatic: io.github.chhsiching.glmquotanotify.reset.AutomaticReset = io.github.chhsiching.glmquotanotify.reset.AutomaticReset(clock, store, resets, plan),
) {
    companion object {
        @Volatile private var realInstance: GqnGraph? = null

        fun real(context: Context): GqnGraph = realInstance ?: synchronized(this) {
            realInstance ?: createReal(context.applicationContext).also { realInstance = it }
        }

        private fun createReal(context: Context): GqnGraph {
            val clock = SystemClock()
            val store = FileAccountStore(context.filesDir, KeystoreCipher())
            val notifier = AndroidNotifier(context.applicationContext)
            val apis = java.util.concurrent.ConcurrentHashMap<String, GlmApi>()
            val apiFor: (String) -> GlmApi = { key -> apis.computeIfAbsent(key) { OkHttpGlmApi(key = it) } }
            val resets = ResetManager(clock, store, apiFor, notifier)
            val planner = ResetPlanner()
            val automatic = io.github.chhsiching.glmquotanotify.reset.AutomaticReset(clock, store, resets, planner)
            return GqnGraph(
                clock = clock,
                notifier = notifier,
                store = store,
                poller = AlertingPoller(DefaultPoller(clock, store, resets, apiFor, automatic), AllowanceAlerts(store, notifier)),
                plan = planner,
                service = AndroidMonitorService(context),
                apiFor = apiFor,
                resets = resets,
                automatic = automatic,
                isBackgroundRestricted = {
                    (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isBackgroundRestricted
                },
            )
        }

        /** Earlier fixture readings are scoped to the scenario account and use its quota shape. */
        private fun scenarioSamples(scenario: Scenario, accounts: List<Account>): List<Sample> {
            val account = accounts.firstOrNull { it.name == scenario.account.name } ?: return emptyList()
            val envelope = scenario.account.payloads[GlmCall.ALLOWANCES] ?: return emptyList()
            val data = GlmJson.envelopeData(envelope, strictSuccess = false) ?: return emptyList()
            val current = GlmJson.allowances(data)
            fun earlier(row: Allowance?, left: Double?): Allowance? {
                if (row == null || left == null) return row
                val cap = row.usage
                return row.copy(
                    remaining = left,
                    used = cap?.minus(left),
                    percentageUsed = if (cap != null && cap > 0) (cap - left) / cap * 100 else null,
                )
            }
            return scenario.events.mapNotNull { event ->
                if (event.offsetSeconds >= 0) return@mapNotNull null
                val window = (event.change["windowRemaining"] as? JsonPrimitive)?.content?.toDoubleOrNull()
                    ?: return@mapNotNull null
                val weekly = (event.change["weeklyRemaining"] as? JsonPrimitive)?.content?.toDoubleOrNull()
                Sample(
                    fetchedAt = scenario.now.plusSeconds(event.offsetSeconds),
                    allowances = current.copy(fiveHour = earlier(current.fiveHour, window), weekly = earlier(current.weekly, weekly)),
                    resets = null,
                    accountId = accountId(account),
                )
            }
        }

        fun fake(
            scenario: Scenario,
            accounts: List<Account> = listOf(Account(scenario.account.name, FakeGlmApi.DEFAULT_KEY)),
            scenariosByKey: Map<String, Scenario> = emptyMap(),
            residentScope: CoroutineScope? = null,
            isRestricted: () -> Boolean = { false },
            automaticScope: CoroutineScope? = null,
        ): GqnGraph {
            val apis = java.util.concurrent.ConcurrentHashMap<String, FakeGlmApi>()
            val clock = FixedClock(scenario.now)
            val store = FakeStore(accounts, scenarioSamples(scenario, accounts))
            val apiFor: (String) -> GlmApi = { key ->
                apis.computeIfAbsent(key) { FakeGlmApi(scenariosByKey[it] ?: scenario, key = it, serverNow = clock::phoneNow) }
            }
            val notifier = RecordingNotifier()
            val resets = ResetManager(clock, store, apiFor, notifier)
            val planner = ResetPlanner()
            val automatic = automaticScope?.let { io.github.chhsiching.glmquotanotify.reset.AutomaticReset(clock, store, resets, planner, it) }
                ?: io.github.chhsiching.glmquotanotify.reset.AutomaticReset(clock, store, resets, planner)
            val poller = AlertingPoller(DefaultPoller(clock, store, resets, apiFor, automatic), AllowanceAlerts(store, notifier))
            return GqnGraph(
                clock = clock,
                notifier = notifier,
                store = store,
                poller = poller,
                plan = planner,
                automatic = automatic,
                service = residentScope?.let { InMemoryMonitorService(it, store, poller, isRestricted) }
                    ?: object : MonitorService {
                        override fun start(mode: MonitoringMode) {}
                        override fun stop() {}
                    },
                apiFor = apiFor,
                isBackgroundRestricted = isRestricted,
                resets = resets,
            )
        }
    }
}
