package io.github.chhsiching.glmquotanotify.graph

import android.app.ActivityManager
import android.content.Context
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.OkHttpGlmApi
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.clock.SystemClock
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.plan.Plan
import io.github.chhsiching.glmquotanotify.poller.DefaultPoller
import io.github.chhsiching.glmquotanotify.poller.Poller
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FakeStore
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.Scenario
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeystoreCipher
import io.github.chhsiching.glmquotanotify.store.Store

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
) {
    companion object {
        fun real(context: Context): GqnGraph {
            val clock = SystemClock()
            val store = FileAccountStore(context.filesDir, KeystoreCipher())
            val apis = java.util.concurrent.ConcurrentHashMap<String, GlmApi>()
            val apiFor: (String) -> GlmApi = { key -> apis.computeIfAbsent(key) { OkHttpGlmApi(key = it) } }
            return GqnGraph(
                clock = clock,
                notifier = UnbuiltBoundary(),
                store = store,
                poller = DefaultPoller(clock, store, apiFor),
                plan = UnbuiltBoundary(),
                service = UnbuiltBoundary(),
                apiFor = apiFor,
                isBackgroundRestricted = {
                    (context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).isBackgroundRestricted
                },
            )
        }

        fun fake(
            scenario: Scenario,
            accounts: List<Account> = listOf(Account(scenario.account.name, FakeGlmApi.DEFAULT_KEY)),
        ): GqnGraph {
            val apis = mutableMapOf<String, FakeGlmApi>()
            val clock = FixedClock(scenario.now)
            val store = FakeStore(accounts)
            val apiFor: (String) -> GlmApi = { key ->
                apis.getOrPut(key) { FakeGlmApi(scenario, key = key, serverNow = clock::phoneNow) }
            }
            return GqnGraph(
                clock = clock,
                notifier = RecordingNotifier(),
                store = store,
                poller = DefaultPoller(clock, store, apiFor),
                plan = UnbuiltBoundary(),
                service = UnbuiltBoundary(),
                apiFor = apiFor,
            )
        }
    }
}
