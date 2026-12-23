package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryStripTest {

    private val pages = (1..12).map { "https://site$it.example/page" to "Page $it" }

    @Test
    fun `the strip shows the current page and never runs off either end`() {
        val pages = (1..12).map { "https://site$it.example/page" to "Page $it" }
        val middle = HistoryStrip.build(pages, currentIndex = 6, limit = 5)
        assertEquals(5, middle.size)
        assertTrue(middle.any { it.current && it.index == 6 })

        val first = HistoryStrip.build(pages, currentIndex = 0, limit = 5)
        assertEquals(listOf(0, 1, 2, 3, 4), first.map { it.index })

        val last = HistoryStrip.build(pages, currentIndex = 11, limit = 5)
        assertEquals(listOf(7, 8, 9, 10, 11), last.map { it.index })
    }

    @Test
    fun `a page without a title is named by its host`() {
        val pages = listOf("https://www.example.com/a/b?c=1" to "")
        val entry = HistoryStrip.build(pages, 0).single()
        assertEquals("example.com", entry.title)
        assertEquals("A real title", HistoryStrip.label("  A real title ", "https://x.example"))
    }

    @Test
    fun `pages with no address are skipped and an empty history is empty`() {
        val pages = listOf("https://a.example" to "A", "" to "ghost", "https://b.example" to "B")
        val strip = HistoryStrip.build(pages, currentIndex = 0)
        assertEquals(listOf("A", "B"), strip.map { it.title })
        assertTrue(HistoryStrip.build(emptyList(), 0).isEmpty())
    }

    @Test
    fun `a current index past the end is pulled back to the last page`() {
        val pages = listOf("https://a.example" to "A", "https://b.example" to "B")
        val strip = HistoryStrip.build(pages, currentIndex = 99)
        assertTrue(strip.last().current)
    }
}
