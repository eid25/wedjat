package com.eid.wedjat.library

import java.time.ZoneId

/**
 * The history storage the unit tests use: the same contract as the SQLite one,
 * kept in memory, with the same ordering rules (newest first).
 */
class MemoryHistoryDao(private val zone: ZoneId = ZoneId.of("Africa/Cairo")) : HistoryDao {

    private val rows = ArrayList<HistoryItem>()
    private val latestByUrl = HashMap<String, HistoryItem>()
    private var nextId = 1L

    override fun insert(item: HistoryItem): Long {
        val id = nextId++
        val stored = item.copy(id = id)
        rows.add(stored)
        remember(stored)
        return id
    }

    override fun update(item: HistoryItem) {
        val index = rows.indexOfFirst { it.id == item.id }
        if (index < 0) return
        rows[index] = item
        remember(item)
    }

    override fun delete(id: Long) {
        rows.removeAll { it.id == id }
        rebuildLatest()
    }

    override fun deleteUrl(url: String): Int {
        val before = rows.size
        rows.removeAll { it.url == url }
        rebuildLatest()
        return before - rows.size
    }

    override fun deleteDay(dayStart: Long): Int {
        val before = rows.size
        rows.removeAll { HistoryDays.startOfDay(it.visitedAt, zone) == dayStart }
        rebuildLatest()
        return before - rows.size
    }

    override fun deleteAll(): Int {
        val before = rows.size
        rows.clear()
        latestByUrl.clear()
        return before
    }

    override fun prune(keep: Int): Int {
        if (rows.size <= keep) return 0
        val newest = rows.sortedByDescending { it.visitedAt }.take(keep).mapTo(HashSet()) { it.id }
        val before = rows.size
        rows.removeAll { it.id !in newest }
        rebuildLatest()
        return before - rows.size
    }

    override fun find(id: Long): HistoryItem? = rows.firstOrNull { it.id == id }

    override fun latestForUrl(url: String): HistoryItem? = latestByUrl[url]

    override fun query(query: HistoryQuery): List<HistoryItem> {
        val needle = TextFold.fold(query.text.trim())
        return rows.asSequence()
            .filter { needle.isEmpty() || TextFold.fold(it.url + " " + it.title).contains(needle) }
            .filter { query.from == null || it.visitedAt >= query.from }
            .filter { query.to == null || it.visitedAt <= query.to }
            .sortedByDescending { it.visitedAt }
            .drop(query.offset)
            .take(query.limit)
            .toList()
    }

    override fun count(): Int = rows.size

    private fun remember(item: HistoryItem) {
        val current = latestByUrl[item.url]
        if (current == null || item.visitedAt >= current.visitedAt) latestByUrl[item.url] = item
    }

    private fun rebuildLatest() {
        latestByUrl.clear()
        rows.forEach { remember(it) }
    }
}
