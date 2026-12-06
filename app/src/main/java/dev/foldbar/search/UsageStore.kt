package dev.foldbar.search

import android.content.Context
import dev.foldbar.core.search.SearchResult
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

interface UsageStoreApi {
    fun count(key: String): Int
    fun bump(result: SearchResult)
    fun recent(limit: Int): List<SearchResult>

    /** Drop a result whose target no longer exists. */
    fun forget(key: String) {}
}

/** Open counts and the recently opened list, kept in SharedPreferences. */
class UsageStore(context: Context) : UsageStoreApi {
    private val prefs = context.applicationContext.getSharedPreferences("usage", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(SearchResult.serializer())

    override fun count(key: String): Int = prefs.getInt(COUNT + key, 0)

    override fun bump(result: SearchResult) {
        val updated = (listOf(result) + readRecents().filter { it.key != result.key }).take(MAX_RECENT)
        recents = updated
        prefs.edit()
            .putInt(COUNT + result.key, count(result.key) + 1)
            .putString(RECENT, json.encodeToString(listSerializer, updated))
            .apply()
    }

    /**
     * Settings pages are labelled again in the app's current language: a recent entry keeps the words
     * it was saved with, which may be the other language (or an old two-language subtitle).
     */
    override fun recent(limit: Int): List<SearchResult> = readRecents().take(limit).map { r ->
        if (r.source != dev.foldbar.core.search.Source.SETTING) return@map r
        val entry = SettingsCatalog.entries.firstOrNull { "setting:${it.id}" == r.key } ?: return@map r
        SettingsCatalog.result(entry, r.score, english = dev.foldbar.core.text.Lang.english)
    }

    override fun forget(key: String) {
        val updated = readRecents().filter { it.key != key }
        recents = updated
        prefs.edit()
            .remove(COUNT + key)
            .putString(RECENT, json.encodeToString(listSerializer, updated))
            .apply()
    }

    // decoded once and kept; every write goes through this store, so the copy stays current
    @Volatile private var recents: List<SearchResult>? = null

    private fun readRecents(): List<SearchResult> = recents ?: try {
        prefs.getString(RECENT, null)?.let { json.decodeFromString(listSerializer, it) } ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }.also { recents = it }

    private companion object {
        const val COUNT = "count:"
        const val RECENT = "recent"
        const val MAX_RECENT = 20
    }
}
