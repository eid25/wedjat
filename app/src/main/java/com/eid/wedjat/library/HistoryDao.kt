package com.eid.wedjat.library

/**
 * The storage behind [HistoryStore]. The app passes a SQLite implementation; the
 * unit tests pass an in-memory one. Every call is synchronous and cheap.
 */
interface HistoryDao {
    fun insert(item: HistoryItem): Long
    fun update(item: HistoryItem)
    fun delete(id: Long)
    fun deleteUrl(url: String): Int
    fun deleteDay(dayStart: Long): Int
    fun deleteAll(): Int

    /** Drops the oldest rows so that [keep] remain; returns how many went. */
    fun prune(keep: Int): Int

    fun find(id: Long): HistoryItem?
    fun latestForUrl(url: String): HistoryItem?
    fun query(query: HistoryQuery): List<HistoryItem>
    fun count(): Int
}
