package io.github.chhsiching.glmquotanotify.graph

import io.github.chhsiching.glmquotanotify.api.GlmApi
import io.github.chhsiching.glmquotanotify.api.OkHttpGlmApi
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.clock.SystemClock
import io.github.chhsiching.glmquotanotify.notify.Notifier
import io.github.chhsiching.glmquotanotify.plan.Plan
import io.github.chhsiching.glmquotanotify.poller.Poller
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.FixedClock
import io.github.chhsiching.glmquotanotify.seam.RecordingNotifier
import io.github.chhsiching.glmquotanotify.seam.Scenario
import io.github.chhsiching.glmquotanotify.service.MonitorService
import io.github.chhsiching.glmquotanotify.store.Store

/**
 * The one object that wires the app's boundaries (no dependency injector).
 * Two factories: [real] builds the transport the phone ships with; [fake]
 * builds the seam's fakes for the debug runner and the tests. The boundaries
 * a later ticket has not built yet stand in as [UnbuiltBoundary].
 */
class GqnGraph(
    val api: GlmApi,
    val clock: Clock,
    val notifier: Notifier,
    val store: Store,
    val poller: Poller,
    val plan: Plan,
    val service: MonitorService,
) {
    companion object {

        /** The graph the app ships. The key arrives with the Keystore ticket;
         *  until then there is nothing to send. */
        fun real(key: String): GqnGraph = GqnGraph(
            api = OkHttpGlmApi(key = key),
            clock = SystemClock(),
            notifier = UnbuiltBoundary(),
            store = UnbuiltBoundary(),
            poller = UnbuiltBoundary(),
            plan = UnbuiltBoundary(),
            service = UnbuiltBoundary(),
        )

        /** The graph the debug runner and the tests drive: the three fakes of
         *  the seam, replaying one scenario. */
        fun fake(scenario: Scenario): GqnGraph = GqnGraph(
            api = FakeGlmApi(scenario),
            clock = FixedClock(scenario.now),
            notifier = RecordingNotifier(),
            store = UnbuiltBoundary(),
            poller = UnbuiltBoundary(),
            plan = UnbuiltBoundary(),
            service = UnbuiltBoundary(),
        )
    }
}
