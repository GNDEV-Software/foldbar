package dev.foldbar.core.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** A published GitHub release that carries an APK. */
data class Release(
    val version: String,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val pageUrl: String,
)

object Releases {
    /** GitHub's "latest release" answer, or null when it is not one or has no APK attached. */
    fun parse(body: String): Release? = runCatching {
        val root = Json.parseToJsonElement(body).jsonObject
        fun JsonObject.text(key: String) = this[key]?.jsonPrimitive?.contentOrNull
        if (root["draft"]?.jsonPrimitive?.contentOrNull == "true") return null
        if (root["prerelease"]?.jsonPrimitive?.contentOrNull == "true") return null // dev builds are for testing
        val tag = root.text("tag_name") ?: return null
        val apk = root["assets"]?.jsonArray.orEmpty()
            .map { it.jsonObject }
            .firstOrNull { it.text("name").orEmpty().endsWith(".apk", ignoreCase = true) } ?: return null
        Release(
            version = tag.removePrefix("v").removePrefix("V"),
            notes = root.text("body").orEmpty().trim(),
            apkUrl = apk.text("browser_download_url") ?: return null,
            apkSize = apk["size"]?.jsonPrimitive?.longOrNull ?: -1,
            pageUrl = root.text("html_url").orEmpty(),
        )
    }.getOrNull()

    /** True when [candidate] ("0.3.0", "v1.2") is a later version than [current] ("0.2.0"). */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = versionOf(candidate) ?: return false
        val b = versionOf(current) ?: return true
        for (i in 0 until maxOf(a.numbers.size, b.numbers.size)) {
            val x = a.numbers.getOrElse(i) { 0 }
            val y = b.numbers.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        // same numbers: 0.5.0 is later than its own pre-release 0.5.0-dev.3; of two pre-releases, the higher number
        return when {
            a.pre == b.pre -> false
            a.pre == null -> true
            b.pre == null -> false
            else -> a.pre > b.pre
        }
    }

    /** "v1.2.3-dev.4" → numbers [1, 2, 3], pre 4 ("-beta" → 0, none → null); null without a number at the front. */
    private fun versionOf(version: String): Version? {
        val text = version.trim().removePrefix("v").removePrefix("V")
        val core = text.takeWhile { it.isDigit() || it == '.' }
        val numbers = core.split('.').filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: return null }
        if (numbers.isEmpty()) return null
        val suffix = text.removePrefix(core)
        val pre = if (suffix.isEmpty()) null else Regex("""\d+""").findAll(suffix).lastOrNull()?.value?.toIntOrNull() ?: 0
        return Version(numbers, pre)
    }

    private class Version(val numbers: List<Int>, val pre: Int?)
}
