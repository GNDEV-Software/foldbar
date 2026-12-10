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
        val a = parts(candidate) ?: return false
        val b = parts(current) ?: return true
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** "v1.2.3-beta" → [1, 2, 3]; null when there is no number at the front. */
    private fun parts(version: String): List<Int>? {
        val core = version.trim().removePrefix("v").removePrefix("V").takeWhile { it.isDigit() || it == '.' }
        return core.split('.').filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: return null }.takeIf { it.isNotEmpty() }
    }
}
