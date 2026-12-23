package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartBackTest {

    private fun entry(index: Int, url: String) = SmartBack.Entry(index, url)

    @Test
    fun `a step that leaves the site is skipped for an earlier page on it`() {
        val entries = listOf(
            entry(0, "https://news.example.com/story"),
            entry(1, "https://login.example.net/sso"),
            entry(2, "https://news.example.com/other"),
        )
        assertEquals(0, SmartBack.target(entries, currentIndex = 2))
    }

    @Test
    fun `the nearest page on the same site wins, not the oldest`() {
        val entries = listOf(
            entry(0, "https://shop.example.com/a"),
            entry(1, "https://elsewhere.test/x"),
            entry(2, "https://shop.example.com/b"),
            entry(3, "https://elsewhere.test/y"),
            entry(4, "https://shop.example.com/c"),
        )
        assertEquals(2, SmartBack.target(entries, currentIndex = 4))
    }

    @Test
    fun `a subdomain counts as the same site`() {
        val entries = listOf(
            entry(0, "https://www.example.co.uk/one"),
            entry(1, "https://accounts.google.com/signin"),
            entry(2, "https://news.example.co.uk/two"),
        )
        assertEquals(0, SmartBack.target(entries, currentIndex = 2))
    }

    @Test
    fun `a different site is not the same site`() {
        val entries = listOf(
            entry(0, "https://example.com/a"),
            entry(1, "https://example.org/b"),
        )
        assertNull(SmartBack.target(entries, currentIndex = 1))
        assertEquals(0, SmartBack.destination(entries, currentIndex = 1))
    }

    @Test
    fun `nothing earlier on the site falls back to one plain step`() {
        val entries = listOf(
            entry(0, "https://one.test/a"),
            entry(1, "https://two.test/b"),
            entry(2, "https://three.test/c"),
        )
        assertNull(SmartBack.target(entries, currentIndex = 2))
        assertEquals(1, SmartBack.destination(entries, currentIndex = 2))
    }

    @Test
    fun `a page with no site never jumps`() {
        val entries = listOf(
            entry(0, "https://example.com/a"),
            entry(1, "about:blank"),
        )
        assertNull(SmartBack.target(entries, currentIndex = 1))
        assertEquals(0, SmartBack.destination(entries, currentIndex = 1))
    }

    @Test
    fun `the search stops after the skip limit`() {
        val entries = (0..20).map { index ->
            if (index == 20) entry(index, "https://target.test/now") else entry(index, "https://hop$index.test/x")
        }.toMutableList()
        // The only earlier page on the site is the first one, well past the limit.
        entries[0] = entry(0, "https://target.test/start")
        assertNull(SmartBack.target(entries, currentIndex = 20))
    }

    @Test
    fun `the first page has nowhere to go`() {
        val entries = listOf(entry(0, "https://example.com/a"))
        assertNull(SmartBack.target(entries, currentIndex = 0))
        assertNull(SmartBack.destination(entries, currentIndex = 0))
    }

    @Test
    fun `an index that is not in the list changes nothing`() {
        val entries = listOf(entry(0, "https://example.com/a"))
        assertNull(SmartBack.target(entries, currentIndex = 7))
        assertNull(SmartBack.destination(emptyList(), currentIndex = 3))
    }
}
