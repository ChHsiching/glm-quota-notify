package io.github.chhsiching.glmquotanotify

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.ui.App

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The account arrives through the Keystore-backed store; with none
        // stored the app opens on the empty monitor and so asks for one.
        setContent {
            App(GqnGraph.real(applicationContext))
        }
    }
}
