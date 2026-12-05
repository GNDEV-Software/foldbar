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
        val recents = listOf(result) + readRecents().filter { it.key != result.key }
        prefs.edit()
            .putInt(COUNT + result.key, count(result.key) + 1)
            .putString(RECENT, json.encodeToString(listSerializer, recents.take(MAX_RECENT)))
            .apply()
    }

    override fun recent(limit: Int): List<SearchResult> = readRecents().take(limit)

    override fun forget(key: String) {
        prefs.edit()
            .remove(COUNT + key)
            .putString(RECENT, json.encodeToString(listSerializer, readRecents().filter { it.key != key }))
            .apply()
    }

    private fun readRecents(): List<SearchResult> = try {
        prefs.getString(RECENT, null)?.let { json.decodeFromString(listSerializer, it) } ?: emptyList()
    } catch (e: Exception) {
        emptyList()
    }

    private companion object {
        const val COUNT = "count:"
        const val RECENT = "recent"
        const val MAX_RECENT = 20
    }
}
