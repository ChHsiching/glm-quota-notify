package io.github.chhsiching.glmquotanotify

import android.app.Application
import android.content.pm.ApplicationInfo
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The key never leaves the phone (ticket #4): no backup carries the store.
 * The manifest switches backups off outright, and the extraction rules and
 * the legacy full-backup rules still name the store's file as excluded, so a
 * future turn of the flag cannot silently take the key along. This test reads
 * the packaged rules.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BackupRulesTest {

    private val app: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun `backups are switched off and the rules exclude the store`() {
        // android:allowBackup="false": no auto backup, no device transfer
        assertThat(app.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP).isEqualTo(0)

        // the data extraction rules (API 31+): the store's file is excluded
        // from cloud backup and from device transfer
        val extraction = parseRules(R.xml.data_extraction_rules)
        assertThat(extraction.excludes("cloud-backup", "accounts.json")).isTrue()
        assertThat(extraction.excludes("device-transfer", "accounts.json")).isTrue()

        // the legacy full-backup content (API 29-30): the same exclusion
        val legacy = parseRules(R.xml.backup_rules)
        assertThat(legacy.excludes(null, "accounts.json")).isTrue()
    }

    /** The packaged rule XML, walked as (source, path) exclusion pairs; the
     *  legacy file has no wrapping element, its source reads null. */
    private fun parseRules(id: Int): ParsedRules {
        val parser = app.resources.getXml(id)
        val excludes = mutableListOf<Pair<String?, String?>>()
        var source: String? = null
        var event = parser.next()
        while (event != android.content.res.XmlResourceParser.END_DOCUMENT) {
            if (event == android.content.res.XmlResourceParser.START_TAG) {
                when (parser.name) {
                    "cloud-backup" -> source = "cloud-backup"
                    "device-transfer" -> source = "device-transfer"
                    "exclude" -> excludes += source to parser.getAttributeValue(null, "path")
                }
            }
            event = parser.next()
        }
        parser.close()
        return ParsedRules(excludes)
    }

    private class ParsedRules(private val excludes: List<Pair<String?, String?>>) {
        fun excludes(source: String?, path: String): Boolean =
            excludes.any { it.first == source && it.second?.endsWith(path) == true }
    }
}
