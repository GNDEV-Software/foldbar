package dev.foldbar.core.search

import dev.foldbar.core.search.Source.APP
import dev.foldbar.core.search.Source.CONTACT
import dev.foldbar.core.search.Source.FILE
import dev.foldbar.core.search.Source.MESSAGE
import dev.foldbar.core.search.Source.SETTING
import kotlin.test.Test
import kotlin.test.assertEquals

class RankerTest {
    private fun r(key: String, source: Source, score: Int) =
        SearchResult(key, source, key, null, score, Target.App(key, "Main"))

    @Test
    fun higherScoreFirst() {
        assertEquals(listOf("b", "a"), Ranker.rank(listOf(r("a", APP, 10), r("b", APP, 20)), { 0 }).map { it.key })
    }

    @Test
    fun equalScoreFallsBackToSourcePriority() {
        val input = listOf(r("msg", MESSAGE, 10), r("file", FILE, 10), r("con", CONTACT, 10), r("set", SETTING, 10), r("app", APP, 10))
        assertEquals(listOf("app", "set", "con", "file", "msg"), Ranker.rank(input, { 0 }).map { it.key })
    }

    @Test
    fun usageBoostsFiveperOpen() {
        assertEquals("a", Ranker.rank(listOf(r("a", APP, 10), r("b", APP, 20)), { if (it == "a") 3 else 0 }).first().key)
    }

    @Test
    fun usageBoostIsCappedAtTenOpens() {
        assertEquals("b", Ranker.rank(listOf(r("a", APP, 10), r("b", APP, 70)), { if (it == "a") 999 else 0 }).first().key)
    }

    @Test
    fun perSourceCapKeepsBestOfEachSource() {
        val six = (1..6).map { r("m$it", MESSAGE, it) }
        assertEquals(listOf("m6", "m5", "m4", "m3"), Ranker.rank(six, { 0 }, perSourceLimit = 4).map { it.key })
    }

    @Test
    fun duplicateKeysCollapseToBest() {
        val out = Ranker.rank(listOf(r("a", APP, 1), r("a", APP, 9)), { 0 })
        assertEquals(1, out.size)
        assertEquals(9, out.single().score)
    }

    @Test
    fun appsComeBeforeEveryOtherSourceEvenWithALowerScore() {
        val input = listOf(r("set", SETTING, 90), r("con", CONTACT, 80), r("app", APP, 10))
        assertEquals(listOf("app", "set", "con"), Ranker.rank(input, { 0 }).map { it.key })
    }

    @Test
    fun amongAppsTheMoreUsedOneComesFirst() {
        val input = listOf(r("rare", APP, 30), r("daily", APP, 20), r("set", SETTING, 99))
        assertEquals(listOf("daily", "rare", "set"), Ranker.rank(input, { if (it == "daily") 4 else 0 }).map { it.key })
    }

    @Test
    fun beyondTheBoostCapTheMoreOpenedAppStillComesFirst() {
        val input = listOf(r("a", APP, 20), r("b", APP, 20))
        assertEquals(listOf("b", "a"), Ranker.rank(input, { if (it == "b") 50 else 30 }).map { it.key })
    }
}
