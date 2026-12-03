package io.github.chhsiching.glmquotanotify

import com.google.common.truth.Truth.assertThat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.ui.AppModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MonitoringModePersistenceTest {
    @Test
    fun `on-demand remains selected after the screen is recreated`() = runTest {
        val graph = GqnGraph.fake(ScenarioReader.readResource("normal"))
        val original = AppModel(graph, backgroundScope)
        original.open()
        original.chooseMonitoringMode(MonitoringMode.ON_DEMAND)
        runCurrent()
        original.close()
        val recreated = AppModel(graph, backgroundScope)
        recreated.open()
        runCurrent()
        assertThat(recreated.monitoringMode).isEqualTo(MonitoringMode.ON_DEMAND)
        recreated.close()
    }
}
