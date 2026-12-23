package com.eid.wedjat.library

/**
 * The browsing history: what gets recorded, how repeats collapse into one row,
 * how it is searched, and how it is trimmed.
 *
 * The app keeps thousands of rows in SQLite; this class holds the rules and
 * talks to storage only through [HistoryDao], so the rules are testable.
 */
class HistoryStore(
    private val dao: HistoryDao,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    /**
     * Records a visit and returns the row as stored, or null when the URL is not a
     * page. A page opened again within [MERGE_WINDOW_MS] updates the row it
     * already has — that is how the title that arrives a moment after the URL
     * lands on the same row instead of a second one.
     */
    fun record(url: String, title: String): HistoryItem? {
        val clean = UrlTools.normalize(url) ?: return null
        val now = clock()
        val cleanTitle = title.trim()
        val latest = dao.latestForUrl(clean)
        if (latest != null && now >= latest.visitedAt && now - latest.visitedAt <= MERGE_WINDOW_MS) {
            val updated = latest.copy(
                title = cleanTitle.ifEmpty { latest.title },
                visitedAt = now,
                visitCount = latest.visitCount + 1,
            )
            dao.update(updated)
            return updated
        }
        val id = dao.insert(HistoryItem(url = clean, title = cleanTitle, visitedAt = now, visitCount = 1))
        if (id < 0) return null
        if (dao.count() > MAX_ENTRIES + PRUNE_SLACK) dao.prune(MAX_ENTRIES)
        return HistoryItem(id = id, url = clean, title = cleanTitle, visitedAt = now, visitCount = 1)
    }

    /** Newest first, no query. */
    fun recent(limit: Int = DEFAULT_PAGE): List<HistoryItem> = dao.query(HistoryQuery(limit = limit))

    /** Ranked matches, newest first inside a score. */
    fun search(text: String, limit: Int = DEFAULT_PAGE): List<HistoryItem> {
        val clean = text.trim()
        if (clean.isEmpty()) return recent(limit)
        return HistoryRank.matching(dao.query(HistoryQuery(text = clean, limit = limit)), clean, clock())
    }

    /** The best few matches for the address field. */
    fun suggest(text: String, limit: Int = SUGGEST_CANDIDATES): List<HistoryItem> {
        val clean = text.trim()
        if (clean.isEmpty()) return emptyList()
        return HistoryRank.matching(dao.query(HistoryQuery(text = clean, limit = SUGGEST_CANDIDATES)), clean, clock())
            .take(limit)
    }

    fun delete(id: Long) = dao.delete(id)
    fun deleteUrl(url: String): Int = dao.deleteUrl(url)

    /** Everything visited on one day, by the day's first millisecond. */
    fun deleteDay(dayStart: Long): Int = dao.deleteDay(dayStart)

    fun clear(): Int = dao.deleteAll()
    fun count(): Int = dao.count()
    fun find(id: Long): HistoryItem? = dao.find(id)

    /**
     * One-time import of the history the old session file kept: newest wins per
     * URL, and nothing is imported twice.
     */
    fun import(entries: List<HistoryItem>): Int {
        if (entries.isEmpty()) return 0
        val known = dao.query(HistoryQuery(limit = IMPORT_LOOKUP)).mapTo(HashSet()) { it.url }
        var added = 0
        entries.sortedByDescending { it.visitedAt }.forEach { entry ->
            val clean = UrlTools.normalize(entry.url) ?: return@forEach
            if (!known.add(clean)) return@forEach
            val id = dao.insert(HistoryItem(url = clean, title = entry.title.trim(), visitedAt = entry.visitedAt, visitCount = entry.visitCount.coerceAtLeast(1)))
            if (id >= 0) added++
        }
        if (dao.count() > MAX_ENTRIES + PRUNE_SLACK) dao.prune(MAX_ENTRIES)
        return added
    }

    companion object {
        /** How many visits are kept before the oldest go. */
        const val MAX_ENTRIES = 20_000

        /** Trimming waits for a little slack so it does not run on every visit. */
        const val PRUNE_SLACK = 500

        /** A page opened again inside this window is the same visit. */
        const val MERGE_WINDOW_MS = 30L * 60 * 1000

        const val DEFAULT_PAGE = 200
        const val SUGGEST_CANDIDATES = 40
        const val IMPORT_LOOKUP = 5_000
    }
}
