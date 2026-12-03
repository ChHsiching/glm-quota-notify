package io.github.chhsiching.glmquotanotify.store

import io.github.chhsiching.glmquotanotify.poller.Sample
import io.github.chhsiching.glmquotanotify.statistics.DailyUsage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File

/**
 * The accounts at rest, behind the [Store] boundary: one JSON file in the
 * app's private storage whose entries carry the name the owner typed and the
 * key only as the cipher's bytes. The Room implementation arrives with the
 * tickets that store samples; this ticket needs accounts only, and a small
 * file keeps the boundary honest until then. The file holds no key in clear
 * and nothing of it is logged; the backup rules exclude it
 * (`data_extraction_rules.xml`, `backup_rules.xml`).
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

    override suspend fun dailyUsage(account: Account): DailyUsage? = mutex.withLock { usage[account.key] }

    override suspend fun saveDailyUsage(account: Account, usage: DailyUsage) = mutex.withLock {
        this.usage[account.key] = usage
    }

    // -- the samples are the later ticket's Room store; this file keeps accounts only

    override suspend fun add(sample: Sample) {
        throw UnsupportedOperationException("samples wait for the store's Room ticket")
    }

    override fun history(): Flow<List<Sample>> {
        throw UnsupportedOperationException("samples wait for the store's Room ticket")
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
