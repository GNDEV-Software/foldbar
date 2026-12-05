package dev.foldbar.search

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import dev.foldbar.core.search.FuzzyMatcher
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.core.text.Normalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Contacts by name (diacritics ignored) or by part of a phone number. */
class ContactSource(context: Context) : SearchSource {
    private val app = context.applicationContext
    override val source = Source.CONTACT
    override val minQueryLength = 2

    data class Entry(val lookupUri: String, val lookupKey: String, val name: String, val normalized: String, val numbers: List<String>)

    @Volatile private var index: List<Entry>? = null
    private var observing = false

    override fun missingPermission(): String? =
        Manifest.permission.READ_CONTACTS.takeIf { app.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    override suspend fun search(query: String): List<SearchResult> {
        val q = Normalizer.normalize(query)
        val digits = digitsOf(query)
        val numberQuery = digits.length >= 2 && query.all { it.isDigit() || it in "+ -()." }
        return entries().mapNotNull { e ->
            val score = if (numberQuery) {
                e.numbers.firstOrNull { it.contains(digits) }?.let { NUMBER_SCORE + digits.length }
            } else {
                FuzzyMatcher.scoreNormalized(q, e.normalized)
            } ?: return@mapNotNull null
            SearchResult(
                key = "contact:${e.lookupKey}",
                source = Source.CONTACT,
                title = e.name,
                subtitle = e.numbers.firstOrNull(),
                score = score,
                target = Target.Contact(e.lookupUri),
            )
        }.sortedByDescending { it.score }.take(MAX_RESULTS)
    }

    /** Display name for a phone number, or null. Returns null when contacts are not readable. */
    suspend fun nameFor(number: String): String? {
        if (missingPermission() != null) return null
        val tail = digitsOf(number).takeLast(TAIL)
        if (tail.length < 6) return null
        return entries().firstOrNull { e -> e.numbers.any { it.endsWith(tail) } }?.name
    }

    /** Number tails of contacts whose name matches, for finding their conversations. */
    suspend fun numberTailsMatching(query: String): List<String> {
        if (missingPermission() != null) return emptyList()
        val q = Normalizer.normalize(query)
        if (q.isEmpty()) return emptyList()
        return entries().filter { it.normalized.contains(q) }.take(5)
            .flatMap { e -> e.numbers.map { it.takeLast(TAIL) } }.filter { it.length >= 6 }
    }

    private suspend fun entries(): List<Entry> = index ?: withContext(Dispatchers.IO) { load().also { index = it } }

    private fun load(): List<Entry> {
        val resolver = app.contentResolver
        if (!observing) {
            observing = true
            resolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, object : ContentObserver(null) {
                override fun onChange(selfChange: Boolean) { index = null }
            })
        }
        val numbers = HashMap<Long, MutableList<String>>()
        resolver.query(Phone.CONTENT_URI, arrayOf(Phone.CONTACT_ID, Phone.NUMBER), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val n = digitsOf(c.getString(1) ?: continue)
                if (n.isNotEmpty()) numbers.getOrPut(c.getLong(0)) { mutableListOf() }.add(n)
            }
        }
        val out = ArrayList<Entry>()
        val cols = arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
        resolver.query(ContactsContract.Contacts.CONTENT_URI, cols, null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                val key = c.getString(1) ?: continue
                val name = c.getString(2) ?: continue
                out += Entry(
                    lookupUri = ContactsContract.Contacts.getLookupUri(id, key).toString(),
                    lookupKey = key,
                    name = name,
                    normalized = Normalizer.normalize(name),
                    numbers = numbers[id].orEmpty().distinct(),
                )
            }
        }
        return out
    }

    companion object {
        private const val NUMBER_SCORE = 40
        private const val MAX_RESULTS = 20
        private const val TAIL = 9

        fun digitsOf(s: String): String = s.filter { it.isDigit() }
    }
}
