package dev.foldbar.search

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SqlLikeTest {
    @Test
    fun markableLettersBecomeSingleCharWildcards() {
        assertEquals("%b__ c__%", SqlLike.pattern("Báo cáo"))
    }

    @Test
    fun likeMetacharactersAreEscaped() {
        assertEquals("%100\\%\\_x%", SqlLike.pattern("100%_x"))
    }

    @Test
    fun matchesIgnoresDiacriticsAndCase() {
        assertTrue(SqlLike.matches("bao cao", "Báo Cáo Quý 4.pdf"))
        assertFalse(SqlLike.matches("bao cao", "bia cua.pdf"))
    }

    @Test
    fun aQueryThatNormalisesToNothingMatchesNothing() {
        assertFalse(SqlLike.matches("\u0301\u0303", "abc"))
        assertFalse(SqlLike.matches("  ", "abc"))
    }
}
