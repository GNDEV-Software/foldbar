package dev.foldbar.ui

import dev.foldbar.command.CommandRegistry
import dev.foldbar.command.RemindCommand
import dev.foldbar.core.search.SearchResult
import dev.foldbar.remind.Reminder
import java.time.LocalDateTime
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
        autoLaunch: Boolean = false,
        autoLaunchDelayMs: Long = 350,
    ) = SearchViewModel(
        sources, usage, open, CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        autoLaunchSingle = autoLaunch, autoLaunchDelayMs = autoLaunchDelayMs,
    )

    @Test
    fun aSearchThatFindsNothingOffersToSearchTheWeb() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { emptyList() }))
        vm.onQuery("thời tiết hà nội")
        val rows = vm.state.value.results
        assertEquals(1, rows.size)
        assertEquals(Source.WEB, rows[0].source)
        assertEquals(Target.WebSearch("thời tiết hà nội"), rows[0].target)
    }

    @Test
    fun theWebRowWaitsForSlowSourcesAndStaysOutWhenSomethingMatches() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<List<SearchResult>>()
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }, FakeSource(Source.CONTACT) { gate.await() }))
        vm.onQuery("za")
        assertEquals(listOf("app:zalo"), vm.state.value.results.map { it.key })
        gate.complete(emptyList())
        assertEquals(listOf("app:zalo"), vm.state.value.results.map { it.key })
    }

    @Test
    fun mathShowsTheAnswerFirstAndAWebSearchNext() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { emptyList() }))
        vm.onQuery("12*3+4")
        val rows = vm.state.value.results
        assertEquals(listOf(Source.CALC, Source.WEB), rows.map { it.source })
        assertEquals("40", rows[0].title)
        assertEquals(Target.Calculation("12*3+4", "40"), rows[0].target)
        assertEquals(0, vm.state.value.selected)
    }

    @Test
    fun aPlainNumberIsNotMath() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { emptyList() }))
        vm.onQuery("2026")
        assertEquals(listOf(Source.WEB), vm.state.value.results.map { it.source })
    }

    @Test
    fun webAndMathRowsAreNotKeptInRecents() = runTest {
        val usage = FakeUsage()
        val vm = vm(listOf(FakeSource(Source.APP) { emptyList() }), usage)
        vm.onQuery("2+2")
        vm.state.value.results.forEach { vm.onTap(it) }
        assertTrue(usage.bumped.isEmpty())
        assertEquals(2, opened.size)
    }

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

    private val added = mutableListOf<String>()
    private fun TestScope.commandVm(source: FakeSource, reminders: List<Reminder> = emptyList()) = SearchViewModel(
        listOf(source), FakeUsage(), { OpenOutcome.Opened }, CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        commands = CommandRegistry(listOf(RemindCommand { text, _ -> added += text })),
        reminders = { reminders },
        now = { LocalDateTime.of(2026, 12, 5, 14, 0) },
    )

    @Test
    fun slashInputSearchesNoSourcesAndShowsNoResults() = runTest {
        val source = FakeSource(Source.APP) { listOf(zalo) }
        val vm = commandVm(source)
        vm.onQuery("za")
        vm.onQuery("/re")
        assertEquals(listOf("za"), source.queries)
        assertTrue(vm.state.value.results.isEmpty())
        assertEquals(listOf("remind"), vm.state.value.commandSuggestions.map { it.name })
    }

    @Test
    fun remindWithoutArgumentsListsRemindersSoonestFirst() = runTest {
        val list = listOf(Reminder(2, "b", 200), Reminder(1, "a", 100))
        val vm = commandVm(FakeSource(Source.APP) { emptyList() }, list)
        vm.onQuery("/remind")
        assertEquals(listOf("a", "b"), vm.state.value.reminders.map { it.text })
        vm.onQuery("/remind x mai")
        assertTrue(vm.state.value.reminders.isEmpty())
    }

    @Test
    fun submitRunsARunnableCommandAndFinishes() = runTest {
        val vm = commandVm(FakeSource(Source.APP) { emptyList() })
        vm.onQuery("/remind họp mai 9h")
        assertEquals("Họp", vm.state.value.commandPreview?.title)
        vm.onSubmit()
        assertEquals(listOf("họp"), added)
        assertTrue(vm.state.value.finished)
    }

    @Test
    fun submitWithANonRunnableCommandChangesNothing() = runTest {
        val vm = commandVm(FakeSource(Source.APP) { emptyList() })
        vm.onQuery("/remind mua sữa")
        val before = vm.state.value
        vm.onSubmit()
        assertEquals(before, vm.state.value)
        assertTrue(added.isEmpty())
    }

    @Test
    fun leavingCommandInputClearsCommandState() = runTest {
        val vm = commandVm(FakeSource(Source.APP) { listOf(zalo) })
        vm.onQuery("/remind họp mai 9h")
        vm.onQuery("za")
        assertEquals(null, vm.state.value.commandPreview)
        assertTrue(vm.state.value.commandSuggestions.isEmpty())
    }

    private fun TestScope.threeApps() = vm(listOf(FakeSource(Source.APP) {
        listOf(result("a", "Za", score = 30), result("b", "Zb", score = 20), result("c", "Zc", score = 10))
    }))

    @Test
    fun firstResultIsSelectedByDefault() = runTest {
        val vm = threeApps()
        vm.onQuery("z")
        assertEquals(0, vm.state.value.selected)
    }

    @Test
    fun movingSelectionStaysInsideTheList() = runTest {
        val vm = threeApps()
        vm.onQuery("z")
        vm.onMove(1); vm.onMove(1); vm.onMove(1)
        assertEquals(2, vm.state.value.selected)
        vm.onMove(-1); vm.onMove(-1); vm.onMove(-1)
        assertEquals(0, vm.state.value.selected)
    }

    @Test
    fun submitOpensTheSelectedResult() = runTest {
        val vm = threeApps()
        vm.onQuery("z")
        vm.onMove(1)
        vm.onSubmit()
        assertEquals(listOf<Target>(Target.App("b", "Main")), opened)
    }

    @Test
    fun typingAgainSelectsTheFirstResultAgain() = runTest {
        val vm = threeApps()
        vm.onQuery("z")
        vm.onMove(1)
        vm.onQuery("zz")
        assertEquals(0, vm.state.value.selected)
    }

    @Test
    fun queryWithoutLettersOrDigitsSearchesNothing() = runTest {
        val source = FakeSource(Source.MESSAGE) { listOf(result("m", "x", Source.MESSAGE)) }
        val vm = vm(listOf(source))
        for (q in listOf("!!!", "🙂", "\u0301\u0301", "..")) {
            vm.onQuery(q)
            assertTrue(vm.state.value.results.isEmpty(), "query '$q'")
        }
        assertTrue(source.queries.isEmpty())
    }

    @Test
    fun otherSourcesWaitForTheAppSourceSoEnterNeverOpensASettingFirst() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val apps = FakeSource(Source.APP) { gate.await(); listOf(zalo) }
        val settings = FakeSource(Source.SETTING) { listOf(result("s", "Zoom", Source.SETTING)) }
        val vm = vm(listOf(apps, settings))
        vm.onQuery("z")
        assertTrue(vm.state.value.results.isEmpty())
        gate.complete(Unit)
        assertEquals(listOf("app:zalo", "s"), vm.state.value.results.map { it.key })
    }

    @Test
    fun submitOnAPartialCommandNameCompletesIt() = runTest {
        val vm = commandVm(FakeSource(Source.APP) { emptyList() })
        vm.onQuery("/re")
        vm.onSubmit()
        assertEquals("/remind ", vm.state.value.query)
        assertFalse(vm.state.value.finished)
    }

    @Test
    fun aCommandWithoutArgumentsPreviewsAndRunsBare() = runTest {
        var ran = 0
        val vm = SearchViewModel(
            listOf(FakeSource(Source.APP) { emptyList() }), FakeUsage(), { OpenOutcome.Opened }, CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
            commands = CommandRegistry(listOf(dev.foldbar.command.ActionCommand("flash", { "Đèn pin" }, { "" }) { ran++; true })),
        )
        vm.onQuery("/flash")
        assertEquals("Đèn pin", vm.state.value.commandPreview?.title)
        vm.onSubmit()
        assertEquals(1, ran)
        assertTrue(vm.state.value.finished)
    }

    @Test
    fun aLoneAppOpensByItselfAfterAShortPause() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }, FakeSource(Source.CONTACT) { emptyList() }), autoLaunch = true)
        vm.onQuery("zal")
        assertTrue(opened.isEmpty())
        testScheduler.advanceTimeBy(400)
        assertEquals(listOf<Target>(zalo.target), opened)
        assertTrue(vm.state.value.finished)
    }

    @Test
    fun theLoneAppWaitsAsLongAsConfigured() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }), autoLaunch = true, autoLaunchDelayMs = 1_000)
        vm.onQuery("zal")
        testScheduler.advanceTimeBy(900)
        assertTrue(opened.isEmpty())
        testScheduler.advanceTimeBy(200)
        assertEquals(listOf<Target>(zalo.target), opened)
    }

    @Test
    fun aDelayOfZeroOpensTheLoneAppAtOnce() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }), autoLaunch = true, autoLaunchDelayMs = 0)
        vm.onQuery("zal")
        testScheduler.runCurrent()
        assertEquals(listOf<Target>(zalo.target), opened)
    }

    @Test
    fun typingOnCancelsTheLoneAppLaunch() = runTest {
        val vm = vm(listOf(FakeSource(Source.APP) { q -> if (q == "zal") listOf(zalo) else emptyList() }), autoLaunch = true)
        vm.onQuery("zal")
        testScheduler.advanceTimeBy(100)
        vm.onQuery("zalx")
        testScheduler.advanceTimeBy(1_000)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun noAutoLaunchWithMoreThanOneResultOrASingleLetterOrWhenOff() = runTest {
        val two = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }, FakeSource(Source.SETTING) { listOf(result("set:za", "Zalo settings", Source.SETTING)) }), autoLaunch = true)
        two.onQuery("zal")
        val short = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }), autoLaunch = true)
        short.onQuery("z")
        val off = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }))
        off.onQuery("zal")
        val contact = vm(listOf(FakeSource(Source.CONTACT) { listOf(result("c:an", "An", Source.CONTACT)) }), autoLaunch = true)
        contact.onQuery("an")
        testScheduler.advanceTimeBy(1_000)
        assertTrue(opened.isEmpty())
    }

    @Test
    fun theLoneAppLaunchDoesNotWaitForOnlineSources() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<List<SearchResult>>()
        val online = object : SearchSource {
            override val source = Source.TRANSLATE
            override val minQueryLength = 1
            override val online = true
            override fun missingPermission(): String? = null
            override suspend fun search(query: String) = gate.await()
        }
        val vm = vm(listOf(FakeSource(Source.APP) { listOf(zalo) }, online), autoLaunch = true)
        vm.onQuery("zal")
        testScheduler.advanceTimeBy(400)
        assertEquals(listOf<Target>(zalo.target), opened)
    }
}
