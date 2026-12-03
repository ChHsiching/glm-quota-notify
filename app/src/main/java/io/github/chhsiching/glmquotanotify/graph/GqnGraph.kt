package io.github.chhsiching.glmquotanotify.graph

import android.content.Context
import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.OkHttpGlmApi
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.clock.SystemClock
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.plan.Plan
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

/**
 * The one object that wires the app's boundaries (no dependency injector).
 * Two factories: [real] builds the transport the phone ships with; [fake]
 * builds the seam's fakes for the debug runner and the tests. The boundaries
 * a later ticket has not built yet stand in as [UnbuiltBoundary]. The
 * transport is asked for by key — the stored account's key for the monitor's
 * polls, the typed one for a verification — so one graph serves any number of
 * accounts.
 */
class GqnGraph(
    val clock: Clock,
    val notifier: Notifier,
    val store: Store,
    val poller: Poller,
    val plan: Plan,
    val service: MonitorService,
    /** The transport for one account's key (bare in the authorisation header). */
    val apiFor: (String) -> GlmApi,
) {
    companion object {

        /** The graph the app ships: the Keystore-backed account store, the
         *  real transport per key, the system clock. */
        fun real(context: Context): GqnGraph = GqnGraph(
            clock = SystemClock(),
            notifier = UnbuiltBoundary(),
            store = FileAccountStore(context.filesDir, KeystoreCipher()),
            poller = UnbuiltBoundary(),
            plan = UnbuiltBoundary(),
            service = UnbuiltBoundary(),
            apiFor = { key -> OkHttpGlmApi(key = key) },
        )

        /** The graph the debug runner and the tests drive: the seam's fakes,
         *  replaying one scenario. The store starts with the accounts named
         *  here (the runner passes none for the first-run screens); the key a
         *  seeded account carries is the fake's own, plainly fake. */
        fun fake(
            scenario: Scenario,
            accounts: List<Account> = listOf(Account(scenario.account.name, FakeGlmApi.DEFAULT_KEY)),
        ): GqnGraph {
            val apis = mutableMapOf<String, FakeGlmApi>()
            return GqnGraph(
                clock = FixedClock(scenario.now),
                notifier = RecordingNotifier(),
                store = FakeStore(accounts),
                poller = UnbuiltBoundary(),
                plan = UnbuiltBoundary(),
                service = UnbuiltBoundary(),
                apiFor = { key -> apis.getOrPut(key) { FakeGlmApi(scenario, key = key) } },
            )
        }
    }
}
