package dev.foldbar.search

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.core.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.CancellationSignal
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job

/** SMS conversations, matched on message text, number, or the sender's contact name. */
class MessageSource(context: Context, private val contacts: ContactSource) : SearchSource {
    private val app = context.applicationContext
    override val source = Source.MESSAGE
    override val minQueryLength = 2

    override fun missingPermission(): String? =
        Manifest.permission.READ_SMS.takeIf { app.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    override suspend fun search(query: String): List<SearchResult> {
        val tails = contacts.numberTailsMatching(query)
        val rows = withContext(Dispatchers.IO) {
            // A newer keystroke cancels this search: stop SQLite too, not only the coroutine.
            val signal = CancellationSignal()
            val stop = coroutineContext.job.invokeOnCompletion { signal.cancel() }
            try { queryProvider(query, tails, signal) { ensureActive() } } finally { stop.dispose() }
        }

        // One result per conversation: rows arrive newest first, so the first per thread wins.
        return rows.distinctBy { it.threadId }.take(MAX_RESULTS).map { row ->
            val name = contacts.nameFor(row.address)
            val inBody = SqlLike.matches(query, row.body)
            SearchResult(
                key = "sms:${row.address}",
                source = Source.MESSAGE,
                title = name ?: row.address,
                subtitle = snippet(row.body, query),
                score = if (inBody) BODY_SCORE else SENDER_SCORE,
                target = Target.Conversation(row.address),
            )
        }
    }

    private data class Row(val threadId: Long, val address: String, val body: String)

    private fun queryProvider(query: String, tails: List<String>, signal: CancellationSignal, checkActive: () -> Unit): List<Row> {
        val like = SqlLike.pattern(query)
        val selection = StringBuilder("(${Telephony.Sms.BODY} LIKE ? ESCAPE '\\' OR ${Telephony.Sms.ADDRESS} LIKE ? ESCAPE '\\'")
        val args = mutableListOf(like, like)
        for (tail in tails) {
            selection.append(" OR ${Telephony.Sms.ADDRESS} LIKE ?")
            args += "%$tail"
        }
        selection.append(")")

        val cols = arrayOf(Telephony.Sms.THREAD_ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY)
        val out = ArrayList<Row>()
        app.contentResolver.query(
            Telephony.Sms.CONTENT_URI, cols, selection.toString(), args.toTypedArray(),
            "${Telephony.Sms.DATE} DESC",
            signal,
        )?.use { c ->
            // The LIKE pattern over-matches, so walk newest-first until enough real hits are found.
            var scanned = 0
            while (c.moveToNext() && out.size < MAX_HITS && scanned++ < SCAN_CAP) {
                checkActive()
                val address = c.getString(1) ?: continue
                val body = c.getString(2).orEmpty()
                val senderHit = SqlLike.matches(query, address) || tails.any { ContactSource.digitsOf(address).endsWith(it) }
                // the LIKE pattern over-matches; keep only real hits
                if (senderHit || SqlLike.matches(query, body)) out += Row(c.getLong(0), address, body)
            }
        }
        return out
    }

    private fun snippet(body: String, query: String): String {
        val flat = body.replace('\n', ' ')
        val at = Normalizer.normalize(flat).indexOf(Normalizer.normalize(query))
        val start = (at - SNIPPET_LEAD).coerceIn(0, flat.length)
        val text = flat.substring(start).take(SNIPPET_LENGTH)
        return if (start > 0) "…$text" else text
    }

    private companion object {
        const val SCAN_CAP = 5_000
        const val MAX_HITS = 200
        const val MAX_RESULTS = 20
        const val BODY_SCORE = 30
        const val SENDER_SCORE = 35
        const val SNIPPET_LEAD = 20
        const val SNIPPET_LENGTH = 90
    }
}
