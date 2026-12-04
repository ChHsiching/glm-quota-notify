package io.github.chhsiching.glmquotanotify

import android.content.Context
import android.content.Intent
import io.github.chhsiching.glmquotanotify.graph.GqnGraph

/** Release launches always use the real graph. */
internal object MainActivityGraph {
    fun resolve(context: Context, intent: Intent?): GqnGraph? = GqnGraph.real(context)
}
