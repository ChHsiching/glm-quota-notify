package io.github.chhsiching.glmquotanotify

import android.content.Context
import android.content.Intent
import android.os.Bundle
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import java.util.UUID

/**
 * A fixture notification is usable only while the originating process still
 * holds its exact fake graph. Never fall back to the real graph for a stale
 * or malformed session token.
 */
internal object MainActivityGraph {
    private const val EXTRA_SESSION = "io.github.chhsiching.glmquotanotify.debug.NOTIFICATION_SESSION"

    private data class Session(val token: String, val graph: GqnGraph)
    @Volatile private var session: Session? = null

    fun install(graph: GqnGraph): Bundle {
        val token = UUID.randomUUID().toString()
        session = Session(token, graph)
        return Bundle().apply { putString(EXTRA_SESSION, token) }
    }

    fun resolve(context: Context, intent: Intent?): GqnGraph? {
        if (intent?.hasExtra(EXTRA_SESSION) != true) return GqnGraph.real(context)
        val token = intent.getStringExtra(EXTRA_SESSION) ?: return null
        return session?.takeIf { it.token == token }?.graph
    }

    fun clear() {
        session = null
    }
}
