package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.seam.FakeGlmApi
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.store.FileAccountStore
import io.github.chhsiching.glmquotanotify.store.KeyCipher
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PersistentSampleHistoryTest {
    private val cipher = object : KeyCipher {
        override fun encrypt(plain: ByteArray): ByteArray = plain
        override fun decrypt(blob: ByteArray): ByteArray = blob
    }

    @Test
    fun `Samples survive reopening in time order under their own account`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY)
        val allowances = (api.allowances() as GlmResult.Ok).value
        val resets = (api.resets() as GlmResult.Ok).value
        val dir = File("build/tmp/samples-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val first = Account("first", "fake-first")
        val second = Account("second", "fake-second")
        store.add(first, Sample(scenario.now.plusSeconds(60), allowances, resets))
        store.add(second, Sample(scenario.now.plusSeconds(30), allowances, resets))
        store.add(first, Sample(scenario.now, allowances, resets))

        val boundary = scenario.now.plusSeconds(60).minus(java.time.Duration.ofDays(90))
        store.add(first, Sample(boundary, allowances, resets))
        store.add(first, Sample(boundary.minusSeconds(1), allowances, resets))
        store.saveServerOffsetMillis(-90_000)
        val reopened = FileAccountStore(dir, cipher)
        assertThat(reopened.serverOffsetMillis()).isEqualTo(-90_000)
        val samples = reopened.history(first).first()
        assertThat(samples.map { it.fetchedAt }).containsExactly(boundary, scenario.now, scenario.now.plusSeconds(60)).inOrder()
        assertThat(samples[0].allowances).isEqualTo(allowances)
        assertThat(samples[0].resets).isEqualTo(resets)
        assertThat(reopened.history(second).first().map { it.fetchedAt }).containsExactly(scenario.now.plusSeconds(30))
    }

    @Test
    fun `reopening finds the last successful Sample even after a failure`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val api = graph.apiFor(FakeGlmApi.DEFAULT_KEY)
        val allowances = (api.allowances() as GlmResult.Ok).value
        val dir = File("build/tmp/samples-last-${System.nanoTime()}")
        val account = Account("first", "fake-first")
        val store = FileAccountStore(dir, cipher)
        store.add(account, Sample(scenario.now, allowances, null))
        store.add(account, Sample(scenario.now.plusSeconds(60), null, null, error = io.github.chhsiching.glmquotanotify.api.GlmError.Network("offline")))

        val last = FileAccountStore(dir, cipher).latestSuccessful(account)
        assertThat(last?.fetchedAt).isEqualTo(scenario.now)
        assertThat(last?.allowances).isEqualTo(allowances)
    }

    @Test
    fun `a bounded account history reads only that account and time range after reopening`() = runTest {
        val scenario = ScenarioReader.readResource("normal")
        val graph = GqnGraph.fake(scenario)
        val allowances = (graph.apiFor(FakeGlmApi.DEFAULT_KEY).allowances() as GlmResult.Ok).value
        val dir = File("build/tmp/samples-range-${System.nanoTime()}")
        val store = FileAccountStore(dir, cipher)
        val first = Account("first", "fake-first")
        val second = Account("second", "fake-second")
        store.add(first, Sample(scenario.now.minusSeconds(1), allowances, null))
        store.add(first, Sample(scenario.now, allowances, null))
        store.add(second, Sample(scenario.now.plusSeconds(30), allowances, null))
        store.add(first, Sample(scenario.now.plusSeconds(60), allowances, null))

        val reopened = FileAccountStore(dir, cipher)
        assertThat(reopened.history(first, scenario.now).first().map { it.fetchedAt })
            .containsExactly(scenario.now, scenario.now.plusSeconds(60)).inOrder()
    }

}
