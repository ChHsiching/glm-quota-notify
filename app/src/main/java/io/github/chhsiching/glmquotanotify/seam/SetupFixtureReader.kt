package io.github.chhsiching.glmquotanotify.seam

import android.content.res.AssetManager
import io.github.chhsiching.glmquotanotify.setup.SetupStatus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The same Setup fixtures drive the device preview and the JVM screen tests. */
object SetupFixtureReader {
    fun readResource(name: String): SetupStatus {
        val source = SetupFixtureReader::class.java.getResourceAsStream("/setup-states.json")
            ?.bufferedReader()?.use { it.readText() } ?: error("missing Setup fixtures")
        return parse(source, name)
    }

    fun readAsset(assets: AssetManager, name: String): SetupStatus =
        parse(assets.open("setup-states.json").bufferedReader().use { it.readText() }, name)

    private fun parse(source: String, name: String): SetupStatus {
        val fields = Json.parseToJsonElement(source).jsonObject.getValue(name).jsonObject
        fun value(key: String) = fields.getValue(key).jsonPrimitive.boolean
        return SetupStatus(value("notificationsAllowed"), value("batteryExempt"),
            value("exactAlarmAllowed"), value("vendorSettingsApplicable"))
    }
}
