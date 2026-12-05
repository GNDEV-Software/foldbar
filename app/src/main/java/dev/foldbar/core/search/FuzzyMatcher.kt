package dev.foldbar.core.search

import dev.foldbar.core.text.Normalizer

/** Diacritic-insensitive subsequence matcher. Higher score = better; null = no match. */
object FuzzyMatcher {
    private const val PER_CHAR = 10
    private const val FIRST_CHAR = 15
    private const val WORD_START = 10
    private const val CONSECUTIVE = 8
    private const val UNMATCHED_PENALTY = 1

    fun score(query: String, candidate: String): Int? =
        scoreNormalized(Normalizer.normalize(query), Normalizer.normalize(candidate))

    /** Both arguments already normalised; lets sources normalise their index once. */
    fun scoreNormalized(query: String, candidate: String): Int? {
        val q = query.filter { it.isLetterOrDigit() }
        if (q.isEmpty() || candidate.isEmpty()) return null

        val greedy = matchFrom(q, candidate, 0) ?: return null
        // A contiguous run (preferably at a word start) usually reads better than the greedy pick.
        var best = greedy
        var from = candidate.indexOf(q[0])
        while (from >= 0) {
            if (from == 0 || !candidate[from - 1].isLetterOrDigit()) {
                matchFrom(q, candidate, from)?.let { if (it > best) best = it }
            }
            from = candidate.indexOf(q[0], from + 1)
        }
        return best
    }

    private fun matchFrom(q: String, c: String, start: Int): Int? {
        var score = 0
        var qi = 0
        var last = -2
        var i = start
        while (i < c.length && qi < q.length) {
            if (c[i] == q[qi]) {
                score += PER_CHAR
                if (i == 0) score += FIRST_CHAR
                if (i == 0 || !c[i - 1].isLetterOrDigit()) score += WORD_START
                if (i == last + 1) score += CONSECUTIVE
                last = i
                qi++
            }
            i++
        }
        if (qi < q.length) return null
        return score - (c.length - q.length) * UNMATCHED_PENALTY
    }
}
