package io.github.chhsiching.glmquotanotify.store

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.service.MonitoringMode
import io.github.chhsiching.glmquotanotify.reset.ResetAttempt
import io.github.chhsiching.glmquotanotify.reset.ResetListRead
import io.github.chhsiching.glmquotanotify.reset.ResetFate
import io.github.chhsiching.glmquotanotify.reset.ResetFateKind
import io.github.chhsiching.glmquotanotify.reset.blocksResetRepeat
import io.github.chhsiching.glmquotanotify.reset.ResetKind
import io.github.chhsiching.glmquotanotify.api.ResetList
import io.github.chhsiching.glmquotanotify.api.GlmError
import io.github.chhsiching.glmquotanotify.reset.ResetPhase
import io.github.chhsiching.glmquotanotify.reset.mayClaimAutomaticReset
import io.github.chhsiching.glmquotanotify.notify.AlertProgress
import io.github.chhsiching.glmquotanotify.notify.AlertSettings
import io.github.chhsiching.glmquotanotify.notify.PollAlertProgress
import io.github.chhsiching.glmquotanotify.notify.AlertThresholds
import io.github.chhsiching.glmquotanotify.notify.ResetExpiryAlert
import io.github.chhsiching.glmquotanotify.notify.PeakHoursAlert
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import io.github.chhsiching.glmquotanotify.statistics.PeriodKind
import io.github.chhsiching.glmquotanotify.statistics.PeriodReading
import io.github.chhsiching.glmquotanotify.statistics.periodReadings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import java.io.File
import java.time.Instant

/**
 * Private storage for accounts, the last server offset, and 90 days of
 * Samples. The account file holds keys only as cipher bytes; Samples carry
 * an account digest instead of a key. Backup rules exclude the account file.
 */
