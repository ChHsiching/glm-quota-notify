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
import io.github.chhsiching.glmquotanotify.api.PlanTier
import io.github.chhsiching.glmquotanotify.clock.DISPLAY_ZONE
import io.github.chhsiching.glmquotanotify.clock.Clock
import io.github.chhsiching.glmquotanotify.graph.GqnGraph
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.store.Account
import io.github.chhsiching.glmquotanotify.ui.theme.GqnTheme
import java.time.Instant
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
                    AppModel.Screen.STATISTICS -> StatisticsPage(model)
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

    enum class Screen { MONITOR, ACCOUNT, STATISTICS }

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
        /** the key checked out with the quota call: the action may add it */
        val verified: Boolean = false,
        /** what the check answered, the prototype's plan line */
        val planNote: String? = null,
        val note: FormNote? = null,
        /** the last verification was refused: the action waits for a changed key */
        val keyRefused: Boolean = false,
    ) {
        val canSubmit: Boolean
            get() = name.isNotBlank() && verified && !verifying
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

    private val dailyMutex = Mutex()

    var dailyUsage by mutableStateOf<DailyUsage?>(null)
        private set

    var statisticsTokens by mutableStateOf(false)
        private set
    var statisticsByType by mutableStateOf(false)
        private set

    fun configureStatistics(tokens: Boolean, byType: Boolean) {
        statisticsTokens = tokens
        statisticsByType = byType
    }

    var form by mutableStateOf(AccountForm())
        private set

    val clock: Clock get() = graph.clock

    /** Whether the monitor has an account to show; without one it offers the empty state. */
    val hasAccount: Boolean get() = account != null

    /** The first load: the stored account, then one poll with its key. */
    suspend fun open() {
        account = graph.store.accounts().firstOrNull()
        if (account != null) {
            val current = account!!
            dailyUsage = graph.store.dailyUsage(current)?.takeIf {
                it.date == graph.clock.now().atZone(DISPLAY_ZONE).toLocalDate()
            }
            poll()
            loadDailyUsage(force = true)
        }
    }

    /** The refresh action: poll again with the account's key. */
    fun refresh() {
        scope.launch {
            poll()
            loadDailyUsage(force = true)
        }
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

    fun openStatisticsPage() {
        if (hasAccount) {
            screen = Screen.STATISTICS
            scope.launch { loadDailyUsage() }
        }
    }

    private suspend fun loadDailyUsage(force: Boolean = false) = dailyMutex.withLock {
        val current = account ?: return@withLock
        val now = graph.clock.now().atZone(DISPLAY_ZONE).toLocalDateTime()
        if (!force && dailyUsage?.date == now.toLocalDate() &&
            (dailyUsage?.today != null || dailyUsage?.todayModels != null)) return@withLock
        if (dailyUsage?.date != now.toLocalDate()) dailyUsage = null
        val start = now.toLocalDate().atStartOfDay()
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
        val api = graph.apiFor(current.key)
        val cached = graph.store.dailyUsage(current)?.takeIf { it.date == now.toLocalDate() }
        val fetchedToday = api.usageDetailToday(start.format(fmt), now.format(fmt)).valueOrNull()
        val fetchedTodayModels = api.modelUsage(start.format(fmt), now.format(fmt)).valueOrNull()
        val fetchedYesterday = api.usageDetailToday(start.minusDays(1).format(fmt), now.minusDays(1).format(fmt)).valueOrNull()
        val fetchedYesterdayModels = api.modelUsage(start.minusDays(1).format(fmt), now.minusDays(1).format(fmt)).valueOrNull()
        val today = fetchedToday ?: cached?.today
        val todayModels = fetchedTodayModels ?: cached?.todayModels
        // A comparison must use responses from the same elapsed-time cutoff.
        val yesterday = if (fetchedToday != null) fetchedYesterday else cached?.yesterday
        val yesterdayModels = if (fetchedTodayModels != null) fetchedYesterdayModels else cached?.yesterdayModels
        if (account == current) {
            graph.store.saveDailyUsage(current, DailyUsage(today, todayModels, yesterday, yesterdayModels,
                allowances?.tier ?: cached?.tier, now.toLocalDate()))
            dailyUsage = graph.store.dailyUsage(current)
        }
    }

    fun closeStatisticsPage() {
        screen = Screen.MONITOR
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

    /**
     * A changed key clears the verification: the action waits for the key to
     * check out again. As the prototype does (the field's input listener), a
     * typed key that grows to the length of a real one is verified once.
     */
    fun editKey(value: String) {
        val becameLongEnough = form.key.trim().length < KEY_MIN_LENGTH && value.trim().length >= KEY_MIN_LENGTH
        form = form.copy(key = value, keyRefused = false, verified = false, planNote = null, note = null)
        if (becameLongEnough) verify(value.trim())
    }

    /**
     * 粘贴: the clipboard's text into the key field, checked at once with one
     * quota request (the prototype's paste verifies as it fills); the answer
     * is the plan line, `Key 无效`, or `该账号没有 Coding Plan`.
     */
    fun pasteKey(text: String?) {
        val key = text?.trim().orEmpty()
        if (key.isEmpty()) return
        form = form.copy(key = key, keyRefused = false, verified = false, planNote = null, note = null)
        verify(key)
    }

    private fun verify(key: String) {
        form = form.copy(verifying = true, note = FormNote.Plain("正在验证…"))
        scope.launch {
            when (val result = graph.apiFor(key).allowances()) {
                is GlmResult.Ok -> {
                    val a = result.value
                    val five = a.fiveHour?.usage
                    val week = a.weekly?.usage
                    val tier = a.tier
                    form = if (five != null && week != null && tier != null) {
                        val line = "${tierName(tier)} 套餐，5 小时 ${Format.num(five)} 积分，每周 ${Format.num(week)} 积分"
                        form.copy(verifying = false, verified = true, planNote = line, note = FormNote.Plain(line))
                    } else {
                        form.copy(verifying = false, note = FormNote.Warn("该账号没有 Coding Plan"))
                    }
                }
                is GlmResult.Err -> {
                    val error = result.error
                    form = if (error is GlmError.KeyRefused) {
                        form.copy(verifying = false, keyRefused = true, note = FormNote.Warn("Key 无效"))
                    } else {
                        form.copy(verifying = false, note = FormNote.Plain("无法验证，请重试"))
                    }
                }
            }
        }
    }

    /**
     * 添加: the account is stored — named by what the owner typed — and the
     * monitor opens on one poll with its key. Only a key that checked out
     * reaches the action (the prototype's disabled 添加).
     */
    fun submitAccount() {
        val name = form.name.trim()
        val key = form.key.trim()
        if (!form.canSubmit || name.isEmpty() || key.isEmpty()) return
        form = AccountForm()
        screen = Screen.MONITOR
        scope.launch {
            graph.store.addAccount(name, key)
            account = Account(name = name, key = key)
            refused = null
            poll()
            dailyUsage = null
            loadDailyUsage()
        }
    }

    private fun tierName(tier: PlanTier): String = when (tier) {
        PlanTier.PRO -> "Pro"
        PlanTier.LITE -> "Lite"
        PlanTier.MAX -> "Max"
    }

    private companion object {
        /** the shortest string the prototype verifies (app.js `accVerify`) */
        const val KEY_MIN_LENGTH = 20
    }
}

private fun <T> GlmResult<T>.valueOrNull(): T? = when (this) {
    is GlmResult.Ok -> value
    is GlmResult.Err -> null
}
