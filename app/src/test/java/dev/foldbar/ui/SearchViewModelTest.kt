package dev.foldbar.ui

import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import dev.foldbar.search.OpenOutcome
import dev.foldbar.search.SearchSource
import dev.foldbar.search.UsageStoreApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal fun result(key: String, title: String, source: Source = Source.APP, score: Int = 50) =
    SearchResult(key, source, title, null, score, Target.App(key, "Main"))

internal class FakeSource(
    override val source: Source,
    override val minQueryLength: Int = 1,
    var permission: String? = null,
    private val block: suspend (String) -> List<SearchResult>,
) : SearchSource {
    val queries = mutableListOf<String>()
    override fun missingPermission(): String? = permission
    override suspend fun search(query: String): List<SearchResult> {
        queries += query
        return block(query)
    }
}

internal class FakeUsage(private val recents: List<SearchResult> = emptyList()) : UsageStoreApi {
    val bumped = mutableListOf<String>()
    override fun count(key: String) = 0
    override fun bump(result: SearchResult) { bumped += result.key }
    override fun recent(limit: Int) = recents.take(limit)
}

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val zalo = result("app:zalo", "Zalo")
    private val opened = mutableListOf<Target>()

    private fun TestScope.vm(
        sources: List<SearchSource>,
        usage: UsageStoreApi = FakeUsage(),
        open: (Target) -> OpenOutcome = { opened += it; OpenOutcome.Opened },
    ) = SearchViewModel(sources, usage, open, CoroutineScope(UnconfinedTestDispatcher(testScheduler)))

    @Test
    fun typingShowsMatchingResults() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }))
        vm.onQuery("za")
        assertEquals("Zalo", vm.state.value.results.first().title)
    }

    @Test
    fun throwingSourceIsSkipped() = runTest {
        val vm = vm(listOf(
            FakeSource(Source.CONTACT) { error("boom") },
            FakeSource(Source.APP) { listOf(zalo) },
        ))
        vm.onQuery("za")
        assertEquals(listOf("app:zalo"), vm.state.value.results.map { it.key })
    }

    @Test
    fun sourceBelowMinQueryLengthIsNotCalled() = runTest {
        val slow = FakeSource(Source.CONTACT, minQueryLength = 2) { emptyList() }
        val vm = vm(listOf(slow))
        vm.onQuery("z")
        assertTrue(slow.queries.isEmpty())
        vm.onQuery("za")
        assertEquals(listOf("za"), slow.queries)
    }

    @Test
    fun emptyQueryShowsRecents() = runTest {
        val recents = (1..10).map { result("app:$it", "App $it") }
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }), FakeUsage(recents))
        vm.onQuery("")
        assertEquals(recents.take(8), vm.state.value.results)
    }

    @Test
    fun submitOpensFirstResultBumpsUsageAndFinishes() = runTest {
        val usage = FakeUsage()
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }), usage)
        vm.onQuery("za")
        vm.onSubmit()
        assertEquals(listOf(zalo.target), opened)
        assertEquals(listOf("app:zalo"), usage.bumped)
        assertTrue(vm.state.value.finished)
    }

    @Test
    fun failedOpenShowsMessageAndRemovesTheRow() = runTest {
        val other = result("app:other", "Zalo Pay", score = 10)
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo, other) }), open = { OpenOutcome.Failed("Không mở được") })
        vm.onQuery("za")
        vm.onSubmit()
        val s = vm.state.value
        assertEquals("Không mở được", s.message)
        assertEquals(listOf("app:other"), s.results.map { it.key })
        assertFalse(s.finished)
    }

    @Test
    fun sourceMissingPermissionIsNotSearchedAndListed() = runTest {
        val contacts = FakeSource(Source.CONTACT, permission = "android.permission.READ_CONTACTS") { listOf(result("c", "Zach", Source.CONTACT)) }
        val vm = vm(listOf(contacts, FakeSource(Source.APP) { listOf(zalo) }))
        vm.onQuery("za")
        assertTrue(contacts.queries.isEmpty())
        assertEquals(listOf(Source.CONTACT), vm.state.value.permissionRows)
        assertEquals(listOf("app:zalo"), vm.state.value.results.map { it.key })
    }

    @Test
    fun securityExceptionBecomesPermissionRow() = runTest {
        val vm = vm(listOf(
            FakeSource(Source.MESSAGE) { throw SecurityException("revoked") },
            FakeSource(Source.APP) { listOf(zalo) },
        ))
        vm.onQuery("za")
        assertEquals(listOf(Source.MESSAGE), vm.state.value.permissionRows)
        assertEquals(listOf("app:zalo"), vm.state.value.results.map { it.key })
    }

    @Test
    fun permissionRowDisappearsOnceGranted() = runTest {
        val contacts = FakeSource(Source.CONTACT, permission = "android.permission.READ_CONTACTS") { emptyList() }
        val vm = vm(listOf(contacts))
        vm.onQuery("za")
        contacts.permission = null
        vm.onQuery("zal")
        assertTrue(vm.state.value.permissionRows.isEmpty())
    }
}
