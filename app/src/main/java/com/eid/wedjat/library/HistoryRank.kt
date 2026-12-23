package com.eid.wedjat.library

/**
 * How well a visit answers a query. A host that starts with what was typed beats
 * a title that merely contains it, and a recent or repeated page floats up.
 *
 * Pure and deterministic, so the numbers can be asserted in tests.
 */
object HistoryRank {

    fun matching(items: List<HistoryItem>, query: String, now: Long): List<HistoryItem> =
        items.filter { score(it, query, now) > 0 }
            .sortedWith(compareByDescending<HistoryItem> { score(it, query, now) }.thenByDescending { it.visitedAt })

    fun order(items: List<HistoryItem>, query: String, now: Long): List<HistoryItem> =
        items.sortedWith(compareByDescending<HistoryItem> { score(it, query, now) }.thenByDescending { it.visitedAt })

    fun score(item: HistoryItem, query: String, now: Long): Int {
        val q = TextFold.fold(query)
        if (q.isEmpty()) return recency(item.visitedAt, now) + repeats(item)
        val title = TextFold.fold(item.title)
        val url = TextFold.fold(item.url)
        val host = TextFold.fold(item.host)
        val match = when {
            host == q -> 500
            host.startsWith(q) -> 400
            title.startsWith(q) -> 350
            host.contains(q) -> 300
            title.contains(q) -> 250
            url.contains(q) -> 150
            else -> 0
        }
        if (match == 0) return 0
        return match + recency(item.visitedAt, now) + repeats(item)
    }

    private fun recency(visitedAt: Long, now: Long): Int {
        val days = ((now - visitedAt).coerceAtLeast(0L)) / DAY_MS
        return when {
            days < 1 -> 90
            days < 2 -> 70
            days < 7 -> 50
            days < 30 -> 30
            days < 180 -> 15
            else -> 5
        }
    }

    private fun repeats(item: HistoryItem): Int = item.visitCount.coerceIn(1, 20) * 2

    private const val DAY_MS = 24L * 60 * 60 * 1000
}
