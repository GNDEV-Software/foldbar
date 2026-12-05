package dev.foldbar.core.search

object Ranker {
    const val USAGE_WEIGHT = 5
    const val USAGE_CAP = 10

    fun rank(
        results: List<SearchResult>,
        usageCount: (String) -> Int,
        perSourceLimit: Int = 4,
    ): List<SearchResult> {
        // Apps always lead; within apps and within the rest, the usage-boosted score decides.
        val order = compareBy<Pair<SearchResult, Int>> { if (it.first.source == Source.APP) 0 else 1 }
            .thenByDescending { it.second }
            .thenBy { it.first.source.ordinal }
            .thenBy { it.first.title }
        return results
            .groupBy { it.key }
            .map { (_, same) -> same.maxBy { it.score } }
            .map { it to it.score + usageCount(it.key).coerceIn(0, USAGE_CAP) * USAGE_WEIGHT }
            .sortedWith(order)
            .groupBy { it.first.source }
            .flatMap { (_, ofSource) -> ofSource.take(perSourceLimit) }
            .sortedWith(order)
            .map { it.first }
    }
}
