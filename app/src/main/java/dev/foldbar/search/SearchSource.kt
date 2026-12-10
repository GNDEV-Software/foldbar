package dev.foldbar.search

import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source

interface SearchSource {
    val source: Source

    /** 1 for in-memory sources, 2 for sources that query a content provider. */
    val minQueryLength: Int

    /** Null when granted, else the Android permission name the source needs. */
    fun missingPermission(): String?

    /** Asks a server on the internet; a lone-app launch does not wait for it. */
    val online: Boolean get() = false

    suspend fun search(query: String): List<SearchResult>
}
