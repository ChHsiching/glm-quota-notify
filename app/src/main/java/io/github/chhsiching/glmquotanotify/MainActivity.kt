package io.github.chhsiching.glmquotanotify

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.notify.notificationDestination

class MainActivity : ComponentActivity() {
    private var notificationRoute by mutableStateOf<AccountRoute?>(null)
    private var routeSequence = 0L
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        route(intent)
        val graph = GqnGraph.real(applicationContext)
        setContent { App(graph, notificationRoute = notificationRoute, onResidentSelected = ::requestNotificationPermission) }
        lifecycleScope.launch {
            if (graph.store.monitoringMode() == MonitoringMode.RESIDENT) requestNotificationPermission()
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        route(intent)
    }

    private fun route(intent: Intent?) {
        intent?.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)?.let { id ->
            notificationRoute = AccountRoute(id, ++routeSequence, notificationDestination(intent.getStringExtra(AndroidNotifier.EXTRA_DESTINATION)))
        }
    }
}
