package dev.foldbar.core.search

import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FuzzyMatcherTest {
    private fun s(q: String, c: String) = FuzzyMatcher.score(q, c)

    @Test
    fun matchesIgnoringDiacritics() {
        assertNotNull(s("cai dat", "Cài đặt"))
    }

    @Test
    fun matchesSubsequence() {
        assertNotNull(s("zl", "Zalo"))
    }

    @Test
    fun rejectsWhenLettersMissing() {
        assertNull(s("xyz", "Zalo"))
    }

    @Test
    fun contiguousBeatsScattered() {
        assertTrue(s("za", "Zalo")!! > s("zl", "Zalo")!!)
    }

    @Test
    fun prefixBeatsInner() {
        assertTrue(s("set", "Settings")!! > s("set", "Reset")!!)
    }

    @Test
    fun wordStartsInOrderBeatScattered() {
        assertTrue(s("tb", "Thông báo")!! > s("tb", "Bluetooth bật")!!)
    }

    @Test
    fun exactBeatsLonger() {
        assertTrue(s("zalo", "Zalo")!! > s("zalo", "Zalo Pay")!!)
    }

    @Test
    fun queryWithoutLettersOrDigitsNeverMatches() {
        for (q in listOf("", "   ", "!!!", "🙂", "́")) assertNull(s(q, "Zalo"), "query '$q'")
    }

    @Test
    fun emptyCandidateNeverMatches() {
        assertNull(s("a", ""))
    }
}
