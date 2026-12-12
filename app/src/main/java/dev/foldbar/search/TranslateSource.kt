package dev.foldbar.search

import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.core.text.Lang
import dev.foldbar.core.text.tr
import dev.foldbar.core.translate.Translated
import dev.foldbar.core.translate.Translation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * The Translate connector: what is typed, translated by Google Translate into the interface language
 * (or, for text already in it, between Vietnamese and English). Off unless the owner turns it on,
 * because every search then leaves the phone.
 */
class TranslateSource(
    /** Fetches the service's answer for (text, target language); null on any failure. */
    private val fetch: suspend (String, String) -> String? = ::download,
    private val pauseMs: Long = PAUSE_MS,
) : SearchSource {
    override val source = Source.TRANSLATE
    override val minQueryLength = Translation.MIN_LENGTH
    override val online = true
    override fun missingPermission(): String? = null

    override suspend fun search(query: String): List<SearchResult> {
        if (!Translation.worthTranslating(query)) return emptyList()
        delay(pauseMs) // typing on cancels the search, so only a pause in typing reaches the network
        val primary = if (Lang.english) "en" else "vi"
        val first = translate(query, primary) ?: return emptyList()
        val answer = Translation.targetFor(primary, first.from).let { to ->
            if (to == primary) first else translate(query, to)?.copy(from = first.from) ?: return emptyList()
        }
        if (Translation.isEcho(query, answer.text)) return emptyList()
        val from = Translation.languageName(answer.from, Lang.english)
        val to = Translation.languageName(answer.to, Lang.english)
        return listOf(
            SearchResult(
                key = "translate:$query",
                source = Source.TRANSLATE,
                title = answer.text,
                subtitle = "$from → $to · " + tr("Enter để chép", "Enter to copy"),
                score = 0,
                target = Target.Translation(query, answer.text, answer.from, answer.to),
            ),
        )
    }

    private suspend fun translate(text: String, to: String): Translated? =
        fetch(text, to)?.let { Translation.parse(it, to) }

    companion object {
        const val PAUSE_MS = 400L
        private const val TIMEOUT_MS = 4_000
        private const val USER_AGENT = "Foldbar"

        suspend fun download(text: String, to: String): String? = withContext(Dispatchers.IO) {
            runCatching {
                val url = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&dt=t" +
                    "&tl=" + to + "&q=" + URLEncoder.encode(text, "UTF-8")
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = TIMEOUT_MS
                connection.readTimeout = TIMEOUT_MS
                // Android's default agent ("Dalvik/2.1.0 …") is sent to a captcha page instead of an answer
                connection.setRequestProperty("User-Agent", USER_AGENT)
                try {
                    if (connection.responseCode != 200) null
                    else connection.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    connection.disconnect()
                }
            }.getOrNull()
        }
    }
}
