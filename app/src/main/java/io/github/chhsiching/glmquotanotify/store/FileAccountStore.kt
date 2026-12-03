package io.github.chhsiching.glmquotanotify.store

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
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
    private val json = Json { }
    private val sampleDb: SQLiteDatabase by lazy {
        dir.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(File(dir, "samples.db"), null).apply {
            execSQL("CREATE TABLE IF NOT EXISTS samples (id INTEGER PRIMARY KEY AUTOINCREMENT, fetched INTEGER NOT NULL, data TEXT NOT NULL)")
            execSQL("CREATE INDEX IF NOT EXISTS samples_fetched ON samples(fetched)")
        }
    }

    override suspend fun serverOffsetMillis(): Long = mutex.withLock {
        File(dir, "server-offset-ms").takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L
    }

    override suspend fun saveServerOffsetMillis(offset: Long) = mutex.withLock {
        dir.mkdirs()
        File(dir, "server-offset-ms").writeText(offset.toString())
    }
    override suspend fun accounts(): List<Account> = mutex.withLock {
        read()
    }

    override suspend fun addAccount(name: String, key: String) = mutex.withLock {
        val entry = JsonObject(
            mapOf(
                "name" to JsonPrimitive(name),
                // the key leaves this class only through the cipher
                "key" to JsonPrimitive(java.util.Base64.getEncoder().encodeToString(cipher.encrypt(key.toByteArray()))),
            ),
        )
        val updated = JsonArray(readEntries() + entry)
        file.parentFile?.mkdirs()
        file.writeText(updated.toString())
    }

    override suspend fun dailyUsage(account: Account): DailyUsage? = mutex.withLock { usage[accountId(account)] }

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) = mutex.withLock {
        this.usage[accountId(account)] = usage
    }

    override suspend fun add(sample: Sample) = mutex.withLock {
        val values = ContentValues().apply {
            put("fetched", sample.fetchedAt.toEpochMilli())
            put("data", SampleCodec.encode(sample))
        }
        sampleDb.insertOrThrow("samples", null, values)
        sampleDb.execSQL(
            "DELETE FROM samples WHERE fetched < (SELECT MAX(fetched) FROM samples) - ?",
            arrayOf(90L * 24 * 60 * 60 * 1000),
        )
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
