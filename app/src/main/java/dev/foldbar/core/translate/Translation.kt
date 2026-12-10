package dev.foldbar.core.translate

import dev.foldbar.core.text.Normalizer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray

/** One answer from the translation service. */
data class Translated(val text: String, val from: String, val to: String)

/** Pure rules of the Translate connector, kept apart from the network so they can be tested. */
object Translation {
    const val MIN_LENGTH = 3
    private const val MAX_LENGTH = 500

    /** Worth a round trip: a few characters with at least one letter, not a command or a bare number. */
    fun worthTranslating(query: String): Boolean {
        val q = query.trim()
        return q.length in MIN_LENGTH..MAX_LENGTH && !q.startsWith("/") && q.any { it.isLetter() }
    }

    /**
     * The language to translate into: the interface language ([primary]); when the text already is in
     * that language, the other one of Vietnamese and English.
     */
    fun targetFor(primary: String, detected: String?): String =
        if (detected != null && detected.substringBefore('-') == primary) other(primary) else primary

    fun other(lang: String) = if (lang == "vi") "en" else "vi"

    /** A translation that only repeats the query (a name, a brand) is no answer. */
    fun isEcho(query: String, translated: String): Boolean =
        Normalizer.normalize(query).filter { it.isLetterOrDigit() } == Normalizer.normalize(translated).filter { it.isLetterOrDigit() }

    /**
     * Reads Google Translate's "gtx" answer: `[[["Xin chào","Hello",...],...],null,"en",...]`.
     * The sentences come in pieces at [0][i][0]; the detected language is at [2].
     */
    fun parse(body: String, to: String): Translated? = runCatching {
        val root = Json.parseToJsonElement(body).jsonArray
        val pieces = root[0] as? JsonArray ?: return null
        val text = pieces.mapNotNull { (it as? JsonArray)?.getOrNull(0) as? JsonPrimitive }
            .mapNotNull { it.contentOrNull }
            .joinToString("")
            .trim()
        val from = (root.getOrNull(2) as? JsonPrimitive)?.contentOrNull ?: "auto"
        text.takeIf { it.isNotEmpty() }?.let { Translated(it, from, to) }
    }.getOrNull()

    /** "vi" → "Tiếng Việt"-style short names for the row's subtitle. */
    fun languageName(code: String, english: Boolean): String = when (code.substringBefore('-')) {
        "vi" -> if (english) "Vietnamese" else "Tiếng Việt"
        "en" -> if (english) "English" else "Tiếng Anh"
        "de" -> if (english) "German" else "Tiếng Đức"
        "fr" -> if (english) "French" else "Tiếng Pháp"
        "ja" -> if (english) "Japanese" else "Tiếng Nhật"
        "ko" -> if (english) "Korean" else "Tiếng Hàn"
        "zh", "zh-CN", "zh-TW" -> if (english) "Chinese" else "Tiếng Trung"
        "es" -> if (english) "Spanish" else "Tiếng Tây Ban Nha"
        "th" -> if (english) "Thai" else "Tiếng Thái"
        else -> code
    }
}
