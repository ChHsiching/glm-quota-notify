package io.github.chhsiching.glmquotanotify

import android.Manifest
import android.content.pm.PackageManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.ui.App
import io.github.chhsiching.glmquotanotify.ui.AccountRoute
import io.github.chhsiching.glmquotanotify.notify.AndroidNotifier
import io.github.chhsiching.glmquotanotify.notify.notificationDestination

class MainActivity : ComponentActivity() {
    private var notificationRoute by mutableStateOf<AccountRoute?>(null)
    private var activityGraph by mutableStateOf<GqnGraph?>(null)
    private var routeSequence = 0L
    private var notificationRequestDenied = false
    private var notificationPermissionVersion by mutableStateOf(0)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationRequestDenied = !granted
        notificationPermissionVersion++
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val graph = MainActivityGraph.resolve(applicationContext, intent)
        if (graph == null) {
            finish()
            return
        }
        activityGraph = graph
        route(intent)
        setContent {
            activityGraph?.let { activeGraph ->
                App(activeGraph, notificationRoute = notificationRoute, onNotificationRequest = ::requestNotificationPermission,
                    notificationPermissionVersion = notificationPermissionVersion)
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            !notificationRequestDenied) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            try {
                startActivity(intent)
            } catch (_: RuntimeException) {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val graph = MainActivityGraph.resolve(applicationContext, intent)
        if (graph == null) {
            activityGraph = null
            notificationRoute = null
            finish()
            return
        }
        if (activityGraph !== graph) notificationRoute = null
        activityGraph = graph
        route(intent)
    }

    private fun route(intent: Intent?) {
        intent?.getStringExtra(AndroidNotifier.EXTRA_ACCOUNT_ID)?.let { id ->
            notificationRoute = AccountRoute(id, ++routeSequence, notificationDestination(intent))
        }
    }
}
