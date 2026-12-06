package dev.foldbar.ui

import dev.foldbar.command.Command
import dev.foldbar.command.CommandPreview
import dev.foldbar.command.CommandRegistry
import dev.foldbar.core.search.Ranker
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.core.text.Normalizer
import dev.foldbar.remind.Reminder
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
import java.time.LocalDateTime

data class SearchState(
    val query: String = "",
    val results: List<SearchResult> = emptyList(),
    val permissionRows: List<Source> = emptyList(),
    val message: String? = null,
    val finished: Boolean = false,
    /** Index in [results] that Enter opens; the first one unless moved. */
    val selected: Int = 0,
    /** Set while a "/command args" line is being typed. */
    val commandPreview: CommandPreview? = null,
    val commandSuggestions: List<Command> = emptyList(),
    /** Upcoming reminders, listed for a bare "/remind". */
    val reminders: List<Reminder> = emptyList(),
)

class SearchViewModel(
    private val sources: List<SearchSource>,
    private val usage: UsageStoreApi,
    private val open: (Target) -> OpenOutcome,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val commands: CommandRegistry = CommandRegistry(emptyList()),
    private val reminders: () -> List<Reminder> = { emptyList() },
    private val now: () -> LocalDateTime = LocalDateTime::now,
) {
    private val _state = MutableStateFlow(SearchState())
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var searchJob: Job? = null

    init {
        onQuery("")
    }

    fun onQuery(text: String) {
        searchJob?.cancel()
        _state.update { it.copy(selected = 0) }
        if (commands.isCommandInput(text)) {
            showCommand(text)
            return
        }
        _state.update { it.copy(commandPreview = null, commandSuggestions = emptyList(), reminders = emptyList()) }
        val query = text.trim()
        if (query.isEmpty()) {
            _state.update {
                it.copy(query = text, results = usage.recent(RECENT_LIMIT), message = null, permissionRows = emptyList())
            }
            return
        }
        if (Normalizer.normalize(query).none { it.isLetterOrDigit() }) {
            // only punctuation, emoji or stray marks: nothing to look for
            _state.update { it.copy(query = text, results = emptyList(), message = null, permissionRows = emptyList()) }
            return
        }
        val eligible = sources.filter { query.length >= it.minQueryLength }
        val (blocked, searchable) = eligible.partition { it.missingPermission() != null }
        val denied = blocked.map { it.source }.toMutableList()
        _state.update { it.copy(query = text, message = null, permissionRows = denied.toList()) }
        // Sources run concurrently; whatever returns first is shown first, slower ones merge in.
        searchJob = scope.launch {
            val found = mutableListOf<SearchResult>()
            // Apps rank first, so nothing is shown until the app source has answered: otherwise a fast
            // Enter right after opening could land on a setting that is about to be pushed down.
            var appsAnswered = searchable.none { it.source == Source.APP }
            fun publish() = _state.update {
                if (!appsAnswered) return@update it
                val ranked = Ranker.rank(found, usage::count)
                it.copy(results = ranked, permissionRows = denied.sorted(), selected = clamp(it.selected, ranked.size))
            }
            searchable.map { source ->
                launch {
                    val part = try {
                        source.search(query)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: SecurityException) {
                        denied += source.source // permission revoked while the panel was open
                        emptyList()
                    } catch (e: Exception) {
                        emptyList() // one broken source must not take the others down
                    }
                    found += part
                    if (source.source == Source.APP) appsAnswered = true
                    publish()
                }
            }.joinAll()
            publish()
        }
    }

    /** Run the current query again, e.g. after a permission was granted. */
    fun refresh() = onQuery(_state.value.query)

    fun showMessage(text: String?) = _state.update { it.copy(message = text) }

    /** A line starting with "/" is a command: no source is searched while it is being typed. */
    private fun showCommand(text: String) {
        val resolved = commands.resolve(text)
        val args = resolved?.second.orEmpty()
        _state.update {
            it.copy(
                query = text,
                results = emptyList(),
                permissionRows = emptyList(),
                message = null,
                commandSuggestions = if (resolved == null) commands.suggestions(text) else emptyList(),
                commandPreview = resolved?.first?.takeIf { args.isNotEmpty() || !it.needsArgs }?.preview(args, now()),
                reminders = if (resolved?.first?.name == "remind" && args.isEmpty()) {
                    reminders().sortedBy { r -> r.atEpochMillis }
                } else emptyList(),
            )
        }
    }

    fun onSubmit() {
        val text = _state.value.query
        if (commands.isCommandInput(text)) {
            val (command, args) = commands.resolve(text)
                // a half-typed name: Enter finishes it, as tapping the first suggestion would
                ?: return commands.suggestions(text).firstOrNull()?.let { onQuery("/${it.name} ") } ?: Unit
            if ((args.isNotEmpty() || !command.needsArgs) && command.run(args, now())) _state.update { it.copy(finished = true) }
            return
        }
        _state.value.run { results.getOrNull(selected) }?.let(::onTap)
    }

    /** Move the selection up (-1) or down (+1), staying inside the list. */
    fun onMove(delta: Int) = _state.update { it.copy(selected = clamp(it.selected + delta, it.results.size)) }

    private fun clamp(index: Int, size: Int) = index.coerceIn(0, maxOf(size - 1, 0))

    fun onTap(result: SearchResult) {
        when (val outcome = open(result.target)) {
            OpenOutcome.Opened -> {
                usage.bump(result)
                _state.update { it.copy(finished = true) }
            }
            is OpenOutcome.Failed -> {
                usage.forget(result.key)
                _state.update { s ->
                    val left = s.results.filter { it.key != result.key }
                    s.copy(message = outcome.message, results = left, selected = clamp(s.selected, left.size))
                }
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
