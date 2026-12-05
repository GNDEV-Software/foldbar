package dev.foldbar.core.search

object Ranker {
    const val USAGE_WEIGHT = 5
    const val USAGE_CAP = 10

    fun rank(
        results: List<SearchResult>,
        usageCount: (String) -> Int,
        perSourceLimit: Int = 4,
    ): List<SearchResult> {
        class Scored(val result: SearchResult, val boosted: Int, val opens: Int)
        // Apps always lead; then the usage-boosted score; past the boost cap, the more opened one wins.
        val order = compareBy<Scored> { if (it.result.source == Source.APP) 0 else 1 }
            .thenByDescending { it.boosted }
            .thenByDescending { it.opens }
            .thenBy { it.result.source.ordinal }
            .thenBy { it.result.title }
        return results
            .groupBy { it.key }
            .map { (_, same) -> same.maxBy { it.score } }
            .map {
                val opens = usageCount(it.key).coerceAtLeast(0)
                Scored(it, it.score + opens.coerceAtMost(USAGE_CAP) * USAGE_WEIGHT, opens)
            }
            .sortedWith(order)
            .groupBy { it.result.source }
            .flatMap { (_, ofSource) -> ofSource.take(perSourceLimit) }
            .sortedWith(order)
            .map { it.result }
    }
}
