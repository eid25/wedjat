package com.eid.wedjat.library

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryDaysTest {

    private val zone = ZoneId.of("Africa/Cairo")
    private fun at(text: String): Long = Instant.parse(text).toEpochMilli()

    @Test
    fun `a day starts at local midnight`() {
        val start = HistoryDays.startOfDay(at("2026-12-23T14:35:00Z"), zone)
        assertEquals(at("2026-12-22T22:00:00Z"), start)
    }

    @Test
    fun `days come newest first and visits inside a day too`() {
        val items = listOf(
            HistoryItem(url = "https://a.example", visitedAt = at("2026-12-21T09:00:00Z")),
            HistoryItem(url = "https://b.example", visitedAt = at("2026-12-23T09:00:00Z")),
            HistoryItem(url = "https://c.example", visitedAt = at("2026-12-23T15:00:00Z")),
        )
        val days = HistoryDays.group(items, zone)
        assertEquals(2, days.size)
        assertEquals(listOf("https://c.example", "https://b.example"), days[0].items.map { it.url })
        assertEquals(listOf("https://a.example"), days[1].items.map { it.url })
    }

    @Test
    fun `today and yesterday are named, older days carry the date`() {
        val now = at("2026-12-23T14:35:00Z")
        val today = HistoryDays.startOfDay(now, zone)
        val yesterday = HistoryDays.startOfDay(today - 1, zone)
        val older = HistoryDays.startOfDay(at("2026-12-21T10:00:00Z"), zone)

        assertEquals("النهاردة", HistoryDays.label(today, now, zone, arabic = true))
        assertEquals("امبارح", HistoryDays.label(yesterday, now, zone, arabic = true))
        assertEquals("الاثنين ٢١ ديسمبر", HistoryDays.label(older, now, zone, arabic = true))
        assertEquals("Today", HistoryDays.label(today, now, zone, arabic = false))
        assertEquals("Yesterday", HistoryDays.label(yesterday, now, zone, arabic = false))
        assertEquals("Monday, 21 December", HistoryDays.label(older, now, zone, arabic = false))
    }

    @Test
    fun `a day from another year says which year`() {
        val now = at("2026-12-23T14:35:00Z")
        val older = HistoryDays.startOfDay(at("2025-03-02T10:00:00Z"), zone)
        assertEquals("الأحد ٢ مارس ٢٠٢٥", HistoryDays.label(older, now, zone, arabic = true))
        assertEquals("Sunday, 2 March, 2025", HistoryDays.label(older, now, zone, arabic = false))
    }

    @Test
    fun `a visit shows its clock time in the chosen digits`() {
        val moment = at("2026-12-23T12:32:00Z")
        assertEquals("14:32", HistoryDays.timeLabel(moment, zone, arabic = false))
        assertEquals("١٤:٣٢", HistoryDays.timeLabel(moment, zone, arabic = true))
        assertEquals("٠٩:٠٥", HistoryDays.timeLabel(at("2026-12-23T07:05:00Z"), zone, arabic = true))
    }
}
