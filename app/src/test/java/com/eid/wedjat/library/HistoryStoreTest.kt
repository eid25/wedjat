package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStoreTest {

    private val dao = MemoryHistoryDao()
    private var now = 1_700_000_000_000L
    private val store = HistoryStore(dao) { now }

    @Test
    fun `only real pages are recorded`() {
        assertNull(store.record("about:blank", ""))
        assertNull(store.record("moz-extension://abc/reader.html", ""))
        assertNull(store.record("javascript:alert(1)", ""))
        assertNull(store.record("   ", ""))
        assertNotNull(store.record("https://example.com/page", "Example"))
        assertEquals(1, store.count())
    }

    @Test
    fun `the fragment is not part of the visit`() {
        val stored = store.record("https://example.com/a#section", "A")
        assertEquals("https://example.com/a", stored?.url)
    }

    @Test
    fun `opening the same page again inside the window updates one row`() {
        store.record("https://example.com", "Example")
        now += 2_000
        store.record("https://example.com", "Example — home")
        now += 2_000
        val third = store.record("https://example.com", "")

        assertEquals(1, store.count())
        assertEquals(3, third?.visitCount)
        assertEquals("Example — home", third?.title)
        assertEquals(now, third?.visitedAt)
    }

    @Test
    fun `the same page after the window is a second visit`() {
        store.record("https://example.com", "Example")
        now += HistoryStore.MERGE_WINDOW_MS + 1
        store.record("https://example.com", "Example")
        assertEquals(2, store.count())
    }

    @Test
    fun `an empty title does not erase the one already there`() {
        store.record("https://example.com", "Example")
        now += 1_000
        val second = store.record("https://example.com", "")
        assertEquals("Example", second?.title)
    }

    @Test
    fun `a title that arrives after the url lands on the same row`() {
        // The tab records the url before the page has a title, then again when it does.
        val first = store.record("https://news.example/story", "")
        now += 400
        val second = store.record("https://news.example/story", "قصة")
        assertEquals(first?.id, second?.id)
        assertEquals("قصة", second?.title)
        assertEquals(1, store.count())
    }

    @Test
    fun `search folds arabic letters and ranks a host match above a title match`() {
        store.record("https://example.com/lesson", "درس في المدرسة")
        now += 1_000
        store.record("https://madrasa.example/", "مدرسة")

        val byVariant = store.search("مدرسه")
        assertTrue(byVariant.isNotEmpty())
        assertEquals("https://madrasa.example/", byVariant.first().url)

        val byAlef = store.search("احمد")
        assertTrue(byAlef.isEmpty())
        store.record("https://example.com/a", "أحمد")
        assertEquals(1, store.search("احمد").size)
    }

    @Test
    fun `newest visit comes first when nothing is typed`() {
        store.record("https://one.example", "One")
        now += 60_000
        store.record("https://two.example", "Two")
        assertEquals(listOf("https://two.example", "https://one.example"), store.recent().map { it.url })
    }

    @Test
    fun `a day can be deleted on its own`() {
        val first = now
        store.record("https://one.example", "One")
        now += 26L * 60 * 60 * 1000
        store.record("https://two.example", "Two")

        val day = HistoryDays.startOfDay(first, java.time.ZoneId.of("Africa/Cairo"))
        assertEquals(1, store.deleteDay(day))
        assertEquals(listOf("https://two.example"), store.recent().map { it.url })
    }

    @Test
    fun `clearing removes everything`() {
        store.record("https://one.example", "One")
        store.record("https://two.example", "Two")
        assertEquals(2, store.clear())
        assertEquals(0, store.count())
    }

    @Test
    fun `the oldest rows go once the store is full`() {
        val base = now
        for (index in 0 until HistoryStore.MAX_ENTRIES + HistoryStore.PRUNE_SLACK + 1) {
            dao.insert(HistoryItem(url = "https://page$index.example", title = "Page $index", visitedAt = base + index))
        }
        now = base + HistoryStore.MAX_ENTRIES + HistoryStore.PRUNE_SLACK + 10
        store.record("https://newest.example", "Newest")

        assertEquals(HistoryStore.MAX_ENTRIES, store.count())
        assertNull(store.recent(1).firstOrNull { it.url == "https://page0.example" })
        assertEquals("https://newest.example", store.recent(1).first().url)
    }

    @Test
    fun `the old session history is imported once and keeps its dates`() {
        val legacy = listOf(
            HistoryItem(url = "https://old.example", title = "Old", visitedAt = now - 90_000),
            HistoryItem(url = "https://old.example", title = "Old again", visitedAt = now - 10_000),
            HistoryItem(url = "https://other.example", title = "Other", visitedAt = now - 50_000),
            HistoryItem(url = "about:blank", title = "", visitedAt = now),
        )
        assertEquals(2, store.import(legacy))
        assertEquals(2, store.count())
        assertEquals(now - 10_000, store.recent().first { it.url == "https://old.example" }.visitedAt)

        assertEquals(0, store.import(legacy))
        assertEquals(2, store.count())
    }
}
