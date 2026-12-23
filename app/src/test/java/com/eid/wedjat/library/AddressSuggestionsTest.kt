package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AddressSuggestionsTest {

    private val now = 1_700_000_000_000L

    private fun history(url: String, title: String, minutesAgo: Long, visits: Int = 1) = HistoryItem(
        id = url.hashCode().toLong(),
        url = url,
        title = title,
        visitedAt = now - minutesAgo * 60_000,
        visitCount = visits,
    )

    @Test
    fun `an address typed in full is the first line`() {
        val out = AddressSuggestions.local("example.com/page", emptyList(), emptyList(), now)
        assertEquals(SuggestionKind.URL, out.first().kind)
        assertEquals("https://example.com/page", out.first().url)
    }

    @Test
    fun `anything else offers the search first`() {
        val out = AddressSuggestions.local("كيف حالك", emptyList(), emptyList(), now)
        assertEquals(SuggestionKind.SEARCH, out.first().kind)
        assertEquals("كيف حالك", out.first().text)
        assertTrue(out.first().url.isEmpty())
    }

    @Test
    fun `a bookmark outranks a visit of the same page and appears once`() {
        val bookmarks = listOf(Bookmark(id = 1, url = "https://madrasa.example/", title = "مدرسة"))
        val visits = listOf(history("https://madrasa.example/", "مدرسة", minutesAgo = 1, visits = 9))
        val out = AddressSuggestions.local("مدرس", bookmarks, visits, now)

        val matches = out.filter { it.url == "https://madrasa.example/" }
        assertEquals(1, matches.size)
        assertEquals(SuggestionKind.BOOKMARK, matches.first().kind)
    }

    @Test
    fun `a visit shows up when nothing is bookmarked`() {
        val visits = listOf(history("https://news.example/story", "قصة اليوم", minutesAgo = 30))
        val out = AddressSuggestions.local("قصة", emptyList(), visits, now)
        assertEquals(SuggestionKind.HISTORY, out.last().kind)
        assertEquals("https://news.example/story", out.last().url)
    }

    @Test
    fun `arabic is matched however it is written`() {
        val visits = listOf(history("https://example.com/a", "أحمد", minutesAgo = 5))
        val out = AddressSuggestions.local("احمد", emptyList(), visits, now)
        assertTrue(out.any { it.kind == SuggestionKind.HISTORY })
    }

    @Test
    fun `the list stops at the limit`() {
        val bookmarks = (1..20).map { Bookmark(id = it.toLong(), url = "https://site$it.example", title = "site $it") }
        val out = AddressSuggestions.local("site", bookmarks, emptyList(), now, limit = 6)
        assertEquals(6, out.size)
    }

    @Test
    fun `the engine's own suggestions come after the local ones without repeats`() {
        val visits = listOf(history("https://madrasa.example/", "مدرسة", minutesAgo = 3))
        val local = AddressSuggestions.local("مدرسه", emptyList(), visits, now)
        val merged = AddressSuggestions.merge(local, listOf("مدرسة", "مدرسة القاهرة", "  "), limit = 8)

        assertEquals(local.size + 1, merged.size)
        assertEquals("مدرسة القاهرة", merged.last().text)
        assertEquals(SuggestionKind.SEARCH, merged.last().kind)
        assertEquals(1, merged.count { it.text == "مدرسة القاهرة" })
    }
}
