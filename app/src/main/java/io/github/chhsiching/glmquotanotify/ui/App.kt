package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme

/**
 * The app, on whichever graph is handed to it: the real graph in the
 * launcher, the fake graph in the debug runner. For this ticket the first
 * page shows the head of a page — the back arrow and the page's name under
 * it, on the page colour — with nothing under it yet.
 */
@Composable
fun App(
    graph: GqnGraph,
    darkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier,
) {
    GqnTheme(darkTheme = darkTheme) {
        Surface(modifier = modifier.fillMaxSize(), color = GqnTheme.colors.page) {
            // the drawn status bar is the system's; the head clears it
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                PageHead(title = "设置", onBack = { /* the page's navigation is a later ticket's */ })
            }
        }
    }
}