class FileAccountStore(
    private val dir: File,
    private val cipher: KeyCipher,
    private val fileName: String = "accounts.json",
) : Store {

    private val file get() = File(dir, fileName)
    private val mutex = Mutex()
    private val usage = mutableMapOf<String, DailyUsage>()
    private val removedAccounts = mutableSetOf<String>()
    private val json = Json { }
    private val sampleDb: SQLiteDatabase by lazy {
        dir.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(File(dir, "samples.db"), null).apply {
            execSQL("CREATE TABLE IF NOT EXISTS reset_list_read (account TEXT PRIMARY KEY, data TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS reset_attempt (account TEXT PRIMARY KEY, data TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS reset_fate (account TEXT NOT NULL, kind TEXT NOT NULL, record_id TEXT NOT NULL, expires INTEGER NOT NULL, outcome TEXT NOT NULL, credits REAL, PRIMARY KEY(account, kind, record_id))")
            execSQL("CREATE TABLE IF NOT EXISTS automatic_reset (account TEXT PRIMARY KEY, enabled INTEGER NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS automatic_reset_completion (account TEXT PRIMARY KEY, request TEXT NOT NULL, kind TEXT NOT NULL, at INTEGER NOT NULL, pending INTEGER NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS samples (id INTEGER PRIMARY KEY AUTOINCREMENT, fetched INTEGER NOT NULL, data TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS poll_alert_progress (account TEXT PRIMARY KEY, data TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS alert_settings (id INTEGER PRIMARY KEY, value TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS monitoring_settings (id INTEGER PRIMARY KEY, mode TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS survival_state (id INTEGER PRIMARY KEY, data TEXT NOT NULL)")
            execSQL("CREATE TABLE IF NOT EXISTS resident_runs (id TEXT PRIMARY KEY, account TEXT NOT NULL, scheduled INTEGER NOT NULL, due INTEGER NOT NULL, interval INTEGER NOT NULL, planned INTEGER NOT NULL, attempted INTEGER, completed INTEGER, successful INTEGER, cancelled INTEGER NOT NULL)")
            execSQL("CREATE INDEX IF NOT EXISTS resident_runs_due ON resident_runs(due)")
            execSQL("CREATE TABLE IF NOT EXISTS alert_progress (account TEXT NOT NULL, allowance TEXT NOT NULL, reset INTEGER, share REAL NOT NULL, sent TEXT NOT NULL, PRIMARY KEY(account, allowance))")
            execSQL("CREATE INDEX IF NOT EXISTS samples_fetched ON samples(fetched)")
            execSQL("CREATE TABLE IF NOT EXISTS folded_points (account TEXT NOT NULL, kind TEXT NOT NULL, fetched INTEGER NOT NULL, reset INTEGER, capacity REAL NOT NULL, remaining REAL NOT NULL, PRIMARY KEY(account, kind, fetched))")
        }
    }

    private fun readSurvival(): io.github.chhsiching.glmquotanotify.service.SurvivalState {
        val raw = sampleDb.rawQuery("SELECT data FROM survival_state WHERE id = 1", null).use { if (it.moveToFirst()) it.getString(0) else null }
        return io.github.chhsiching.glmquotanotify.service.SurvivalState.decode(raw)
    }

    private fun writeSurvival(state: io.github.chhsiching.glmquotanotify.service.SurvivalState) {
        val values = ContentValues().apply { put("id", 1); put("data", state.encode()) }
        check(sampleDb.insertWithOnConflict("survival_state", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    private fun readMonitoringMode(db: SQLiteDatabase): MonitoringMode {
        val value = db.rawQuery("SELECT mode FROM monitoring_settings WHERE id = 1", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
        return MonitoringMode.entries.firstOrNull { it.name == value } ?: MonitoringMode.RESIDENT
    }

    override suspend fun saveResidentRun(run: io.github.chhsiching.glmquotanotify.service.ResidentRun) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val values = ContentValues().apply {
                put("id", run.id); put("account", run.accountId); put("scheduled", run.scheduledAt.toEpochMilli())
                put("due", run.dueAt.toEpochMilli()); put("interval", run.interval.toMillis())
                put("planned", if (run.planned) 1 else 0)
                if (run.attemptedAt == null) putNull("attempted") else put("attempted", run.attemptedAt.toEpochMilli())
                if (run.completedAt == null) putNull("completed") else put("completed", run.completedAt.toEpochMilli())
                if (run.successful == null) putNull("successful") else put("successful", if (run.successful) 1 else 0)
                put("cancelled", if (run.cancelled) 1 else 0)
            }
            val db = sampleDb
            db.beginTransaction()
            try {
                if (db.update("resident_runs", values, "id = ? AND cancelled = 0", arrayOf(run.id)) == 0) {
                    db.insertWithOnConflict("resident_runs", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                }
                db.delete("resident_runs", "due < ?", arrayOf(run.scheduledAt.minusSeconds(48 * 3600L).toEpochMilli().toString()))
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
    }

    override suspend fun residentRuns(from: Instant): List<io.github.chhsiching.glmquotanotify.service.ResidentRun> = withContext(Dispatchers.IO) {
        mutex.withLock {
            sampleDb.rawQuery("SELECT id, account, scheduled, due, interval, planned, attempted, completed, successful, cancelled FROM resident_runs WHERE due >= ? ORDER BY due", arrayOf(from.toEpochMilli().toString())).use { c ->
                buildList {
                    while (c.moveToNext()) add(io.github.chhsiching.glmquotanotify.service.ResidentRun(
                        id = c.getString(0), accountId = c.getString(1), scheduledAt = Instant.ofEpochMilli(c.getLong(2)),
                        dueAt = Instant.ofEpochMilli(c.getLong(3)), interval = java.time.Duration.ofMillis(c.getLong(4)),
                        planned = c.getInt(5) != 0, attemptedAt = if (c.isNull(6)) null else Instant.ofEpochMilli(c.getLong(6)),
                        completedAt = if (c.isNull(7)) null else Instant.ofEpochMilli(c.getLong(7)),
                        successful = if (c.isNull(8)) null else c.getInt(8) != 0, cancelled = c.getInt(9) != 0,
                    ))
                }
            }
        }
    }

    override suspend fun recordResidentPoll(account: Account, at: Instant, nextInterval: java.time.Duration) = withContext(Dispatchers.IO) {
        mutex.withLock {
            if (readMonitoringMode(sampleDb) != MonitoringMode.RESIDENT || accountId(account) in removedAccounts) return@withLock
            val state = readSurvival()
            state.recordPoll(at, nextInterval)
            writeSurvival(state)
        }
    }

    override suspend fun lastNightInterruption(now: Instant): java.time.Duration? = withContext(Dispatchers.IO) {
        mutex.withLock { readSurvival().lastNightInterruption(now) }
    }

    override suspend fun takeLastNightInterruption(now: Instant): java.time.Duration? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val state = readSurvival()
            val result = state.takeLastNight(now)
            if (result != null) writeSurvival(state)
            result
        }
    }

    override suspend fun recordResidentStart(start: io.github.chhsiching.glmquotanotify.service.ResidentStart) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val state = readSurvival()
            state.recordStart(start)
            writeSurvival(state)
        }
    }

    override suspend fun residentStarts(from: Instant): List<io.github.chhsiching.glmquotanotify.service.ResidentStart> = withContext(Dispatchers.IO) {
        mutex.withLock { readSurvival().startsSince(from) }
    }

    override suspend fun monitoringMode(): MonitoringMode = mutex.withLock { readMonitoringMode(sampleDb) }

    override suspend fun saveMonitoringMode(mode: MonitoringMode) = mutex.withLock {
        val db = sampleDb
        db.beginTransaction()
        try {
            val previous = readMonitoringMode(db)
            val values = ContentValues().apply { put("id", 1); put("mode", mode.name) }
            check(db.insertWithOnConflict("monitoring_settings", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
            if (mode == MonitoringMode.ON_DEMAND || previous != mode) {
                val state = readSurvival()
                state.interruptContinuity()
                writeSurvival(state)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun readListRead(db: SQLiteDatabase, id: String): ResetListRead? =
        db.rawQuery("SELECT data FROM reset_list_read WHERE account = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst()) ResetListReadCodec.decode(cursor.getString(0)) else null
        }

    private fun putListRead(db: SQLiteDatabase, id: String, read: ResetListRead) {
        val values = ContentValues().apply { put("account", id); put("data", ResetListReadCodec.encode(read)) }
        check(db.insertWithOnConflict("reset_list_read", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    override suspend fun resetListRead(account: Account): ResetListRead? = mutex.withLock {
        readListRead(sampleDb, accountId(account))
    }

    override suspend fun beginResetListRead(account: Account, at: Instant, requestId: String, force: Boolean): Boolean = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        if (id in removedAccounts) return@withLock false
        db.beginTransaction()
        try {
            val old = readListRead(db, id)
            val allowed = old == null || old.mayStart(at, force)
            if (allowed) putListRead(db, id, ResetListRead(requestId, at, true, old?.list, old?.trusted ?: false, old?.error, old?.lastSuccessAt))
            db.setTransactionSuccessful()
            allowed
        } finally { db.endTransaction() }
    }

    override suspend fun finishResetListRead(
        account: Account, requestId: String, list: ResetList?, error: GlmError?,
        resetAlertSeeds: Map<String, AlertProgress>, observedAt: Instant?, resetFates: List<ResetFate>,
    ): ResetListRead? = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        if (id in removedAccounts) return@withLock null
        db.beginTransaction()
        try {
            val old = readListRead(db, id)
            val updated = if (old?.requestId == requestId)
                old.copy(reading = false, list = list ?: old.list, trusted = list != null, error = error,
                    lastSuccessAt = if (list != null) observedAt ?: old.startedAt else old.lastSuccessAt)
            else null
            if (updated != null) {
                putListRead(db, id, updated)
                if (list != null) {
                    val attempt = readResetAttempt(db, id)
                    resetFates.forEach { fate ->
                        val pending = attempt?.phase in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED) &&
                            attempt?.request?.resetType == fate.kind.name && attempt.request.recordId == fate.recordId
                        if (!pending) putResetFate(db, id, fate)
                    }
                }
                if (list != null) resetAlertSeeds.forEach { (key, progress) ->
                    val values = ContentValues().apply {
                        put("account", id)
                        put("allowance", key)
                        if (progress.resetTime == null) putNull("reset") else put("reset", progress.resetTime.toEpochMilli())
                        put("share", progress.share)
                        put("sent", progress.sent.sorted().joinToString(","))
                    }
                    db.insertWithOnConflict("alert_progress", null, values, SQLiteDatabase.CONFLICT_IGNORE)
                }
            }
            db.setTransactionSuccessful()
            updated
        } finally { db.endTransaction() }
    }

    private fun putResetFate(db: SQLiteDatabase, account: String, fate: ResetFate) {
        val values = ContentValues().apply {
            put("account", account); put("kind", fate.kind.name); put("record_id", fate.recordId.toString())
            put("expires", fate.expiresAt.toEpochMilli()); put("outcome", fate.outcome.name)
            if (fate.credits == null) putNull("credits") else put("credits", fate.credits)
        }
        db.insertWithOnConflict("reset_fate", null, values,
            if (fate.outcome == ResetFateKind.USED) SQLiteDatabase.CONFLICT_REPLACE else SQLiteDatabase.CONFLICT_IGNORE)
    }

    override suspend fun resetFates(account: Account): List<ResetFate> = mutex.withLock {
        sampleDb.rawQuery("SELECT kind, record_id, expires, outcome, credits FROM reset_fate WHERE account = ?", arrayOf(accountId(account))).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(ResetFate(ResetKind.valueOf(cursor.getString(0)), cursor.getString(1).toLong(),
                    Instant.ofEpochMilli(cursor.getLong(2)), ResetFateKind.valueOf(cursor.getString(3)),
                    if (cursor.isNull(4)) null else cursor.getDouble(4)))
            }
        }
    }

    private fun usedReset(db: SQLiteDatabase, id: String, attempt: ResetAttempt): Boolean =
        db.rawQuery("SELECT expires, outcome FROM reset_fate WHERE account = ? AND kind = ? AND record_id = ?",
            arrayOf(id, attempt.request.resetType, attempt.request.recordId.toString())).use { cursor ->
            cursor.moveToFirst() && blocksResetRepeat(ResetFateKind.valueOf(cursor.getString(1)),
                Instant.ofEpochMilli(cursor.getLong(0)), attempt.targetExpiresAt)
        }

    private fun readResetAttempt(db: SQLiteDatabase, id: String): ResetAttempt? =
        db.rawQuery("SELECT data FROM reset_attempt WHERE account = ?", arrayOf(id)).use { cursor ->
            if (cursor.moveToFirst()) ResetAttemptCodec.decode(cursor.getString(0)) else null
        }

    private fun putResetAttempt(db: SQLiteDatabase, id: String, attempt: ResetAttempt) {
        val values = ContentValues().apply { put("account", id); put("data", ResetAttemptCodec.encode(attempt)) }
        check(db.insertWithOnConflict("reset_attempt", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }

    override suspend fun resetAttempt(account: Account): ResetAttempt? = mutex.withLock {
        readResetAttempt(sampleDb, accountId(account))
    }

    override suspend fun beginReset(account: Account, attempt: ResetAttempt): Boolean = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        if (id in removedAccounts) return@withLock false
        db.beginTransaction()
        try {
            val previous = readResetAttempt(db, id)
            val allowed = !usedReset(db, id, attempt) && (previous == null || previous.phase == ResetPhase.FAILED)
            if (allowed) putResetAttempt(db, id, attempt)
            db.setTransactionSuccessful()
            allowed
        } finally { db.endTransaction() }
    }

    override suspend fun beginAutomaticReset(account: Account, attempt: ResetAttempt,
        permit: io.github.chhsiching.glmquotanotify.reset.AutomaticResetPermit): Boolean = mutex.withLock {
        synchronized(io.github.chhsiching.glmquotanotify.reset.AutomaticResetGuard.lock) {
            val db = sampleDb
            val id = accountId(account)
            db.beginTransaction()
            try {
                val enabled = db.rawQuery("SELECT enabled FROM automatic_reset WHERE account = ?", arrayOf(id)).use {
                    it.moveToFirst() && it.getInt(0) != 0
                }
                val previous = readResetAttempt(db, id)
                val allowed = mayClaimAutomaticReset(id in removedAccounts, usedReset(db, id, attempt), enabled,
                    readMonitoringMode(db), previous, attempt, permit)
                if (allowed) putResetAttempt(db, id, attempt)
                db.setTransactionSuccessful()
                allowed
            } finally { db.endTransaction() }
        }
    }
    override suspend fun updateReset(account: Account, requestId: String, attempt: ResetAttempt?): Boolean = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        db.beginTransaction()
        try {
            val old = readResetAttempt(db, id)
            val matches = old?.request?.requestId == requestId
            if (matches) {
                if (attempt == null) {
                    ResetKind.entries.firstOrNull { it.name == old?.request?.resetType }?.let { kind ->
                        putResetFate(db, id, ResetFate(kind, old!!.request.recordId, old.targetExpiresAt ?: old.submittedAt, ResetFateKind.USED))
                    }
                    db.delete("reset_attempt", "account = ?", arrayOf(id))
                }
                else putResetAttempt(db, id, attempt)
            }
            db.setTransactionSuccessful()
            matches
        } finally { db.endTransaction() }
    }

    private fun readAutomaticCompletion(db: SQLiteDatabase, id: String): io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion? =
        db.rawQuery("SELECT request, kind, at, pending FROM automatic_reset_completion WHERE account = ?", arrayOf(id)).use {
            if (!it.moveToFirst()) null else io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion(
                it.getString(0), io.github.chhsiching.glmquotanotify.reset.ResetKind.valueOf(it.getString(1)),
                Instant.ofEpochMilli(it.getLong(2)), it.getInt(3) != 0)
        }

    override suspend fun automaticResetCompletion(account: Account) = mutex.withLock {
        readAutomaticCompletion(sampleDb, accountId(account))
    }

    override suspend fun takeAutomaticResetToast(account: Account) = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        db.beginTransaction()
        try {
            val previous = readAutomaticCompletion(db, id)?.takeIf { it.toastPending }
            if (previous != null) {
                val values = ContentValues().apply { put("pending", 0) }
                db.update("automatic_reset_completion", values, "account = ?", arrayOf(id))
            }
            db.setTransactionSuccessful()
            previous
        } finally { db.endTransaction() }
    }

    override suspend fun completeReset(account: Account, requestId: String,
        completion: io.github.chhsiching.glmquotanotify.reset.AutomaticResetCompletion?): Boolean = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        db.beginTransaction()
        try {
            val attempt = readResetAttempt(db, id)
            val matches = attempt?.request?.requestId == requestId
            if (matches) {
                ResetKind.entries.firstOrNull { it.name == attempt?.request?.resetType }?.let { kind ->
                    putResetFate(db, id, ResetFate(kind, attempt!!.request.recordId, attempt.targetExpiresAt ?: attempt.submittedAt, ResetFateKind.USED))
                }
                db.delete("reset_attempt", "account = ?", arrayOf(id))
                if (completion != null) {
                    val values = ContentValues().apply {
                        put("account", id); put("request", completion.requestId); put("kind", completion.kind.name)
                        put("at", completion.at.toEpochMilli()); put("pending", if (completion.toastPending) 1 else 0)
                    }
                    check(db.insertWithOnConflict("automatic_reset_completion", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
                }
            }
            db.setTransactionSuccessful()
            matches
        } finally { db.endTransaction() }
    }

    override suspend fun automaticResetEnabled(account: Account): Boolean = mutex.withLock {
        sampleDb.rawQuery("SELECT enabled FROM automatic_reset WHERE account = ?", arrayOf(accountId(account))).use {
            it.moveToFirst() && it.getInt(0) != 0
        }
    }

    override suspend fun saveAutomaticResetEnabled(account: Account, enabled: Boolean) = mutex.withLock {
        val id = accountId(account)
        if (id !in removedAccounts) {
            val values = ContentValues().apply { put("account", id); put("enabled", if (enabled) 1 else 0) }
            check(sampleDb.insertWithOnConflict("automatic_reset", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        }
    }

    override suspend fun alertSettings(): AlertSettings = mutex.withLock {
        val raw = sampleDb.rawQuery("SELECT value FROM alert_settings WHERE id = 1", null).use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: return@withLock AlertSettings()
        val entry = runCatching { json.parseToJsonElement(raw) as JsonObject }.getOrNull()
            ?: return@withLock AlertSettings()
        val thresholds = (entry["thresholds"] as? JsonPrimitive)?.content
            ?.let { name -> AlertThresholds.entries.find { it.name == name } } ?: AlertThresholds.THIRTY_FIFTEEN
        val pausedUntil = (entry["pausedUntil"] as? JsonPrimitive)?.longOrNull?.let(Instant::ofEpochMilli)
        val enabled = (entry["enabled"] as? JsonPrimitive)?.booleanOrNull ?: true
        val exhaustionLead = (entry["exhaustionLeadMinutes"] as? JsonPrimitive)?.intOrNull
            ?.takeIf { it in setOf(15, 30, 60) } ?: 30
        val refreshLead = (entry["refreshLeadMinutes"] as? JsonPrimitive)?.intOrNull
            ?.takeIf { it in setOf(15, 30, 60) } ?: 30
        val everyPercent = (entry["everyPercent"] as? JsonPrimitive)?.booleanOrNull ?: false
        val expiry = (entry["resetExpiryAlert"] as? JsonPrimitive)?.content
            ?.let { name -> ResetExpiryAlert.entries.find { it.name == name } } ?: ResetExpiryAlert.OBTAINED_AND_ONE_HOUR
        val peak = (entry["peakHoursAlert"] as? JsonPrimitive)?.content
            ?.let { name -> PeakHoursAlert.entries.find { it.name == name } } ?: PeakHoursAlert.TEN_MINUTES
        AlertSettings(enabled = enabled, thresholds = thresholds, exhaustionLeadMinutes = exhaustionLead,
            refreshLeadMinutes = refreshLead, everyPercent = everyPercent, resetExpiryAlert = expiry,
            peakHoursAlert = peak, pausedUntil = pausedUntil)
    }

    override suspend fun saveAlertSettings(settings: AlertSettings) = mutex.withLock {
        val entry = mutableMapOf<String, JsonElement>("thresholds" to JsonPrimitive(settings.thresholds.name), "enabled" to JsonPrimitive(settings.enabled))
        entry["exhaustionLeadMinutes"] = JsonPrimitive(settings.exhaustionLeadMinutes)
        entry["everyPercent"] = JsonPrimitive(settings.everyPercent)
        entry["refreshLeadMinutes"] = JsonPrimitive(settings.refreshLeadMinutes)
        entry["resetExpiryAlert"] = JsonPrimitive(settings.resetExpiryAlert.name)
        entry["peakHoursAlert"] = JsonPrimitive(settings.peakHoursAlert.name)
        settings.pausedUntil?.let { entry["pausedUntil"] = JsonPrimitive(it.toEpochMilli()) }
        val values = ContentValues().apply { put("id", 1); put("value", JsonObject(entry).toString()) }
        check(sampleDb.insertWithOnConflict("alert_settings", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        Unit
    }

    override suspend fun alertProgress(account: Account, allowance: String): AlertProgress? = mutex.withLock {
        sampleDb.rawQuery("SELECT reset, share, sent FROM alert_progress WHERE account = ? AND allowance = ?",
            arrayOf(accountId(account), allowance)).use { cursor ->
            if (!cursor.moveToFirst()) null else AlertProgress(
                if (cursor.isNull(0)) null else Instant.ofEpochMilli(cursor.getLong(0)),
                cursor.getDouble(1), cursor.getString(2).split(',').mapNotNull { it.toIntOrNull() }.toSet(),
            )
        }
    }

    override suspend fun saveAlertProgress(account: Account, allowance: String, progress: AlertProgress) = mutex.withLock {
        if (accountId(account) in removedAccounts) return@withLock
        val values = ContentValues().apply {
            put("account", accountId(account))
            put("allowance", allowance)
            if (progress.resetTime == null) putNull("reset") else put("reset", progress.resetTime.toEpochMilli())
            put("share", progress.share)
            put("sent", progress.sent.sorted().joinToString(","))
        }
        check(sampleDb.insertWithOnConflict("alert_progress", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        Unit
    }
    override suspend fun pollAlertProgress(account: Account): PollAlertProgress = mutex.withLock {
        sampleDb.rawQuery("SELECT data FROM poll_alert_progress WHERE account = ?", arrayOf(accountId(account))).use { cursor ->
            if (!cursor.moveToFirst()) PollAlertProgress() else {
                val data = json.parseToJsonElement(cursor.getString(0)) as JsonObject
                PollAlertProgress(
                    peakStartDay = (data["peakStartDay"] as? JsonPrimitive)?.content,
                    peakEndDay = (data["peakEndDay"] as? JsonPrimitive)?.content,
                    consecutiveFailures = (data["consecutiveFailures"] as? JsonPrimitive)?.intOrNull ?: 0,
                    failureSent = (data["failureSent"] as? JsonPrimitive)?.booleanOrNull ?: false,
                    keyRefusedSent = (data["keyRefusedSent"] as? JsonPrimitive)?.booleanOrNull ?: false,
                )
            }
        }
    }

    override suspend fun savePollAlertProgress(account: Account, progress: PollAlertProgress) = mutex.withLock {
        if (accountId(account) in removedAccounts) return@withLock
        val data = mutableMapOf<String, JsonElement>()
        progress.peakStartDay?.let { data["peakStartDay"] = JsonPrimitive(it) }
        progress.peakEndDay?.let { data["peakEndDay"] = JsonPrimitive(it) }
        data["consecutiveFailures"] = JsonPrimitive(progress.consecutiveFailures)
        data["failureSent"] = JsonPrimitive(progress.failureSent)
        data["keyRefusedSent"] = JsonPrimitive(progress.keyRefusedSent)
        val values = ContentValues().apply { put("account", accountId(account)); put("data", JsonObject(data).toString()) }
        check(sampleDb.insertWithOnConflict("poll_alert_progress", null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L)
        Unit
    }

    override suspend fun serverOffsetMillis(): Long = observedServerOffsetMillis() ?: 0L

    override suspend fun observedServerOffsetMillis(): Long? = mutex.withLock {
        File(dir, "server-offset-ms").takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull()
    }

    override suspend fun saveServerOffsetMillis(offset: Long) = mutex.withLock {
        dir.mkdirs()
        File(dir, "server-offset-ms").writeText(offset.toString())
    }
    override suspend fun accounts(): List<Account> = mutex.withLock {
        read()
    }

    override suspend fun selectedAccountId(): String? = mutex.withLock {
        File(dir, "selected-account").takeIf { it.exists() }?.readText()?.trim()?.takeIf { it.isNotEmpty() }
    }

    override suspend fun saveSelectedAccountId(id: String?) = mutex.withLock {
        val selection = File(dir, "selected-account")
        if (id == null) selection.delete() else {
            dir.mkdirs()
            selection.writeText(id)
        }
        Unit
    }

    override suspend fun addAccount(name: String, key: String) = mutex.withLock {
        val entry = JsonObject(
            mapOf(
                "name" to JsonPrimitive(name),
                // the key leaves this class only through the cipher
                "key" to JsonPrimitive(java.util.Base64.getEncoder().encodeToString(cipher.encrypt(key.toByteArray()))),
            ),
        )
        removedAccounts.remove(accountId(Account(name, key)))
        val updated = JsonArray(readEntries() + entry)
        file.parentFile?.mkdirs()
        file.writeText(updated.toString())
    }

    override suspend fun renameAccount(account: Account, name: String): Boolean = mutex.withLock {
        val entries = readEntries().toMutableList()
        val index = entries.indexOfFirst { element ->
            val entry = element as? JsonObject ?: return@indexOfFirst false
            val encrypted = (entry["key"] as? JsonPrimitive)?.content ?: return@indexOfFirst false
            String(cipher.decrypt(java.util.Base64.getDecoder().decode(encrypted))) == account.key
        }
        if (index < 0) return@withLock false
        val entry = entries[index] as JsonObject
        entries[index] = JsonObject(entry + ("name" to JsonPrimitive(name)))
        file.writeText(JsonArray(entries).toString())
        true
    }

    override suspend fun replaceAccount(account: Account, name: String, key: String): Boolean = mutex.withLock {
        val current = read()
        val index = current.indexOfFirst { it.key == account.key }
        if (index < 0 || current.any { it.key == key && it.key != account.key }) return@withLock false
        val entries = readEntries().toMutableList()
        val encrypted = java.util.Base64.getEncoder().encodeToString(cipher.encrypt(key.toByteArray()))
        entries[index] = JsonObject(mapOf("name" to JsonPrimitive(name), "key" to JsonPrimitive(encrypted)))
        file.writeText(JsonArray(entries).toString())
        val oldId = accountId(account)
        val newId = accountId(Account(name, key))
        if (oldId != newId) {
            removedAccounts.add(oldId)
            sampleDb.delete("automatic_reset", "account = ?", arrayOf(oldId))
            sampleDb.delete("automatic_reset_completion", "account = ?", arrayOf(oldId))
            sampleDb.delete("poll_alert_progress", "account = ?", arrayOf(newId))
        }
        removedAccounts.remove(newId)
        val selection = File(dir, "selected-account")
        if (selection.exists() && selection.readText().trim() == oldId) selection.writeText(newId)
        true
    }

    override suspend fun wasRemoved(account: Account): Boolean = mutex.withLock { accountId(account) in removedAccounts }

    override suspend fun removeAccount(account: Account) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val id = accountId(account)
            removedAccounts.add(id)
            val kept = readEntries().filterNot { element ->
                val entry = element as? JsonObject ?: return@filterNot false
                val encrypted = (entry["key"] as? JsonPrimitive)?.content ?: return@filterNot false
                String(cipher.decrypt(java.util.Base64.getDecoder().decode(encrypted))) == account.key
            }
            val db = sampleDb
            db.beginTransaction()
            try {
                val ids = mutableListOf<Long>()
                db.rawQuery("SELECT id, data FROM samples", null).use { cursor ->
                    while (cursor.moveToNext()) {
                        if (SampleCodec.decode(cursor.getString(1)).accountId == id) ids += cursor.getLong(0)
                    }
                }
                ids.forEach { sampleId -> db.delete("samples", "id = ?", arrayOf(sampleId.toString())) }
                db.delete("folded_points", "account = ?", arrayOf(id))
                db.delete("alert_progress", "account = ?", arrayOf(id))
                db.delete("automatic_reset", "account = ?", arrayOf(id))
                db.delete("automatic_reset_completion", "account = ?", arrayOf(id))
                db.delete("poll_alert_progress", "account = ?", arrayOf(id))
                db.delete("reset_list_read", "account = ?", arrayOf(id))
                db.delete("reset_fate", "account = ?", arrayOf(id))
                val attempt = readResetAttempt(db, id)
                if (attempt?.phase !in setOf(ResetPhase.IN_FLIGHT, ResetPhase.ACCEPTED)) {
                    db.delete("reset_attempt", "account = ?", arrayOf(id))
                }
                file.parentFile?.mkdirs()
                file.writeText(JsonArray(kept).toString())
                if (kept.isEmpty()) { val state = readSurvival(); state.interruptContinuity(); writeSurvival(state) }
                usage.remove(id)
                val selection = File(dir, "selected-account")
                if (selection.exists() && selection.readText().trim() == id) selection.delete()
                db.setTransactionSuccessful()
            } finally { db.endTransaction() }
        }
    }

    override suspend fun dailyUsage(account: Account): DailyUsage? = mutex.withLock { usage[accountId(account)] }

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) = mutex.withLock {
        if (accountId(account) !in removedAccounts) this.usage[accountId(account)] = usage
    }

    override suspend fun add(sample: Sample) = withContext(Dispatchers.IO) { addSample(sample) }

    private suspend fun addSample(sample: Sample) = mutex.withLock {
        if (sample.accountId in removedAccounts) return@withLock
        val db = sampleDb
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("fetched", sample.fetchedAt.toEpochMilli())
                put("data", SampleCodec.encode(sample))
            }
            db.insertOrThrow("samples", null, values)
            val age = 90L * 24 * 60 * 60 * 1000
            db.rawQuery("SELECT data FROM samples WHERE fetched < (SELECT MAX(fetched) FROM samples) - ? ORDER BY fetched, id",
                arrayOf(age.toString())).use { cursor ->
                while (cursor.moveToNext()) {
                    val old = SampleCodec.decode(cursor.getString(0))
                    old.periodReadings().forEach { point ->
                        val row = ContentValues().apply {
                            put("account", old.accountId)
                            put("kind", point.kind.name)
                            put("fetched", point.at.toEpochMilli())
                            if (point.reset == null) putNull("reset") else put("reset", point.reset.toEpochMilli())
                            put("capacity", point.capacity)
                            put("remaining", point.remaining)
                        }
                        check(db.insertWithOnConflict("folded_points", null, row, SQLiteDatabase.CONFLICT_REPLACE) != -1L) {
                            "Could not fold a Sample"
                        }
                    }
                }
            }
            db.execSQL("DELETE FROM samples WHERE fetched < (SELECT MAX(fetched) FROM samples) - ?", arrayOf(age))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override suspend fun recordReadings(account: Account): List<PeriodReading> =
        withContext(Dispatchers.IO) { readRecordReadings(account) }

    private suspend fun readRecordReadings(account: Account): List<PeriodReading> = mutex.withLock {
        val db = sampleDb
        val id = accountId(account)
        db.beginTransaction()
        try {
            val points = mutableListOf<PeriodReading>()
            db.rawQuery("SELECT kind, fetched, reset, capacity, remaining FROM folded_points WHERE account = ? ORDER BY fetched", arrayOf(id)).use { cursor ->
                while (cursor.moveToNext()) {
                    points += PeriodReading(PeriodKind.valueOf(cursor.getString(0)), Instant.ofEpochMilli(cursor.getLong(1)),
                        if (cursor.isNull(2)) null else Instant.ofEpochMilli(cursor.getLong(2)), cursor.getDouble(3), cursor.getDouble(4))
                }
            }
            db.rawQuery("SELECT data FROM samples ORDER BY fetched, id", null).use { cursor ->
                while (cursor.moveToNext()) {
                    val sample = SampleCodec.decode(cursor.getString(0))
                    if (sample.accountId == id) points += sample.periodReadings()
                }
            }
            db.setTransactionSuccessful()
            points
        } finally {
            db.endTransaction()
        }
    }
    override fun history(): Flow<List<Sample>> = flow {
        emit(mutex.withLock {
            sampleDb.rawQuery("SELECT data FROM samples ORDER BY fetched ASC, id ASC", null).use { cursor ->
                buildList {
                    while (cursor.moveToNext()) add(SampleCodec.decode(cursor.getString(0)))
                }
            }
        })
    }
    override fun history(account: Account, from: Instant): Flow<List<Sample>> = flow {
        val result = withContext(Dispatchers.IO) {
            val queryContext = currentCoroutineContext()
            mutex.withLock {
                val id = accountId(account)
                sampleDb.rawQuery(
                    "SELECT data FROM samples WHERE fetched >= ? ORDER BY fetched ASC, id ASC",
                    arrayOf(from.toEpochMilli().toString()),
                ).use { cursor ->
                    buildList {
                        while (cursor.moveToNext()) {
                            queryContext.ensureActive()
                            val sample = SampleCodec.decode(cursor.getString(0))
                            if (sample.accountId == id) add(sample)
                        }
                    }
                }
            }
        }
        emit(result)
    }

    override suspend fun latestSuccessful(account: Account): Sample? = mutex.withLock {
        val id = accountId(account)
        var latest: Sample? = null
        sampleDb.rawQuery("SELECT data FROM samples ORDER BY fetched DESC, id DESC", null).use { cursor ->
            while (cursor.moveToNext()) {
                val sample = SampleCodec.decode(cursor.getString(0))
                if (sample.accountId == id && sample.allowances != null) {
                    latest = sample
                    break
                }
            }
        }
        latest
    }
    private fun read(): List<Account> = readEntries().mapNotNull { element ->
        val entry = element as? JsonObject ?: return@mapNotNull null
        val name = (entry["name"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
        val blob = (entry["key"] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return@mapNotNull null
        Account(name = name, key = String(cipher.decrypt(java.util.Base64.getDecoder().decode(blob))))
    }

    private fun readEntries(): List<JsonElement> {
        if (!file.exists()) return emptyList()
        return json.parseToJsonElement(file.readText()) as? JsonArray ?: emptyList()
    }
}
