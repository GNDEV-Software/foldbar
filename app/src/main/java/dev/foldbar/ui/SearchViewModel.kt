package dev.foldbar.ui

import dev.foldbar.core.search.Ranker
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.search.OpenOutcome
import dev.foldbar.search.SearchSource
import dev.foldbar.search.UsageStoreApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val permissionRows: List<Source> = emptyList(),
    val message: String? = null,
    val finished: Boolean = false,
)

class SearchViewModel(
    private val sources: List<SearchSource>,
    private val usage: UsageStoreApi,
    private val open: (Target) -> OpenOutcome,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) {
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        onQuery("")
    }

    fun onQuery(text: String) {
        searchJob?.cancel()
        val query = text.trim()
        if (query.isEmpty()) {
            _state.update { it.copy(query = text, results = usage.recent(RECENT_LIMIT), message = null) }
            return
        }
        _state.update { it.copy(query = text, message = null) }
        // Sources run concurrently; whatever returns first is shown first, slower ones merge in.
        searchJob = scope.launch {
            val found = mutableListOf<SearchResult>()
            fun publish() = _state.update { it.copy(results = Ranker.rank(found, usage::count)) }
            sources.filter { query.length >= it.minQueryLength }.map { source ->
                launch {
                    val part = try {
                        source.search(query)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList() // one broken source must not take the others down
                    }
                    found += part
                    publish()
                }
            }.joinAll()
            publish()
        }
    }

    fun onSubmit() {
        _state.value.results.firstOrNull()?.let(::onTap)
    }

    fun onTap(result: SearchResult) {
        when (val outcome = open(result.target)) {
            OpenOutcome.Opened -> {
                usage.bump(result)
                _state.update { it.copy(finished = true) }
            }
            is OpenOutcome.Failed -> {
                usage.forget(result.key)
                _state.update { s -> s.copy(message = outcome.message, results = s.results.filter { it.key != result.key }) }
            }
        }
    }

    fun cancel() {
        searchJob?.cancel()
    }

    private companion object {
        const val RECENT_LIMIT = 8
    }
}
