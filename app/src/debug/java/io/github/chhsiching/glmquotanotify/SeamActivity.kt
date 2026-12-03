package io.github.chhsiching.glmquotanotify

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.seam.ScenarioReader
import io.github.chhsiching.glmquotanotify.ui.App

/**
 * The on-device runner of the debug build: it takes the intent extra
 * `scenario` (a scenario id from the repository's scenarios/ folder), builds
 * the fake graph from it, and shows the same App() the launcher shows. It
 * follows the system theme like the app, so a shoot sets the device's night
 * mode and font scale. It is not a launcher entry.
 */
class SeamActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val scenarioId = intent.getStringExtra(EXTRA_SCENARIO) ?: "normal"
        val scenario = ScenarioReader.readAsset(assets, scenarioId)
        setContent {
            App(GqnGraph.fake(scenario))
        }
    }

    companion object {
        const val EXTRA_SCENARIO = "scenario"
    }
}
