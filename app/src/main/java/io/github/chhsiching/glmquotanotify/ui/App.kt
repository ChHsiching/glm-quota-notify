package io.github.chhsiching.glmquotanotify.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.github.chhsiching.glmquotanotify.api.Allowances
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.api.GlmResult
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The app, on whichever graph is handed to it: the real graph in the
 * launcher, the fake graph in the debug runner. The first-run flow and the
 * monitor page of ticket #4: no account shows the monitor's empty state and
 * 添加账号 opens the account page, whose action verifies the key with one
 * quota request before it stores the account and shows the monitor. One poll
 * runs at open and the refresh action polls again; the cadence, the stale
 * state and the samples are ticket #5's.
 */
@Composable
fun App(
    graph: GqnGraph,
    darkTheme: Boolean = isSystemInDarkTheme(),
    modifier: Modifier = Modifier,
    /** The debug runner's hook: it hands the model to the caller before the
     *  first load, so a shot can open a screen the flow would need taps for. */
    onModel: (AppModel) -> Unit = {},
) {
    GqnTheme(darkTheme = darkTheme) {
        Surface(modifier = modifier.fillMaxSize(), color = GqnTheme.colors.page) {
            val scope = rememberCoroutineScope()
            val model = remember(graph) { AppModel(graph, scope) }
            LaunchedEffect(model) {
                onModel(model)
                model.open()
            }
            // the drawn status bar is the system's; every page clears its inset
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars)) {
                when (model.screen) {
                    AppModel.Screen.MONITOR -> MonitorPage(model)
                    AppModel.Screen.ACCOUNT -> AccountPage(model)
                }
            }
        }
    }
}

/**
 * The state of the app's two screens of this ticket (no ViewModel: one
 * object, wired once). It owns the stored account, the last allowances
 * answer, the refusal that turned the key dead and the account page's form.
 * Everything it does leaves through the graph's boundaries: the store, the
 * transport per key and the clock.
 */
class AppModel(
    private val graph: GqnGraph,
    private val scope: CoroutineScope,
) {

    enum class Screen { MONITOR, ACCOUNT }

    /** One line under the account form's fields: the refusal in the danger
     *  tone, the warning of the moment in the secondary tone. */
    sealed interface FormNote {
        data class Warn(val text: String) : FormNote
        data class Plain(val text: String) : FormNote
    }

    data class AccountForm(
        val name: String = "",
        val key: String = "",
        val verifying: Boolean = false,
        val note: FormNote? = null,
        /** the last verification was refused: the action waits for a changed key */
        val keyRefused: Boolean = false,
    ) {
        val canSubmit: Boolean
            get() = name.isNotBlank() && key.isNotBlank() && !verifying && !keyRefused
    }

    var screen by mutableStateOf(Screen.MONITOR)
        private set

    /** the account the monitor watches; null while none is stored */
    var account by mutableStateOf<Account?>(null)
        private set

    /** the last allowances answer the poll received */
    var allowances by mutableStateOf<Allowances?>(null)
        private set

    /** the server's message when it refused the key; null while the key works */
    var refused by mutableStateOf<String?>(null)
        private set

    /** the clock time of the last answered poll: the line of the last refresh */
    var refreshedAt by mutableStateOf<Instant?>(null)
        private set

    var form by mutableStateOf(AccountForm())
        private set

    val clock: Clock get() = graph.clock

    /** Whether the monitor has an account to show; without one it offers the empty state. */
    val hasAccount: Boolean get() = account != null

    /** The first load: the stored account, then one poll with its key. */
    suspend fun open() {
        account = graph.store.accounts().firstOrNull()
        if (account != null) poll()
    }

    /** The refresh action: poll again with the account's key. */
    fun refresh() {
        scope.launch { poll() }
    }

    private suspend fun poll() {
        val current = account ?: return
        when (val result = graph.apiFor(current.key).allowances()) {
            is GlmResult.Ok -> {
                allowances = result.value
                refused = null
                refreshedAt = graph.clock.now()
            }
            is GlmResult.Err -> {
                // A dead key is its own state; every other failure keeps the
                // last data on screen (the stale state is ticket #5's).
                val error = result.error
                if (error is GlmError.KeyRefused) refused = error.message
            }
        }
    }

    fun openAccountPage() {
        form = AccountForm()
        screen = Screen.ACCOUNT
    }

    fun closeAccountPage() {
        screen = Screen.MONITOR
    }

    fun editName(value: String) {
        form = form.copy(name = value)
    }

    /** A changed key clears the refusal: the action may verify again. */
    fun editKey(value: String) {
        form = form.copy(key = value, keyRefused = false, note = null)
    }

    /** The debug runner opens the form in the state a refused verification leaves it in. */
    fun prefillAccountForm(name: String, key: String, refused: Boolean) {
        form = AccountForm(
            name = name,
            key = key,
            keyRefused = refused,
            note = if (refused) FormNote.Warn("Key 无效") else null,
        )
    }

    /**
     * 添加: one quota request with the typed key. An accepted key stores the
     * account — named by what the owner typed — and shows the monitor; a
     * refused key keeps the page and its note.
     */
    fun submitAccount() {
        val name = form.name.trim()
        val key = form.key.trim()
        if (!form.canSubmit || name.isEmpty() || key.isEmpty()) return
        form = form.copy(verifying = true, note = FormNote.Plain("正在验证…"))
        scope.launch {
            when (val result = graph.apiFor(key).allowances()) {
                is GlmResult.Ok -> {
                    graph.store.addAccount(name, key)
                    account = Account(name = name, key = key)
                    allowances = result.value
                    refused = null
                    refreshedAt = graph.clock.now()
                    form = AccountForm()
                    screen = Screen.MONITOR
                }
                is GlmResult.Err -> {
                    val error = result.error
                    form = form.copy(
                        verifying = false,
                        keyRefused = error is GlmError.KeyRefused,
                        note = if (error is GlmError.KeyRefused) FormNote.Warn("Key 无效") else null,
                    )
                }
            }
        }
    }
}
