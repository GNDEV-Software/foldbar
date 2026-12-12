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
import kotlinx.coroutines.delay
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
    /** When a search finds exactly one app and nothing else, open it without waiting for Enter. */
    private val autoLaunchSingle: Boolean = false,
    /** How long that waits; a key press in the meantime cancels it. */
    private val autoLaunchDelayMs: Long = AUTO_LAUNCH_DELAY_MS,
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
        // Arithmetic gets its answer at once, at the top; the web search row comes next.
        val calc = calculation(query)
        searchJob = scope.launch {
            val found = mutableListOf<SearchResult>()
            var allAnswered = false
            // Apps rank first, so nothing is shown until the app source has answered: otherwise a fast
            // Enter right after opening could land on a setting that is about to be pushed down.
            var appsAnswered = searchable.none { it.source == Source.APP }
            // Online sources (translation) can take a while; the lone-app check does not wait for them.
            var localPending = searchable.count { !it.online }
            var launchScheduled = false
            fun publish() = _state.update {
                if (!appsAnswered) return@update it
                val ranked = Ranker.rank(found, usage::count)
                // Searching the web is offered for arithmetic, and for a search that found nothing once
                // every source has answered (not before, or it would flash up and vanish).
                // A translation alone does not count as found: the web row still comes once the phone has answered.
                val web = webSearch(query).takeIf {
                    calc != null || ((allAnswered || localPending == 0) && ranked.none { r -> r.source.searchable })
                }
                val rows = listOfNotNull(calc) + listOfNotNull(web) + ranked
                it.copy(results = rows, permissionRows = denied.sorted(), selected = clamp(it.selected, rows.size))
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
                    if (!source.online) localPending--
                    publish()
                    if (!launchScheduled && localPending == 0 && autoLaunchSingle && calc == null) {
                        launchScheduled = true
                        loneApp(query, found)?.let { app ->
                            launch {
                                // a short pause: the next key press cancels this along with the search
                                delay(autoLaunchDelayMs)
                                if (_state.value.query == text) onTap(app)
                            }
                        }
                    }
                }
            }.joinAll()
            allAnswered = true
            publish()
        }
    }

    /** The one app a search found, when it found nothing else on the phone. */
    private fun loneApp(query: String, found: List<SearchResult>): SearchResult? {
        if (query.length < AUTO_LAUNCH_MIN_LENGTH) return null
        val onPhone = found.filter { it.source.searchable }.distinctBy { it.key }
        return onPhone.singleOrNull()?.takeIf { it.source == Source.APP && !it.disabled }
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
                // rows made from the query itself are not things to come back to
                if (result.source.searchable) usage.bump(result)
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

    private fun webSearch(query: String) = SearchResult(
        key = "web:$query",
        source = Source.WEB,
        title = query,
        subtitle = dev.foldbar.core.text.tr("Tìm trên web", "Search the web"),
        score = 0,
        target = Target.WebSearch(query),
    )

    /** The answer row, when the query is arithmetic: an operator between numbers, not a bare number. */
    private fun calculation(query: String): SearchResult? {
        if (!query.any { it.isDigit() } || query.drop(1).none { it in OPERATORS }) return null
        val value = dev.foldbar.core.calc.Calculator.evaluate(query) ?: return null
        val answer = dev.foldbar.core.calc.Calculator.format(value)
        return SearchResult(
            key = "calc:$query",
            source = Source.CALC,
            title = answer,
            subtitle = "$query =",
            score = 0,
            target = Target.Calculation(query, answer),
        )
    }

    private companion object {
        const val RECENT_LIMIT = 8
        const val AUTO_LAUNCH_MIN_LENGTH = 2
        const val AUTO_LAUNCH_DELAY_MS = 350L
        const val OPERATORS = "+-*/x×÷^%"
    }
}
